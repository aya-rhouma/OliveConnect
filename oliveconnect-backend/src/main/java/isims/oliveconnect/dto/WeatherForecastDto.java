package isims.oliveconnect.dto;

import java.time.Instant;

public record WeatherForecastDto(
        String locationId,
        Instant date,
        Integer weatherCode,
        Double temperatureMaxC,
        Double temperatureMinC,
        Double precipitationMm,
        Double precipitationProbabilityPct,
        Double windSpeedMaxKmh,
        Double uvIndexMax,
        Instant sunrise,
        Instant sunset,
        Double currentTemperatureC,
        Double apparentTemperatureC,
        Double humidityPct,
        Double currentPrecipitationMm,
        Double cloudCoverPct,
        Double pressureMslHpa,
        Double currentWindSpeedKmh,
        Integer currentWindDirectionDeg,
        Double currentWindGustsKmh,
        Boolean isDay
) {}
