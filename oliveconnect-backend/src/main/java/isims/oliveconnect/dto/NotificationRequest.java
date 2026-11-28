package isims.oliveconnect.dto;

import isims.oliveconnect.entity.enums.NotificationType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Contenu d'une notification à envoyer, utilisé par les autres lots via NotificationService.
 * Exemple (alerte du lot 1) :
 * <pre>
 * new NotificationRequest(NotificationType.ALERT_CREATED, "Nouvelle alerte",
 *         "Chute d'olives signalée sur ORCH-002", "alerts", alert.getId(), alert.getCode())
 * </pre>
 *
 * @param entityType nom de la collection concernée (ex. "harvestRequests", "alerts")
 * @param entityId   _id de l'objet concerné, ou null
 * @param entityCode code métier de l'objet (ex. "REQ-007"), ou null
 */
public record NotificationRequest(
        @NotNull NotificationType type,
        @NotBlank @Size(max = 120) String title,
        @NotBlank @Size(max = 1000) String message,
        String entityType,
        String entityId,
        @Pattern(regexp = "[A-Z]{3,6}-\\d{3,6}") String entityCode
) {}
