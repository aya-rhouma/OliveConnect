package isims.oliveconnect.service;

import isims.oliveconnect.config.CodeConvention;
import isims.oliveconnect.dto.WeighingCreateDto;
import isims.oliveconnect.dto.WeighingDto;
import isims.oliveconnect.dto.WeighingOptionsDto;
import isims.oliveconnect.entity.Press;
import isims.oliveconnect.entity.Tour;
import isims.oliveconnect.entity.Weighing;
import isims.oliveconnect.entity.enums.DataOrigin;
import isims.oliveconnect.entity.enums.PressStatus;
import isims.oliveconnect.entity.enums.TourStatus;
import isims.oliveconnect.exception.BusinessRuleException;
import isims.oliveconnect.repository.PressRepository;
import isims.oliveconnect.repository.TourRepository;
import isims.oliveconnect.repository.WeighingRepository;
import isims.oliveconnect.security.AppUser;
import isims.oliveconnect.service.ReferenceDirectory.OrchardRef;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class WeighingService {
    private final WeighingRepository weighings;
    private final TourRepository tours;
    private final PressRepository presses;
    private final ReferenceDirectory references;

    public WeighingService(WeighingRepository weighings, TourRepository tours, PressRepository presses,
                           ReferenceDirectory references) {
        this.weighings = weighings;
        this.tours = tours;
        this.presses = presses;
        this.references = references;
    }

    public WeighingDto create(WeighingCreateDto dto, AppUser actor) {
        boolean farmer = AppUser.FARMER.equals(actor.role());
        if (!farmer && !actor.hasAnyRole(AppUser.ADMIN, AppUser.COLLECTION_MANAGER, AppUser.LOGISTICS_MANAGER,
                AppUser.TEAM_LEADER, "PRESS_MANAGER")) {
            throw new AccessDeniedException("Réservé au personnel de la coopérative");
        }
        if (dto.tareKg() > dto.grossWeightKg()) throw new BusinessRuleException("La tare ne peut pas dépasser le poids brut");
        Tour tour = tours.findByCode(dto.tourCode()).orElseThrow(() -> new IllegalArgumentException("Tournée inconnue : " + dto.tourCode()));
        if (tour.getStatus() != TourStatus.IN_PROGRESS && tour.getStatus() != TourStatus.COMPLETED) {
            throw new BusinessRuleException("La pesée est réservée à une tournée en cours ou terminée");
        }
        OrchardRef orchard = references.findOrchardByCode(dto.orchardCode())
                .orElseThrow(() -> new IllegalArgumentException("Verger inconnu : " + dto.orchardCode()));
        if (farmer && (actor.farmerId() == null || !actor.farmerId().equals(orchard.farmerId()))) {
            throw new AccessDeniedException("Vous ne pouvez enregistrer une pesée que pour votre propre verger");
        }
        if (tour.getStops().stream().noneMatch(stop -> stop.getOrchardId().equals(orchard.id()))) {
            throw new BusinessRuleException("Le verger ne figure pas dans la tournée " + dto.tourCode());
        }
        Press press = presses.findByCode(dto.pressCode()).orElseThrow(() -> new IllegalArgumentException("Pressoir inconnu : " + dto.pressCode()));
        if (press.getStatus() != PressStatus.ACTIVE) throw new BusinessRuleException("Le pressoir sélectionné n'est pas actif");
        if (tour.getPressId() != null && !tour.getPressId().equals(press.getId())) {
            throw new BusinessRuleException("Le pressoir ne correspond pas à celui affecté à la tournée");
        }
        Weighing weighing = new Weighing();
        weighing.setTourId(tour.getId()); weighing.setOrchardId(orchard.id()); weighing.setFarmerId(orchard.farmerId());
        weighing.setPressId(press.getId()); weighing.setGrossWeightKg(dto.grossWeightKg()); weighing.setTareKg(dto.tareKg());
        weighing.setNetWeightKg(dto.grossWeightKg() - dto.tareKg()); weighing.setQuality(dto.quality());
        weighing.setReceivedAt(Instant.now()); weighing.setRecordedBy(actor.id()); weighing.setDataOrigin(DataOrigin.USER_ENTRY);
        for (int attempt = 0; ; attempt++) {
            weighing.setCode(CodeConvention.random(CodeConvention.WEIGHING));
            try { return toDto(weighings.insert(weighing), tour, orchard.code(), orchard.farmerId(), press.getCode()); }
            catch (DuplicateKeyException e) { if (attempt >= 2) throw e; }
        }
    }

    /** Références autorisées pour la saisie agriculteur : ses vergers et leurs tournées. */
    public WeighingOptionsDto options(AppUser actor) {
        if (!AppUser.FARMER.equals(actor.role()) || actor.farmerId() == null) {
            throw new AccessDeniedException("Ces options sont réservées à l’espace agriculteur");
        }
        List<OrchardRef> owned = references.findOrchardsByFarmerId(actor.farmerId());
        Set<String> orchardIds = owned.stream().map(OrchardRef::id).collect(Collectors.toSet());
        Map<String, String> orchardCodeById = owned.stream().collect(Collectors.toMap(OrchardRef::id, OrchardRef::code));
        List<Tour> matchingTours = tours.findAll().stream()
                .filter(t -> t.getStatus() == TourStatus.IN_PROGRESS || t.getStatus() == TourStatus.COMPLETED)
                .filter(t -> t.getStops().stream().anyMatch(s -> orchardIds.contains(s.getOrchardId())))
                .toList();
        Map<String, Press> pressById = new java.util.HashMap<>();
        presses.findAllById(matchingTours.stream().map(Tour::getPressId).filter(java.util.Objects::nonNull).distinct().toList())
                .forEach(p -> pressById.put(p.getId(), p));
        List<Tour> eligibleTours = matchingTours.stream().filter(t -> {
            Press press = pressById.get(t.getPressId());
            return press != null && press.getStatus() == PressStatus.ACTIVE;
        }).toList();
        List<WeighingOptionsDto.TourOption> tourOptions = eligibleTours.stream()
                .map(t -> new WeighingOptionsDto.TourOption(t.getCode(), t.getDate(), t.getStatus(), pressById.get(t.getPressId()).getCode(),
                        t.getStops().stream().map(s -> orchardCodeById.get(s.getOrchardId())).filter(java.util.Objects::nonNull).distinct().toList()))
                .toList();
        List<WeighingOptionsDto.PressOption> pressOptions = eligibleTours.stream().map(Tour::getPressId).distinct()
                .map(pressById::get).map(p -> new WeighingOptionsDto.PressOption(p.getCode(), p.getName())).toList();
        List<WeighingOptionsDto.OrchardOption> orchardOptions = owned.stream()
                .map(o -> new WeighingOptionsDto.OrchardOption(o.code(), o.name())).toList();
        return new WeighingOptionsDto(orchardOptions, tourOptions, pressOptions);
    }

    /** Pesées de l'agriculteur connecté, limitées au farmerId issu de sa session. */
    public List<WeighingDto> mine(AppUser actor) {
        if (!AppUser.FARMER.equals(actor.role()) || actor.farmerId() == null) {
            throw new AccessDeniedException("Réservé à l’espace agriculteur");
        }
        List<Weighing> list = weighings.findByFarmerIdOrderByReceivedAtDesc(actor.farmerId());
        Map<String, String> tourCodes = references.codesByIds("tours", list.stream().map(Weighing::getTourId).toList());
        Map<String, String> orchardCodes = references.codesByIds("orchards", list.stream().map(Weighing::getOrchardId).toList());
        Map<String, String> farmerCodes = references.codesByIds("farmers", list.stream().map(Weighing::getFarmerId).toList());
        Map<String, String> pressCodes = references.codesByIds("presses", list.stream().map(Weighing::getPressId).toList());
        return list.stream().map(w -> new WeighingDto(w.getCode(), tourCodes.get(w.getTourId()),
                orchardCodes.get(w.getOrchardId()), farmerCodes.get(w.getFarmerId()), pressCodes.get(w.getPressId()),
                w.getGrossWeightKg(), w.getTareKg(), w.getNetWeightKg(), w.getQuality(), w.getReceivedAt(), w.getDataOrigin())).toList();
    }

    private WeighingDto toDto(Weighing w, Tour tour, String orchardCode, String farmerId, String pressCode) {
        String farmerCode = references.codeById("farmers", farmerId);
        return new WeighingDto(w.getCode(), tour.getCode(), orchardCode, farmerCode, pressCode,
                w.getGrossWeightKg(), w.getTareKg(), w.getNetWeightKg(), w.getQuality(), w.getReceivedAt(), w.getDataOrigin());
    }
}
