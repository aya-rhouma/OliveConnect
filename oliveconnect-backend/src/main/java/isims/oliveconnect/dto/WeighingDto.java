package isims.oliveconnect.dto;

import isims.oliveconnect.entity.enums.DataOrigin;
import isims.oliveconnect.entity.enums.Quality;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.time.Instant;

/** Données exposées par l'API pour une pesée; les références sont des codes métier. */
public record WeighingDto(
        @NotBlank @Pattern(regexp = "WEIGH-\\d{3,6}") String code,
        @NotBlank String tourCode,
        @NotBlank String orchardCode,
        @NotBlank String farmerCode,
        @NotBlank @Pattern(regexp = "PRESS-\\d{3,6}") String pressCode,
        @Positive double grossWeightKg,
        @PositiveOrZero double tareKg,
        @PositiveOrZero double netWeightKg,
        @NotNull Quality quality,
        @NotNull Instant receivedAt,
        @NotNull DataOrigin dataOrigin
) {}
