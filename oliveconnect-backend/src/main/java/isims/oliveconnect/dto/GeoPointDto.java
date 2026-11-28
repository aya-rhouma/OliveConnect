package isims.oliveconnect.dto;

import jakarta.validation.constraints.*;

/** Position en degrés. Converti en GeoJSON [longitude, latitude] pour MongoDB. */
public record GeoPointDto(
        @NotNull @DecimalMin("-180") @DecimalMax("180") Double longitude,
        @NotNull @DecimalMin("-90") @DecimalMax("90") Double latitude
) {
}
