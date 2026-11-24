package isims.oliveconnect.dto;

import isims.oliveconnect.entity.enums.DataOrigin;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.time.Instant;

/** Observation météo importée ou saisie. */
public record WeatherObservationDto(
        @NotBlank String locationId,
        @NotNull Instant date,
        @NotBlank String source,
        Double t2mC,
        Double t2mMaxC,
        Double t2mMinC,
        @PositiveOrZero Double precipitationMm,
        @DecimalMin("0") @DecimalMax("100") Double humidityPct,
        @PositiveOrZero Double windSpeedMs,
        @DecimalMin("-90") @DecimalMax("90") double requestLat,
        @DecimalMin("-180") @DecimalMax("180") double requestLon,
        @NotNull Instant importedAt,
        @NotNull DataOrigin dataOrigin
) {}
