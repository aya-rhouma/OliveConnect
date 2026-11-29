package isims.oliveconnect.service;

import isims.oliveconnect.dto.ResourceCalendarDto;
import isims.oliveconnect.dto.ResourceCreateDto;
import isims.oliveconnect.dto.ResourceDto;
import isims.oliveconnect.dto.ResourceUpdateDto;
import isims.oliveconnect.entity.Resource;
import isims.oliveconnect.entity.Tour;
import isims.oliveconnect.entity.enums.DataOrigin;
import isims.oliveconnect.entity.enums.ResourceStatus;
import isims.oliveconnect.entity.enums.ResourceType;
import isims.oliveconnect.entity.enums.TourStatus;
import isims.oliveconnect.exception.BusinessRuleException;
import isims.oliveconnect.exception.ResourceNotFoundException;
import isims.oliveconnect.repository.ResourceRepository;
import isims.oliveconnect.repository.TourRepository;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Gestion des ressources (T25) : ouvriers, tracteurs et bennes.
 *
 * <p>Toutes les modifications passent par {@code @Version} : si deux personnes modifient la même
 * ressource (ou si une affectation à une tournée a lieu entre-temps), la seconde reçoit une
 * {@link OptimisticLockingFailureException} au lieu d'écraser la première.
 */
@Service
public class ResourceService {

    /** Les dates métier (tournées) sont celles de Sfax. */
    static final ZoneId ZONE = ZoneId.of("Africa/Tunis");
    private static final Set<TourStatus> ACTIVE_TOURS = Set.of(TourStatus.PLANNED, TourStatus.IN_PROGRESS);
    private static final String PREFIX = "RES-";

    private final ResourceRepository resources;
    private final TourRepository tours;

    public ResourceService(ResourceRepository resources, TourRepository tours) {
        this.resources = resources;
        this.tours = tours;
    }

    // ---------------------------------------------------------------- lecture

    public List<ResourceDto> list(ResourceType type, ResourceStatus status) {
        List<Resource> found;
        if (type != null && status != null) found = resources.findByTypeAndStatusOrderByCodeAsc(type, status);
        else if (type != null) found = resources.findByTypeOrderByCodeAsc(type);
        else if (status != null) found = resources.findByStatusOrderByTypeAscCodeAsc(status);
        else found = resources.findAllByOrderByCodeAsc();
        return found.stream().map(ResourceService::toDto).toList();
    }

    public ResourceDto get(String code) {
        return toDto(find(code));
    }

    /**
     * Calendrier des tournées par ressource (T37) sur une période de 3 mois au plus : une ligne par
     * ressource (filtrable par type), avec ses jours de tournée. Une seule requête sur les tournées.
     */
    public List<ResourceCalendarDto> calendar(LocalDate from, LocalDate to, ResourceType type) {
        checkPeriod(from, to);
        List<Tour> period = tours.findByDateBetweenOrderByDateAsc(from.minusDays(1), to.plusDays(1)); // bornes exclues
        List<Resource> rows = type == null ? resources.findAllByOrderByCodeAsc() : resources.findByTypeOrderByCodeAsc(type);
        return rows.stream().map(r -> calendarRow(r, period)).toList();
    }

    /** Calendrier d'une seule ressource (index {resourceIds, date}). */
    public ResourceCalendarDto calendarOf(String code, LocalDate from, LocalDate to) {
        checkPeriod(from, to);
        Resource r = find(code);
        return calendarRow(r, tours.findByResourceIdsContainingAndDateBetweenOrderByDateAsc(
                r.getId(), from.minusDays(1), to.plusDays(1)));
    }

    private static ResourceCalendarDto calendarRow(Resource r, List<Tour> candidates) {
        List<ResourceCalendarDto.Booking> bookings = candidates.stream()
                .filter(t -> t.getStatus() != TourStatus.CANCELLED && t.getResourceIds().contains(r.getId()))
                .map(t -> new ResourceCalendarDto.Booking(t.getDate(), t.getCode(), t.getStatus(), t.getStops().size()))
                .toList();
        return new ResourceCalendarDto(r.getCode(), r.getName(), r.getType(), r.getStatus(), bookings);
    }

    private static void checkPeriod(LocalDate from, LocalDate to) {
        if (to.isBefore(from)) throw new IllegalArgumentException("La date de fin précède la date de début");
        if (ChronoUnit.DAYS.between(from, to) > 92) throw new IllegalArgumentException("Période limitée à 3 mois");
    }

    /**
     * Ressources affectables à une tournée ce jour-là : statut AVAILABLE et absentes de toute
     * tournée active (planifiée ou en cours) de la même date. Sert à la planification (T34).
     */
    public List<ResourceDto> availableOn(LocalDate date, ResourceType type) {
        Set<String> busy = tours.findByDateAndStatusIn(date, ACTIVE_TOURS).stream()
                .flatMap(t -> t.getResourceIds().stream())
                .collect(Collectors.toSet());
        List<Resource> candidates = type == null
                ? resources.findByStatusOrderByTypeAscCodeAsc(ResourceStatus.AVAILABLE)
                : resources.findByTypeAndStatusOrderByCodeAsc(type, ResourceStatus.AVAILABLE);
        return candidates.stream()
                .filter(r -> !busy.contains(r.getId()))
                .map(ResourceService::toDto)
                .toList();
    }

    // ------------------------------------------------------------- écriture

    public ResourceDto create(ResourceCreateDto dto) {
        // Code lisible séquentiel ; l'index unique sur code tranche si deux créations arrivent ensemble.
        for (int attempt = 0; ; attempt++) {
            var r = new Resource();
            r.setCode(nextCode());
            r.setType(dto.type());
            r.setName(dto.name().trim());
            r.setStatus(dto.status() == null ? ResourceStatus.AVAILABLE : dto.status());
            r.setCapacityKg(dto.capacityKg());
            r.setPhone(dto.phone());
            r.setNotes(dto.notes());
            r.setUpdatedAt(now());
            r.setDataOrigin(DataOrigin.USER_ENTRY);
            try {
                return toDto(resources.save(r));
            } catch (DuplicateKeyException e) {
                if (attempt >= 2) throw e;
            }
        }
    }

    /**
     * @throws OptimisticLockingFailureException si {@code dto.version()} n'est plus la version en base
     * @throws BusinessRuleException si la ressource quitte AVAILABLE alors qu'une tournée à venir l'utilise
     */
    public ResourceDto update(String code, ResourceUpdateDto dto) {
        Resource r = find(code);
        if (!dto.version().equals(r.getVersion())) {
            throw new OptimisticLockingFailureException(
                    "La ressource " + code + " a été modifiée entre-temps (version " + r.getVersion()
                            + ", reçue " + dto.version() + ")");
        }
        if (r.getType() == ResourceType.TRAILER && dto.capacityKg() == null) {
            throw new IllegalArgumentException("capacityKg est obligatoire pour une benne (TRAILER)");
        }
        if (dto.status() != ResourceStatus.AVAILABLE && r.getStatus() == ResourceStatus.AVAILABLE) {
            List<String> upcoming = upcomingTours(r.getId());
            if (!upcoming.isEmpty()) {
                throw new BusinessRuleException("La ressource " + code + " est prévue dans les tournées "
                        + String.join(", ", upcoming) + " : retirez-la de ces tournées avant de changer son statut");
            }
        }
        r.setName(dto.name().trim());
        r.setStatus(dto.status());
        r.setCapacityKg(dto.capacityKg());
        r.setPhone(dto.phone());
        r.setNotes(dto.notes());
        r.setUpdatedAt(now());
        return toDto(resources.save(r)); // save vérifie encore la version : couvre la course entre find et save
    }

    /** Suppression réservée aux ressources jamais utilisées ; sinon passer le statut à UNAVAILABLE. */
    public void delete(String code) {
        Resource r = find(code);
        if (tours.existsByResourceIdsContaining(r.getId())) {
            throw new BusinessRuleException("La ressource " + code + " figure dans des tournées et ne peut pas"
                    + " être supprimée : passez son statut à UNAVAILABLE");
        }
        resources.delete(r);
    }

    // ------------------------------------------------------------- interne

    private Resource find(String code) {
        return resources.findByCode(code).orElseThrow(() -> new ResourceNotFoundException(code));
    }

    private List<String> upcomingTours(String resourceId) {
        return tours.findByResourceIdsContainingAndDateGreaterThanEqualAndStatusInOrderByDateAsc(
                resourceId, LocalDate.now(ZONE), ACTIVE_TOURS).stream().map(Tour::getCode).toList();
    }

    /** RES-001, RES-002... ; comparaison numérique pour que RES-1000 suive RES-999. */
    private String nextCode() {
        int max = resources.findAll().stream()
                .map(Resource::getCode)
                .filter(c -> c != null && c.matches("RES-\\d{3,6}"))
                .mapToInt(c -> Integer.parseInt(c.substring(PREFIX.length())))
                .max().orElse(0);
        return String.format("%s%03d", PREFIX, max + 1);
    }

    private static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MILLIS);
    }

    static ResourceDto toDto(Resource r) {
        return new ResourceDto(r.getCode(), r.getType(), r.getName(), r.getStatus(), r.getCapacityKg(),
                r.getPhone(), r.getNotes(), r.getUpdatedAt(), r.getVersion(), r.getDataOrigin());
    }
}
