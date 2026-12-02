package isims.oliveconnect.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/** Prévision journalière Open-Meteo associée à un emplacement configuré. */
@Document(collection = "weatherForecasts")
public record WeatherForecast(
        @Id String id,
        String locationId,
        Instant date,
        String source,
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
        Boolean isDay,
        Instant importedAt,
        double requestLat,
        double requestLon
) {}
