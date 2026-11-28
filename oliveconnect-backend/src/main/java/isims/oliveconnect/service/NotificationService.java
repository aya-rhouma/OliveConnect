package isims.oliveconnect.service;

import isims.oliveconnect.dto.NotificationDto;
import isims.oliveconnect.dto.NotificationRequest;
import isims.oliveconnect.entity.Notification;
import isims.oliveconnect.entity.enums.DataOrigin;
import isims.oliveconnect.exception.NotificationNotFoundException;
import isims.oliveconnect.repository.NotificationRepository;
import jakarta.validation.Validator;
import org.bson.types.ObjectId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Service de notifications (T22), livré tôt pour les autres lots.
 *
 * <p>Envoi : {@link #notifyUser}, {@link #notifyFarmer} et {@link #notifyRole}. Ces méthodes ne lèvent
 * pas d'exception quand aucun destinataire n'est trouvé : elles renvoient une liste vide et le
 * signalent dans les logs, pour qu'une notification manquée ne fasse pas échouer l'opération
 * métier qui l'a déclenchée (création d'une alerte, changement de statut...).
 *
 * <p>Lecture : {@link #listForUser}, {@link #countUnread}, {@link #markAsRead}, {@link #markAllAsRead},
 * toujours limitées aux notifications de l'utilisateur concerné.
 */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);
    static final int MAX_PAGE_SIZE = 50;

    private final NotificationRepository repository;
    private final UserDirectory users;
    private final MongoTemplate mongo;
    private final Validator validator;

    public NotificationService(NotificationRepository repository, UserDirectory users,
                               MongoTemplate mongo, Validator validator) {
        this.repository = repository;
        this.users = users;
        this.mongo = mongo;
        this.validator = validator;
    }

    // ------------------------------------------------------------------ envoi

    /** Notifie un utilisateur précis (ex. le chef d'équipe d'une tournée). */
    public List<NotificationDto> notifyUser(String userId, NotificationRequest request) {
        validate(request);
        if (!users.isActiveUser(userId)) {
            log.warn("Notification {} non envoyée : utilisateur {} inconnu ou désactivé", request.type(), userId);
            return List.of();
        }
        return List.of(toDto(repository.save(build(userId, request))));
    }

    /** Notifie le compte de l'agriculteur (ex. changement de statut de sa demande de récolte). */
    public List<NotificationDto> notifyFarmer(String farmerId, NotificationRequest request) {
        validate(request);
        return users.findUserIdByFarmerId(farmerId)
                .map(userId -> List.of(toDto(repository.save(build(userId, request)))))
                .orElseGet(() -> {
                    log.warn("Notification {} non envoyée : aucun compte pour l'agriculteur {}", request.type(), farmerId);
                    return List.of();
                });
    }

    /** Notifie tous les comptes actifs d'un rôle (ex. COLLECTION_MANAGER pour une nouvelle alerte). */
    public List<NotificationDto> notifyRole(String role, NotificationRequest request) {
        validate(request);
        List<String> recipients = users.findUserIdsByRole(role);
        if (recipients.isEmpty()) {
            log.warn("Notification {} non envoyée : aucun compte actif avec le rôle {}", request.type(), role);
            return List.of();
        }
        return repository.saveAll(recipients.stream().map(id -> build(id, request)).toList())
                .stream().map(this::toDto).toList();
    }

    // --------------------------------------------------------------- lecture

    /** Notifications de l'utilisateur, les plus récentes d'abord (taille de page limitée à 50). */
    public Page<NotificationDto> listForUser(String userId, int page, int size) {
        var pageable = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE));
        return repository.findByUserIdOrderByCreatedAtDesc(userId, pageable).map(this::toDto);
    }

    public long countUnread(String userId) {
        return repository.countByUserIdAndReadFalse(userId);
    }

    /** Marque une notification comme lue ; 404 si elle n'existe pas ou appartient à un autre utilisateur. */
    public NotificationDto markAsRead(String userId, String notificationId) {
        Notification notification = repository.findById(notificationId)
                .filter(n -> n.getUserId().equals(userId))
                .orElseThrow(() -> new NotificationNotFoundException(notificationId));
        if (!notification.isRead()) {
            notification.setRead(true);
            notification.setReadAt(now());
            notification = repository.save(notification);
        }
        return toDto(notification);
    }

    /** Marque toutes les notifications non lues de l'utilisateur comme lues ; renvoie leur nombre. */
    public long markAllAsRead(String userId) {
        if (!isObjectId(userId)) return 0;
        Query unread = Query.query(Criteria.where("userId").is(new ObjectId(userId)).and("read").is(false));
        Update update = new Update().set("read", true).set("readAt", now());
        return mongo.updateMulti(unread, update, Notification.class).getModifiedCount();
    }

    // ------------------------------------------------------------- interne

    private Notification build(String userId, NotificationRequest request) {
        var n = new Notification();
        n.setUserId(userId);
        n.setType(request.type());
        n.setTitle(request.title());
        n.setMessage(request.message());
        n.setEntityType(request.entityType());
        n.setEntityId(isObjectId(request.entityId()) ? request.entityId() : null);
        n.setEntityCode(request.entityCode());
        n.setRead(false);
        n.setCreatedAt(now());
        n.setDataOrigin(DataOrigin.USER_ENTRY);
        return n;
    }

    /** MongoDB ne conserve que les millisecondes : on tronque pour que le DTO renvoyé égale la valeur relue. */
    private static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MILLIS);
    }

    private static boolean isObjectId(String value) {
        return value != null && ObjectId.isValid(value);
    }

    private void validate(NotificationRequest request) {
        if (request == null) throw new IllegalArgumentException("La notification à envoyer est obligatoire");
        var violations = validator.validate(request);
        if (!violations.isEmpty()) {
            throw new IllegalArgumentException("Notification invalide : " + violations.stream()
                    .map(v -> v.getPropertyPath() + " " + v.getMessage())
                    .sorted().collect(Collectors.joining(", ")));
        }
    }

    private NotificationDto toDto(Notification n) {
        return new NotificationDto(n.getId(), n.getType(), n.getTitle(), n.getMessage(), n.getEntityType(),
                n.getEntityCode(), n.isRead(), n.getCreatedAt(), n.getReadAt());
    }
}
