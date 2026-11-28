package isims.oliveconnect.dto;

import java.time.Instant;

/** Format d'erreur unique de l'API (contrat T04). */
public record ErrorResponseDto(
        Instant timestamp,
        int status,
        String error,
        String message,
        String path
) {
}
