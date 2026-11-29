package isims.oliveconnect.dto;

import isims.oliveconnect.entity.enums.Quality;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

public record WeighingCreateDto(
        @NotBlank String tourCode,
        @NotBlank String orchardCode,
        @NotBlank String pressCode,
        @Positive double grossWeightKg,
        @PositiveOrZero double tareKg,
        @NotNull Quality quality
) {}
