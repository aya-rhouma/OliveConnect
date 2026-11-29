package isims.oliveconnect.dto;

import isims.oliveconnect.entity.enums.AlertSeverity;
import isims.oliveconnect.entity.enums.AlertType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

/** farmerId n'est jamais saisi : le service le recopie depuis le verger. */
public record AlertCreateDto(
        @NotBlank String orchardId,
        @NotNull AlertType type,
        @NotNull AlertSeverity severity,
        @NotBlank String description,
        @NotNull @Valid GeoPointDto location
) {
}
