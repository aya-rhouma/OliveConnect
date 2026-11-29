package isims.oliveconnect.service;

import isims.oliveconnect.dto.AlertCreateDto;
import isims.oliveconnect.dto.AlertDto;
import isims.oliveconnect.dto.AlertStatusUpdateDto;
import isims.oliveconnect.dto.NotificationRequest;
import isims.oliveconnect.dto.PageResponseDto;
import isims.oliveconnect.entity.Alert;
import isims.oliveconnect.entity.Orchard;
import isims.oliveconnect.entity.enums.AlertStatus;
import isims.oliveconnect.entity.enums.DataOrigin;
import isims.oliveconnect.entity.enums.NotificationType;
import isims.oliveconnect.entity.enums.Role;
import isims.oliveconnect.exception.BusinessRuleException;
import isims.oliveconnect.exception.DuplicateResourceException;
import isims.oliveconnect.exception.ResourceNotFoundException;
import isims.oliveconnect.repository.AlertRepository;
import isims.oliveconnect.security.AuthUser;
import isims.oliveconnect.security.FarmerAccess;
import org.bson.types.ObjectId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Alertes terrain (T33) : signalement géolocalisé, suivi des statuts, notification des responsables de collecte.
 * Un agriculteur ne voit que ses alertes. farmerId est recopié depuis le verger, jamais saisi.
 */
@Service
public class AlertService {

    private static final Logger log = LoggerFactory.getLogger(AlertService.class);

    private final AlertRepository alerts;
    private final OrchardService orchards;
    private final NotificationService notifications;
    private final FarmerAccess access;

    public AlertService(AlertRepository alerts, OrchardService orchards, NotificationService notifications,
                        FarmerAccess access) {
        this.alerts = alerts;
        this.orchards = orchards;
        this.notifications = notifications;
        this.access = access;
    }

    public PageResponseDto<AlertDto> list(AlertStatus status, int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, Lot1Support.MAX_PAGE_SIZE),
                Sort.by(Sort.Direction.DESC, "createdAt"));
        ObjectId only = access.restrictedFarmerId();
        Page<Alert> result;
        if (only != null) {
            result = status == null
                    ? alerts.findByFarmerId(only, pageable)
                    : alerts.findByFarmerIdAndStatus(only, status, pageable);
        } else if (status != null) {
            result = alerts.findByStatus(status, pageable);
        } else {
            result = alerts.findAll(pageable);
        }
        List<AlertDto> content = result.getContent().stream().map(Lot1Mapper::alertDto).toList();
        return new PageResponseDto<>(content, result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages());
    }

    public AlertDto get(String ref) {
        return Lot1Mapper.alertDto(find(ref));
    }

    public AlertDto create(AlertCreateDto request) {
        AuthUser me = access.currentUser();
        Orchard orchard = orchards.find(request.orchardId()); // 404 si absent ou d'un autre agriculteur

        Instant now = Lot1Support.now();
        Alert alert = new Alert();
        alert.setFarmerId(orchard.getFarmerId());
        alert.setOrchardId(orchard.getId());
        alert.setType(request.type());
        alert.setSeverity(request.severity());
        alert.setStatus(AlertStatus.OPEN);
        alert.setDescription(request.description().trim());
        alert.setLocation(Lot1Mapper.toPoint(request.location()));
        alert.setCreatedBy(me.id());
        alert.setStatusHistory(new ArrayList<>());
        alert.getStatusHistory().add(change(AlertStatus.OPEN, now, me.id(), "Signalement initial"));
        alert.setCreatedAt(now);
        alert.setUpdatedAt(now);
        alert.setDataOrigin(DataOrigin.USER_ENTRY);

        Alert saved = insert(alert);
        notifyManagers(saved, orchard);
        return Lot1Mapper.alertDto(saved);
    }

    /** Fait avancer l'alerte : OPEN, ACKNOWLEDGED, IN_PROGRESS, RESOLVED, CLOSED (réouverture RESOLVED vers IN_PROGRESS). */
    public AlertDto updateStatus(String ref, AlertStatusUpdateDto request) {
        Alert alert = find(ref);
        AuthUser me = access.currentUser();
        AlertStatus target = request.status();
        if (!allowed(alert.getStatus(), target)) {
            throw new BusinessRuleException("Transition interdite : " + alert.getStatus() + " vers " + target);
        }
        Instant now = Lot1Support.now();
        String comment = request.comment() == null || request.comment().isBlank() ? null : request.comment().trim();
        alert.getStatusHistory().add(change(target, now, me.id(), comment));
        alert.setStatus(target);
        if (alert.getHandledBy() == null) {
            alert.setHandledBy(me.id());
        }
        alert.setUpdatedAt(now);
        return Lot1Mapper.alertDto(alerts.save(alert));
    }

    // ------------------------------------------------------------------ interne

    /** Alerte visible par l'utilisateur courant ; 404 sinon (même réponse si c'est celle d'un autre). */
    private Alert find(String ref) {
        Optional<Alert> found = Lot1Support.isId(ref)
                ? alerts.findById(new ObjectId(ref))
                : alerts.findByCode(ref);
        Alert alert = found.orElseThrow(() -> new ResourceNotFoundException(ref));
        ObjectId only = access.restrictedFarmerId();
        if (only != null && !only.equals(alert.getFarmerId())) {
            throw new ResourceNotFoundException(ref);
        }
        return alert;
    }

    static boolean allowed(AlertStatus from, AlertStatus to) {
        return switch (from) {
            case OPEN -> to == AlertStatus.ACKNOWLEDGED;
            case ACKNOWLEDGED -> to == AlertStatus.IN_PROGRESS;
            case IN_PROGRESS -> to == AlertStatus.RESOLVED;
            case RESOLVED -> to == AlertStatus.CLOSED || to == AlertStatus.IN_PROGRESS;
            case CLOSED -> false;
        };
    }

    private static Alert.StatusChange change(AlertStatus status, Instant at, ObjectId by, String comment) {
        Alert.StatusChange change = new Alert.StatusChange();
        change.setStatus(status);
        change.setAt(at);
        change.setBy(by);
        change.setComment(comment);
        return change;
    }

    /** Une notification manquée ne doit jamais faire échouer la création de l'alerte. */
    private void notifyManagers(Alert alert, Orchard orchard) {
        try {
            String description = alert.getDescription();
            String shortDescription = description.length() > 700 ? description.substring(0, 700) + "..." : description;
            String message = "Alerte " + alert.getType() + " (gravité " + alert.getSeverity() + ") sur le verger "
                    + orchard.getCode() + " : " + shortDescription;
            notifications.notifyRole(Role.COLLECTION_MANAGER.name(), new NotificationRequest(
                    NotificationType.ALERT_CREATED, "Nouvelle alerte " + alert.getSeverity(), message,
                    "alerts", Lot1Support.hex(alert.getId()), alert.getCode()));
        } catch (RuntimeException e) {
            log.warn("Notification de l'alerte {} non envoyée : {}", alert.getCode(), e.getMessage());
        }
    }

    private Alert insert(Alert alert) {
        for (int attempt = 0; attempt < Lot1Support.CODE_ATTEMPTS; attempt++) {
            alert.setCode(Lot1Support.newCode(Lot1Support.ALERT));
            try {
                return alerts.insert(alert);
            } catch (DuplicateKeyException e) {
                // collision de code : on retente avec un nouveau code
            }
        }
        throw new DuplicateResourceException("Impossible de générer un code d'alerte unique, réessayez");
    }
}
