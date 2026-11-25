package isims.oliveconnect.dto;

import isims.oliveconnect.entity.enums.NotificationType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

/**
 * Notification affichée dans la cloche. Pas de code métier (volume élevé) : l'id MongoDB sert
 * d'identifiant ; {@code entityCode} permet d'ouvrir l'objet concerné (ex. REQ-007).
 */
public record NotificationDto(
        String id,
        @NotNull NotificationType type,
        @NotBlank @Size(max = 120) String title,
        @NotBlank @Size(max = 1000) String message,
        String entityType,
        String entityCode,
        boolean read,
        @NotNull Instant createdAt,
        Instant readAt
) {}
