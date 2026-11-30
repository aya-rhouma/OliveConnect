package isims.oliveconnect.service;

import isims.oliveconnect.dto.NotificationRequest;
import isims.oliveconnect.dto.StopUpdateDto;
import isims.oliveconnect.dto.TourCreateDto;
import isims.oliveconnect.dto.TourDto;
import isims.oliveconnect.entity.HarvestRequest;
import isims.oliveconnect.entity.OperationHistory;
import isims.oliveconnect.entity.Resource;
import isims.oliveconnect.entity.Tour;
import isims.oliveconnect.entity.enums.DataOrigin;
import isims.oliveconnect.entity.enums.HarvestRequestStatus;
import isims.oliveconnect.entity.enums.NotificationType;
import isims.oliveconnect.entity.enums.ResourceStatus;
import isims.oliveconnect.entity.enums.ResourceType;
import isims.oliveconnect.entity.enums.StopStatus;
import isims.oliveconnect.entity.enums.TourStatus;
import isims.oliveconnect.exception.BusinessRuleException;
import isims.oliveconnect.exception.TourNotFoundException;
import isims.oliveconnect.repository.HarvestRequestRepository;
import isims.oliveconnect.repository.OperationHistoryRepository;
import isims.oliveconnect.repository.PressRepository;
import isims.oliveconnect.repository.ResourceRepository;
import isims.oliveconnect.repository.TourRepository;
import isims.oliveconnect.security.AppUser;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Tournées de collecte (T34) : planification avec arrêts ordonnés et affectation des ressources,
 * puis suivi sur le terrain (début, compte rendu de chaque arrêt, fin) ou annulation.
 *
 * <p>Statuts des demandes posés ici : PLANNED (planification), IN_PROGRESS (début), COMPLETED
 * (arrêt fait), VALIDATED (arrêt sauté ou tournée annulée : à replanifier).
 *
 * <p>Double réservation : planifier « touche » chaque ressource réservée (@Version). Si deux
 * planifications concurrentes réservent la même ressource, la seconde échoue (409).
 * Sans replica set (pas de transaction multi-documents), une erreur au milieu d'une planification
 * peut laisser une partie des demandes déjà PLANNED : l'erreur est rare et visible dans operationHistory.
 */
@Service
public class TourService {

    private static final Set<TourStatus> ACTIVE = Set.of(TourStatus.PLANNED, TourStatus.IN_PROGRESS);
    private static final String PREFIX = "TOUR-";
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final TourRepository tours;
    private final HarvestRequestRepository requests;
    private final ResourceRepository resources;
    private final PressRepository presses;
    private final OperationHistoryRepository history;
    private final HarvestRequestService harvestRequests;
    private final ReferenceDirectory references;
    private final UserDirectory users;
    private final NotificationService notifications;

    public TourService(TourRepository tours, HarvestRequestRepository requests, ResourceRepository resources,
                       PressRepository presses, OperationHistoryRepository history,
                       HarvestRequestService harvestRequests, ReferenceDirectory references,
                       UserDirectory users, NotificationService notifications) {
        this.tours = tours;
        this.requests = requests;
        this.resources = resources;
        this.presses = presses;
        this.history = history;
        this.harvestRequests = harvestRequests;
        this.references = references;
        this.users = users;
        this.notifications = notifications;
    }

    // ----------------------------------------------------------- planification

    public TourDto create(TourCreateDto dto, AppUser actor) {
        requireManager(actor);
        LocalDate date = dto.date();
        if (new HashSet<>(dto.requestCodes()).size() != dto.requestCodes().size()
                || new HashSet<>(dto.resourceCodes()).size() != dto.resourceCodes().size()) {
            throw new IllegalArgumentException("Une demande ou une ressource apparaît deux fois");
        }

        // demandes : toutes connues et VALIDATED (donc dans aucune tournée)
        Map<String, HarvestRequest> byCode = requests.findByCodeIn(dto.requestCodes()).stream()
                .collect(Collectors.toMap(HarvestRequest::getCode, Function.identity()));
        List<String> unknown = dto.requestCodes().stream().filter(c -> !byCode.containsKey(c)).toList();
        if (!unknown.isEmpty()) throw new IllegalArgumentException("Demandes inconnues : " + String.join(", ", unknown));
        List<String> notValidated = byCode.values().stream()
                .filter(r -> r.getStatus() != HarvestRequestStatus.VALIDATED).map(HarvestRequest::getCode).sorted().toList();
        if (!notValidated.isEmpty()) {
            throw new BusinessRuleException("Seules les demandes VALIDATED se planifient : " + String.join(", ", notValidated));
        }

        // ressources : connues, AVAILABLE, libres ce jour-là, avec au moins un ouvrier et une benne
        List<Resource> crew = resources.findByCodeIn(dto.resourceCodes());
        Set<String> found = crew.stream().map(Resource::getCode).collect(Collectors.toSet());
        List<String> unknownRes = dto.resourceCodes().stream().filter(c -> !found.contains(c)).toList();
        if (!unknownRes.isEmpty()) throw new IllegalArgumentException("Ressources inconnues : " + String.join(", ", unknownRes));
        List<String> unavailable = crew.stream().filter(r -> r.getStatus() != ResourceStatus.AVAILABLE)
                .map(r -> r.getCode() + " (" + r.getStatus() + ")").sorted().toList();
        if (!unavailable.isEmpty()) throw new BusinessRuleException("Ressources indisponibles : " + String.join(", ", unavailable));
        checkNotBooked(crew, date);
        Set<ResourceType> types = crew.stream().map(Resource::getType).collect(Collectors.toSet());
        if (!types.contains(ResourceType.WORKER) || !types.contains(ResourceType.TRAILER)) {
            throw new BusinessRuleException("Une tournée a besoin d'au moins un ouvrier (WORKER) et d'une benne (TRAILER)");
        }

        String pressId = dto.pressCode() == null ? null : presses.findByCode(dto.pressCode())
                .orElseThrow(() -> new IllegalArgumentException("Pressoir inconnu : " + dto.pressCode())).getId();
        String teamLeaderId = dto.teamLeaderUsername() == null ? null : users.findActiveUserByEmail(dto.teamLeaderUsername())
                .filter(u -> AppUser.TEAM_LEADER.equals(u.role())).map(AppUser::id)
                .orElseThrow(() -> new IllegalArgumentException("Chef d'équipe inconnu : " + dto.teamLeaderUsername()));

        // réservation : chaque ressource est réenregistrée (@Version) ; une planification concurrente
        // qui a réservé la même ressource entre-temps fait échouer celle-ci avec 409
        Instant now = now();
        for (Resource r : crew) {
            r.setUpdatedAt(now);
            resources.save(r);
        }

        Tour tour = saveNew(date, crew, dto.requestCodes().stream().map(byCode::get).toList(), pressId, teamLeaderId, now);
        for (String code : dto.requestCodes()) {
            HarvestRequest r = byCode.get(code);
            harvestRequests.applyTourTransition(r, HarvestRequestStatus.PLANNED, tour.getId(), actor, "Collecte planifiée",
                    "Votre demande %s sera collectée le %s (tournée %s).".formatted(r.getCode(), date.format(DAY), tour.getCode()));
        }
        if (teamLeaderId != null) {
            notifications.notifyUser(teamLeaderId, new NotificationRequest(NotificationType.TOUR_ASSIGNED,
                    "Nouvelle tournée " + tour.getCode(),
                    "Tournée du %s : %d arrêt(s), %d ressource(s).".formatted(date.format(DAY), tour.getStops().size(), crew.size()),
                    "tours", tour.getId(), tour.getCode()));
        }
        record(actor, "TOUR_CREATED", tour, Map.of("date", date.toString(), "requests", dto.requestCodes()));
        return toDtos(List.of(tour)).getFirst();
    }

    // ------------------------------------------------------------------ terrain

    public TourDto start(String code, AppUser actor) {
        Tour tour = find(code);
        requireCrew(actor, tour);
        if (tour.getStatus() != TourStatus.PLANNED) throw new BusinessRuleException("La tournée " + code + " n'est pas PLANNED");
        if (tour.getDate().isAfter(LocalDate.now(ResourceService.ZONE))) {
            throw new BusinessRuleException("La tournée " + code + " est prévue le " + tour.getDate().format(DAY));
        }
        tour.setStatus(TourStatus.IN_PROGRESS);
        tour.setStartedAt(now());
        Tour saved = tours.save(tour);
        for (HarvestRequest r : requestsOf(saved)) {
            harvestRequests.applyTourTransition(r, HarvestRequestStatus.IN_PROGRESS, saved.getId(), actor, null, null);
        }
        record(actor, "TOUR_STARTED", saved, Map.of());
        return toDtos(List.of(saved)).getFirst();
    }

    /** Compte rendu d'un arrêt : DONE -> demande COMPLETED ; SKIPPED -> demande VALIDATED, à replanifier. */
    public TourDto recordStop(String code, int order, StopUpdateDto dto, AppUser actor) {
        Tour tour = find(code);
        requireCrew(actor, tour);
        if (tour.getStatus() != TourStatus.IN_PROGRESS) throw new BusinessRuleException("La tournée " + code + " n'est pas en cours");
        Tour.Stop stop = tour.getStops().stream().filter(s -> s.getOrder() == order).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Arrêt " + order + " inconnu dans " + code));
        if (stop.getStatus() != StopStatus.PENDING) throw new BusinessRuleException("L'arrêt " + order + " est déjà " + stop.getStatus());

        stop.setStatus(dto.status());
        stop.setCollectedQuantityKg(dto.status() == StopStatus.DONE ? dto.collectedQuantityKg() : null);
        Tour saved = tours.save(tour); // @Version : deux comptes rendus simultanés ne s'écrasent pas

        HarvestRequest r = requests.findById(stop.getHarvestRequestId()).orElseThrow();
        if (dto.status() == StopStatus.DONE) {
            harvestRequests.applyTourTransition(r, HarvestRequestStatus.COMPLETED, saved.getId(), actor, "Collecte terminée",
                    "La collecte de votre demande %s est terminée : %.0f kg ramassés.".formatted(r.getCode(), dto.collectedQuantityKg()));
        } else {
            harvestRequests.applyTourTransition(r, HarvestRequestStatus.VALIDATED, null, actor, "Collecte reportée",
                    "La collecte de votre demande %s n'a pas pu avoir lieu ; elle sera replanifiée.".formatted(r.getCode()));
        }
        record(actor, "TOUR_STOP_" + dto.status(), saved, Map.of("order", order, "requestCode", r.getCode()));
        return toDtos(List.of(saved)).getFirst();
    }

    public TourDto complete(String code, AppUser actor) {
        Tour tour = find(code);
        requireCrew(actor, tour);
        if (tour.getStatus() != TourStatus.IN_PROGRESS) throw new BusinessRuleException("La tournée " + code + " n'est pas en cours");
        List<Integer> pending = tour.getStops().stream().filter(s -> s.getStatus() == StopStatus.PENDING).map(Tour.Stop::getOrder).toList();
        if (!pending.isEmpty()) throw new BusinessRuleException("Arrêts sans compte rendu : " + pending);
        tour.setStatus(TourStatus.COMPLETED);
        tour.setCompletedAt(now());
        Tour saved = tours.save(tour);
        record(actor, "TOUR_COMPLETED", saved, Map.of());
        return toDtos(List.of(saved)).getFirst();
    }

    /** Annulation d'une tournée pas encore commencée : ses demandes reviennent à VALIDATED, ses ressources sont libérées. */
    public TourDto cancel(String code, AppUser actor) {
        requireManager(actor);
        Tour tour = find(code);
        if (tour.getStatus() != TourStatus.PLANNED) throw new BusinessRuleException("Seule une tournée PLANNED peut être annulée");
        tour.setStatus(TourStatus.CANCELLED);
        Tour saved = tours.save(tour);
        for (HarvestRequest r : requestsOf(saved)) {
            harvestRequests.applyTourTransition(r, HarvestRequestStatus.VALIDATED, null, actor, "Tournée annulée",
                    "La tournée %s est annulée ; votre demande %s sera replanifiée.".formatted(saved.getCode(), r.getCode()));
        }
        record(actor, "TOUR_CANCELLED", saved, Map.of());
        return toDtos(List.of(saved)).getFirst();
    }

    // ------------------------------------------------------------------ lecture

    public TourDto get(String code, AppUser actor) {
        requireStaff(actor);
        return toDtos(List.of(find(code))).getFirst();
    }

    /** Chefs d'équipe actifs, proposés au responsable lors de la planification. */
    public List<TeamLeader> teamLeaders(AppUser actor) {
        requireManager(actor);
        return users.findActiveContactsByRole(AppUser.TEAM_LEADER).stream()
                .map(e -> new TeamLeader(e.getKey(), e.getValue())).toList();
    }

    public record TeamLeader(String email, String fullName) {}

    /**
     * Pressoirs actifs proposés comme destination d'une tournée, avec leur capacité disponible.
     * Lecture seule pour le responsable de collecte, qui n'a pas accès à l'API /api/presses du lot 3.
     */
    public List<PressOption> activePresses(AppUser actor) {
        requireManager(actor);
        return presses.findByStatus(isims.oliveconnect.entity.enums.PressStatus.ACTIVE).stream()
                .sorted(java.util.Comparator.comparing(isims.oliveconnect.entity.Press::getCode))
                .map(p -> new PressOption(p.getCode(), p.getName(), p.getAvailableCapacityKg())).toList();
    }

    public record PressOption(String code, String name, double availableCapacityKg) {}

    public List<TourDto> list(LocalDate from, LocalDate to, AppUser actor) {
        requireStaff(actor);
        if (to.isBefore(from)) throw new IllegalArgumentException("La date de fin précède la date de début");
        if (ChronoUnit.DAYS.between(from, to) > 92) throw new IllegalArgumentException("Période limitée à 3 mois");
        return toDtos(tours.findByDateBetweenOrderByDateAsc(from.minusDays(1), to.plusDays(1)));
    }

    // ------------------------------------------------------------------ interne

    private void checkNotBooked(List<Resource> crew, LocalDate date) {
        Map<String, String> codeById = crew.stream().collect(Collectors.toMap(Resource::getId, Resource::getCode));
        List<String> conflicts = new ArrayList<>();
        for (Tour t : tours.findByDateAndStatusIn(date, ACTIVE)) {
            t.getResourceIds().stream().filter(codeById::containsKey)
                    .forEach(id -> conflicts.add(codeById.get(id) + " dans " + t.getCode()));
        }
        if (!conflicts.isEmpty()) {
            throw new BusinessRuleException("Ressources déjà réservées le " + date.format(DAY) + " : " + String.join(", ", conflicts));
        }
    }

    private Tour saveNew(LocalDate date, List<Resource> crew, List<HarvestRequest> ordered, String pressId,
                         String teamLeaderId, Instant now) {
        for (int attempt = 0; ; attempt++) {
            var tour = new Tour();
            tour.setCode(nextCode());
            tour.setDate(date);
            tour.setStatus(TourStatus.PLANNED);
            tour.setTeamLeaderId(teamLeaderId);
            tour.setPressId(pressId);
            tour.setResourceIds(crew.stream().map(Resource::getId).toList());
            List<Tour.Stop> stops = new ArrayList<>();
            for (int i = 0; i < ordered.size(); i++) {
                var stop = new Tour.Stop();
                stop.setOrder(i + 1);
                stop.setHarvestRequestId(ordered.get(i).getId());
                stop.setOrchardId(ordered.get(i).getOrchardId());
                stop.setStatus(StopStatus.PENDING);
                stops.add(stop);
            }
            tour.setStops(stops);
            tour.setCreatedAt(now);
            tour.setDataOrigin(DataOrigin.USER_ENTRY);
            try {
                return tours.save(tour);
            } catch (DuplicateKeyException e) {
                if (attempt >= 2) throw e;
            }
        }
    }

    private List<HarvestRequest> requestsOf(Tour tour) {
        return requests.findAllById(tour.getStops().stream().map(Tour.Stop::getHarvestRequestId).toList());
    }

    private Tour find(String code) {
        return tours.findByCode(code).orElseThrow(() -> new TourNotFoundException(code));
    }

    private static void requireManager(AppUser actor) {
        if (!actor.hasAnyRole(AppUser.COLLECTION_MANAGER, AppUser.ADMIN)) {
            throw new AccessDeniedException("Réservé au responsable de collecte");
        }
    }

    /** Responsable, admin, ou chef d'équipe de cette tournée (ou de toute tournée sans chef désigné). */
    private static void requireCrew(AppUser actor, Tour tour) {
        if (actor.hasAnyRole(AppUser.COLLECTION_MANAGER, AppUser.ADMIN)) return;
        if (AppUser.TEAM_LEADER.equals(actor.role())
                && (tour.getTeamLeaderId() == null || tour.getTeamLeaderId().equals(actor.id()))) return;
        throw new AccessDeniedException("Réservé au chef d'équipe de la tournée " + tour.getCode());
    }

    private static void requireStaff(AppUser actor) {
        if (AppUser.FARMER.equals(actor.role())) throw new AccessDeniedException("Réservé au personnel de la coopérative");
    }

    private void record(AppUser actor, String action, Tour tour, Map<String, Object> details) {
        Map<String, Object> d = new HashMap<>(details);
        d.put("code", tour.getCode());
        history.save(new OperationHistory(null, actor.id(), action, "tours", tour.getId(), now(), d, DataOrigin.USER_ENTRY));
    }

    private String nextCode() {
        int max = tours.findAll().stream().map(Tour::getCode)
                .filter(c -> c != null && c.matches("TOUR-\\d{3,6}"))
                .mapToInt(c -> Integer.parseInt(c.substring(PREFIX.length())))
                .max().orElse(0);
        return String.format("%s%03d", PREFIX, max + 1);
    }

    private List<TourDto> toDtos(List<Tour> list) {
        Map<String, String> resourceCodes = references.codesByIds("resources", list.stream().flatMap(t -> t.getResourceIds().stream()).toList());
        Map<String, String> requestCodes = references.codesByIds("harvestRequests",
                list.stream().flatMap(t -> t.getStops().stream()).map(Tour.Stop::getHarvestRequestId).toList());
        Map<String, String> orchardCodes = references.codesByIds("orchards",
                list.stream().flatMap(t -> t.getStops().stream()).map(Tour.Stop::getOrchardId).toList());
        Map<String, String> pressCodes = references.codesByIds("presses", list.stream().map(Tour::getPressId).filter(Objects::nonNull).toList());
        Map<String, String> leaders = users.emailsByIds(list.stream().map(Tour::getTeamLeaderId).filter(Objects::nonNull).toList());
        return list.stream().map(t -> new TourDto(t.getCode(), t.getDate(), t.getStatus(),
                t.getTeamLeaderId() == null ? null : leaders.get(t.getTeamLeaderId()),
                t.getPressId() == null ? null : pressCodes.get(t.getPressId()),
                t.getResourceIds().stream().map(resourceCodes::get).filter(Objects::nonNull).sorted().toList(),
                t.getStops().stream().map(s -> new TourDto.StopDto(s.getOrder(), requestCodes.get(s.getHarvestRequestId()),
                        orchardCodes.get(s.getOrchardId()), s.getPlannedAt(), s.getStatus(), s.getCollectedQuantityKg())).toList(),
                t.getStartedAt(), t.getCompletedAt(), t.getVersion(), t.getDataOrigin())).toList();
    }

    private static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MILLIS);
    }
}
