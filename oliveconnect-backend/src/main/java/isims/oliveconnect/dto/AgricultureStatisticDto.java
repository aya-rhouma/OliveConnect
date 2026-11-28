package isims.oliveconnect.dto;

import isims.oliveconnect.entity.enums.DataOrigin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;

/** Indicateur agricole importé pour un territoire et une année. */
public record AgricultureStatisticDto(
        @NotBlank String territory,
        String territoryLevel,
        @NotBlank String indicator,
        @Min(1900) @Max(2100) int year,
        double value,
        @NotBlank String unit,
        @NotBlank String source,
        @NotBlank String sourceDataset,
        @NotNull Instant importedAt,
        @NotNull DataOrigin dataOrigin
) {}
