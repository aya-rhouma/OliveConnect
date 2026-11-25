package isims.oliveconnect.dto;

import isims.oliveconnect.entity.enums.DataOrigin;
import isims.oliveconnect.entity.enums.PressStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.Instant;

/** Données exposées par l'API pour un pressoir. */
public record PressDto(
        @NotBlank @Pattern(regexp = "PRESS-\\d{3,6}") String code,
        @NotBlank @Size(min = 2, max = 120) String name,
        @NotNull @Valid LocationDto location,
        @Positive double capacityKg,
        @jakarta.validation.constraints.PositiveOrZero double availableCapacityKg,
        @NotNull PressStatus status,
        @Valid OpeningHoursDto openingHours,
        Instant updatedAt,
        @NotNull DataOrigin dataOrigin
) {
    public record LocationDto(
            @NotBlank @Pattern(regexp = "Point") String type,
            @NotNull @Size(min = 2, max = 2) java.util.List<@NotNull @DecimalMin("-180") @DecimalMax("180") Double> coordinates
    ) {}

    public record OpeningHoursDto(
            @NotBlank @Pattern(regexp = "([01]\\d|2[0-3]):[0-5]\\d") String openAt,
            @NotBlank @Pattern(regexp = "([01]\\d|2[0-3]):[0-5]\\d") String closeAt
    ) {}
}
