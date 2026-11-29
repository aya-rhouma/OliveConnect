package isims.oliveconnect.dto;

import isims.oliveconnect.entity.enums.PressStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/** Données nécessaires à la création d'un pressoir. */
public record PressCreateDto(
        @NotBlank @Pattern(regexp = "PRESS-\\d{3,6}") String code,
        @NotBlank @Size(min = 2, max = 120) String name,
        @NotNull @Valid PressDto.LocationDto location,
        @NotNull @Positive Double capacityKg,
        @NotNull @PositiveOrZero Double availableCapacityKg,
        @NotNull PressStatus status,
        @NotNull @Valid PressDto.OpeningHoursDto openingHours
) {}
