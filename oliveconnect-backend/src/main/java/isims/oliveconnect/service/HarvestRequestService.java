package isims.oliveconnect.service;

import isims.oliveconnect.dto.HarvestRequestCreateDto;
import isims.oliveconnect.dto.HarvestRequestDto;
import isims.oliveconnect.dto.NotificationRequest;
import isims.oliveconnect.dto.StatusChangeRequestDto;
import isims.oliveconnect.entity.HarvestRequest;
import isims.oliveconnect.entity.OperationHistory;
import isims.oliveconnect.entity.enums.DataOrigin;
import isims.oliveconnect.entity.enums.HarvestRequestStatus;
import isims.oliveconnect.entity.enums.HarvestRequestType;
import isims.oliveconnect.entity.enums.NotificationType;
import isims.oliveconnect.exception.BusinessRuleException;
import isims.oliveconnect.exception.HarvestRequestNotFoundException;
import isims.oliveconnect.repository.HarvestRequestRepository;
import isims.oliveconnect.repository.OperationHistoryRepository;
import isims.oliveconnect.security.AppUser;
import isims.oliveconnect.service.ReferenceDirectory.OrchardRef;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Workflow des demandes de récolte (T28) :
 * DECLARED -> VALIDATED -> PLANNED -> IN_PROGRESS -> COMPLETED, annulation avant la collecte.
 *
 * <ul>
 *   <li>L'agriculteur déclare une demande pour l'un de ses vergers, et peut l'annuler tant qu'elle
 *       n'est pas planifiée.</li>
 *   <li>Le responsable de collecte (ou l'admin) valide ou annule.</li>
 *   <li>PLANNED, IN_PROGRESS et COMPLETED sont posés par les tournées (T34), pas par cette API.</li>
 * </ul>
 * Chaque changement est historisé (statusHistory et operationHistory) et notifié à l'agriculteur.
 */
@Service
public class HarvestRequestService {

    static final int MAX_PAGE_SIZE = 50;
    private static final int MAX_HISTORY = 20; // borne du schéma init-lot2.js
    private static final String PREFIX = "REQ-";
    private static final Set<HarvestRequestStatus> SET_BY_TOURS =
            Set.of(HarvestRequestStatus.PLANNED, HarvestRequestStatus.IN_PROGRESS, HarvestRequestStatus.COMPLETED);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final HarvestRequestRepository requests;
    private final OperationHistoryRepository history;
    private final ReferenceDirectory references;
    private final UserDirectory users;
    private final NotificationService notifications;

    public HarvestRequestService(HarvestRequestRepository requests, OperationHistoryRepository history,
                                 ReferenceDirectory references, UserDirectory users,
                                 NotificationService notifications) {
        this.requests = requests;
        this.history = history;
        this.references = references;
        this.users = users;
        this.notifications = notifications;
    }

    // -------------------------------------------------------------- déclaration

    /** Déclaration par un agriculteur, pour l'un de ses vergers. */
    public HarvestRequestDto declare(HarvestRequestCreateDto dto, AppUser actor) {
        if (!actor.isFarmer()) {
            throw new AccessDeniedException("Seul un agriculteur peut déclarer une récolte");
        }
        OrchardRef orchard = references.findOrchardByCode(dto.orchardCode())
                .filter(o -> o.farmerId().equals(actor.farmerId()))
                // même réponse pour un verger inexistant ou celui d'un autre : on ne révèle rien
                .orElseThrow(() -> new IllegalArgumentException("Verger inconnu : " + dto.orchardCode()));

        Instant now = now();
        HarvestRequest saved = null;
        for (int attempt = 0; saved == null; attempt++) {
            var r = new HarvestRequest();
            r.setCode(nextCode());
            r.setOrchardId(orchard.id());
            r.setFarmerId(orchard.farmerId()); // copie pour filtrer et agréger sans jointure
            r.setType(dto.type());
            r.setPriority(dto.priority());
            r.setDesiredDate(dto.desiredDate());
            r.setEstimatedQuantityKg(dto.estimatedQuantityKg());
            r.setStatus(HarvestRequestStatus.DECLARED);
            r.setComment(blankToNull(dto.comment()));
            r.setDeclaredAt(now);
            r.setUpdatedAt(now);
            r.getStatusHistory().add(new HarvestRequest.StatusChange(HarvestRequestStatus.DECLARED, now, actor.id()));
            r.setDataOrigin(DataOrigin.USER_ENTRY);
            try {
                saved = requests.save(r);
            } catch (DuplicateKeyException e) { // deux déclarations simultanées : nouveau code
                if (attempt >= 2) throw e;
            }
        }

        record(actor, "HARVEST_REQUEST_DECLARED", saved, Map.of("orchardCode", orchard.code(), "type", dto.type().name()));
        boolean urgent = dto.type() == HarvestRequestType.URGENT;
        notifications.notifyRole(AppUser.COLLECTION_MANAGER, new NotificationRequest(NotificationType.REQUEST_DECLARED,
                urgent ? "Demande de récolte URGENTE" : "Nouvelle demande de récolte",
                "%s : %s, %.0f kg estimés, souhaitée le %s.".formatted(saved.getCode(), orchard.code(),
                        dto.estimatedQuantityKg(), dto.desiredDate().format(DAY)),
                "harvestRequests", saved.getId(), saved.getCode()));
        return toDtos(List.of(saved)).getFirst();
    }

    // ----------------------------------------------------------------- statut

    /**
     * Changement de statut depuis l'API : VALIDATED par le responsable, CANCELLED par le responsable
     * ou par l'agriculteur propriétaire (avant planification).
     */
    public HarvestRequestDto changeStatus(String code, StatusChangeRequestDto dto, AppUser actor) {
        HarvestRequest r = findVisible(code, actor);
        HarvestRequestStatus target = dto.targetStatus();
        boolean manager = actor.hasAnyRole(AppUser.COLLECTION_MANAGER, AppUser.ADMIN);

        if (!dto.version().equals(r.getVersion())) {
            throw new OptimisticLockingFailureException("La demande " + code + " a été modifiée entre-temps");
        }
        if (SET_BY_TOURS.contains(target)) {
            throw new BusinessRuleException("Le statut " + target + " est posé par la planification des tournées");
        }
        if (!r.getStatus().canTransitionTo(target)) {
            throw new BusinessRuleException("Passage de " + r.getStatus() + " à " + target + " impossible pour " + code);
        }
        if (target == HarvestRequestStatus.VALIDATED && !manager) {
            throw new AccessDeniedException("Seul le responsable de collecte valide une demande");
        }
        if (target == HarvestRequestStatus.VALIDATED && r.getStatus() != HarvestRequestStatus.DECLARED) {
            throw new BusinessRuleException("La demande " + code + " est dans une tournée : le retour à VALIDATED passe par la tournée");
        }
        if (target == HarvestRequestStatus.CANCELLED) {
            if (!manager && !actor.isFarmer()) {
                throw new AccessDeniedException("Annulation réservée à l'agriculteur ou au responsable de collecte");
            }
            if (r.getTourId() != null) {
                throw new BusinessRuleException("La demande " + code + " est dans une tournée : retirez-la de la tournée avant de l'annuler");
            }
        }

        boolean validated = target == HarvestRequestStatus.VALIDATED;
        HarvestRequest saved = apply(r, target, actor, dto.comment(),
                validated ? "Demande validée" : "Demande annulée",
                "Votre demande %s du %s est %s.".formatted(r.getCode(), r.getDesiredDate().format(DAY),
                        validated ? "validée par le responsable de collecte" : "annulée"));
        return toDtos(List.of(saved)).getFirst();
    }

    /**
     * Transition décidée par une tournée (T34) : planification, début de collecte, arrêt fait ou
     * sauté, annulation de la tournée. Met à jour {@code tourId}, l'historique, operationHistory et
     * prévient l'agriculteur si {@code farmerMessage} est fourni. @Version protège contre une
     * modification concurrente de la demande.
     */
    public HarvestRequest applyTourTransition(HarvestRequest r, HarvestRequestStatus target, String tourId,
                                              AppUser actor, String farmerTitle, String farmerMessage) {
        if (!r.getStatus().canTransitionTo(target)) {
            throw new BusinessRuleException("Passage de " + r.getStatus() + " à " + target + " impossible pour " + r.getCode());
        }
        r.setTourId(tourId);
        return apply(r, target, actor, null, farmerTitle, farmerMessage);
    }

    /** Historique, sauvegarde (@Version), operationHistory et notification de l'agriculteur. */
    private HarvestRequest apply(HarvestRequest r, HarvestRequestStatus target, AppUser actor, String comment,
                                 String farmerTitle, String farmerMessage) {
        HarvestRequestStatus from = r.getStatus();
        r.setStatus(target);
        Instant now = now();
        r.setUpdatedAt(now);
        if (comment != null && !comment.isBlank()) r.setComment(comment.trim());
        List<HarvestRequest.StatusChange> h = r.getStatusHistory();
        h.add(new HarvestRequest.StatusChange(target, now, actor.id()));
        if (h.size() > MAX_HISTORY) h.subList(0, h.size() - MAX_HISTORY).clear();
        HarvestRequest saved = requests.save(r); // @Version : refuse une modification concurrente

        record(actor, "HARVEST_REQUEST_STATUS_CHANGED", saved, Map.of("from", from.name(), "to", target.name()));
        // l'agriculteur est prévenu de tout changement qu'il n'a pas fait lui-même
        if (farmerMessage != null && !Objects.equals(actor.farmerId(), saved.getFarmerId())) {
            notifications.notifyFarmer(saved.getFarmerId(), new NotificationRequest(NotificationType.REQUEST_STATUS_CHANGED,
                    farmerTitle, farmerMessage, "harvestRequests", saved.getId(), saved.getCode()));
        }
        return saved;
    }


    // ---------------------------------------------------------------- lecture

    public HarvestRequestDto get(String code, AppUser actor) {
        return toDtos(List.of(findVisible(code, actor))).getFirst();
    }

    /** « Mes demandes » de l'agriculteur connecté, les plus récentes d'abord. */
    public Page<HarvestRequestDto> listMine(AppUser actor, int page, int size) {
        if (!actor.isFarmer()) throw new AccessDeniedException("Réservé aux comptes agriculteur");
        Page<HarvestRequest> found = requests.findByFarmerIdOrderByDeclaredAtDesc(actor.farmerId(),
                PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE)));
        return new PageImpl<>(toDtos(found.getContent()), found.getPageable(), found.getTotalElements());
    }

    /** Taille de page maximale de la file (la planification T53 charge jusqu'à 200 demandes validées). */
    static final int QUEUE_MAX_PAGE_SIZE = 200;

    /**
     * File du responsable de collecte, paginée : priorité puis date souhaitée (index
     * status/priority/desiredDate). Sans pagination, 100 000 demandes donnaient ~9 500 lignes à l'écran.
     */
    public Page<HarvestRequestDto> queue(Collection<HarvestRequestStatus> statuses, int page, int size, AppUser actor) {
        requireQueueAccess(actor);
        Collection<HarvestRequestStatus> wanted = statuses == null || statuses.isEmpty()
                ? List.of(HarvestRequestStatus.DECLARED, HarvestRequestStatus.VALIDATED) : statuses;
        Page<HarvestRequest> found = requests.findByStatusInOrderByPriorityAscDesiredDateAsc(wanted,
                PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, QUEUE_MAX_PAGE_SIZE)));
        return new PageImpl<>(toDtos(found.getContent()), found.getPageable(), found.getTotalElements());
    }

    /** Compteurs affichés au-dessus de la file, indépendants de la page affichée. */
    public QueueCounts queueCounts(AppUser actor) {
        requireQueueAccess(actor);
        return new QueueCounts(
                requests.countByStatus(HarvestRequestStatus.DECLARED),
                requests.countByStatus(HarvestRequestStatus.VALIDATED),
                requests.countByTypeAndStatusIn(HarvestRequestType.URGENT,
                        List.of(HarvestRequestStatus.DECLARED, HarvestRequestStatus.VALIDATED)));
    }

    public record QueueCounts(long declared, long validated, long urgent) {}

    private static void requireQueueAccess(AppUser actor) {
        if (!actor.hasAnyRole(AppUser.COLLECTION_MANAGER, AppUser.ADMIN, AppUser.TEAM_LEADER)) {
            throw new AccessDeniedException("File réservée au responsable de collecte");
        }
    }

    // ---------------------------------------------------------------- interne

    /** Un agriculteur ne voit que ses demandes ; les autres rôles voient tout. 404 sinon. */
    private HarvestRequest findVisible(String code, AppUser actor) {
        return requests.findByCode(code)
                .filter(r -> !AppUser.FARMER.equals(actor.role()) || r.getFarmerId().equals(actor.farmerId()))
                .orElseThrow(() -> new HarvestRequestNotFoundException(code));
    }

    private void record(AppUser actor, String action, HarvestRequest r, Map<String, Object> details) {
        Map<String, Object> d = new HashMap<>(details);
        d.put("code", r.getCode());
        history.save(new OperationHistory(null, actor.id(), action, "harvestRequests", r.getId(), now(), d,
                DataOrigin.USER_ENTRY));
    }

    /** REQ-001, REQ-002... ; comparaison numérique pour que REQ-1000 suive REQ-999. */
    private String nextCode() {
        int max = requests.findAll().stream()
                .map(HarvestRequest::getCode)
                .filter(c -> c != null && c.matches("REQ-\\d{3,6}"))
                .mapToInt(c -> Integer.parseInt(c.substring(PREFIX.length())))
                .max().orElse(0);
        return String.format("%s%03d", PREFIX, max + 1);
    }

    /** Conversion en DTO avec les codes métier (verger, agriculteur, tournée) chargés en une requête par collection. */
    private List<HarvestRequestDto> toDtos(List<HarvestRequest> list) {
        Map<String, String> orchards = references.codesByIds("orchards", list.stream().map(HarvestRequest::getOrchardId).toList());
        Map<String, String> farmers = references.codesByIds("farmers", list.stream().map(HarvestRequest::getFarmerId).toList());
        Map<String, String> tours = references.codesByIds("tours", list.stream().map(HarvestRequest::getTourId).filter(Objects::nonNull).toList());
        Map<String, String> emails = users.emailsByIds(list.stream()
                .flatMap(r -> r.getStatusHistory().stream()).map(HarvestRequest.StatusChange::getBy)
                .filter(Objects::nonNull).toList());
        return list.stream().map(r -> new HarvestRequestDto(
                r.getCode(), orchards.get(r.getOrchardId()), farmers.get(r.getFarmerId()),
                r.getType(), r.getPriority(), r.getDesiredDate(), r.getEstimatedQuantityKg(), r.getStatus(),
                r.getComment(), r.getTourId() == null ? null : tours.get(r.getTourId()),
                r.getDeclaredAt(), r.getUpdatedAt(),
                r.getStatusHistory().stream().map(s -> new HarvestRequestDto.StatusChangeDto(
                        s.getStatus(), s.getAt(), s.getBy() == null ? null : emails.get(s.getBy()))).toList(),
                r.getVersion(), r.getDataOrigin())).toList();
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MILLIS);
    }
}
