package isims.oliveconnect.dto;

import isims.oliveconnect.entity.enums.PressStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/** Remplacement des informations métier d'un pressoir ; le code reste immuable. */
public record PressUpdateDto(
        @NotBlank @Size(min = 2, max = 120) String name,
        @NotNull @Valid PressDto.LocationDto location,
        @NotNull @Positive Double capacityKg,
        @NotNull @PositiveOrZero Double availableCapacityKg,
        @NotNull PressStatus status,
        @NotNull @Valid PressDto.OpeningHoursDto openingHours
) {}
