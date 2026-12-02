package isims.oliveconnect.controller;

import isims.oliveconnect.dto.WeatherForecastDto;
import isims.oliveconnect.dto.WeatherLocationDto;
import isims.oliveconnect.entity.WeatherForecast;
import isims.oliveconnect.repository.WeatherForecastRepository;
import isims.oliveconnect.service.WeatherForecastImportService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

@RestController
@RequestMapping("/api/weather")
@PreAuthorize("hasAnyRole('ADMIN','FARMER','COLLECTION_MANAGER')")
public class WeatherController {
    private static final ZoneId ZONE = ZoneId.of("Africa/Tunis");
    private final WeatherForecastRepository forecasts;
    private final WeatherForecastImportService importer;

    public WeatherController(WeatherForecastRepository forecasts, WeatherForecastImportService importer) {
        this.forecasts = forecasts;
        this.importer = importer;
    }

    @GetMapping("/locations")
    public List<WeatherLocationDto> locations() {
        return importer.locations().stream().map(l -> new WeatherLocationDto(l.id(), l.latitude(), l.longitude())).toList();
    }

    @PostMapping("/imports")
    @PreAuthorize("hasRole('ADMIN')")
    @org.springframework.web.bind.annotation.ResponseStatus(HttpStatus.CREATED)
    public isims.oliveconnect.dto.ImportJobDto importNow() { return importer.importForecasts(); }

    @GetMapping("/forecast")
    public List<WeatherForecastDto> forecast(@RequestParam String locationId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        if (to.isBefore(from) || to.isAfter(from.plusDays(7))) throw new IllegalArgumentException("La période doit couvrir au plus sept jours.");
        Instant start = from.atStartOfDay(ZONE).toInstant();
        Instant end = to.plusDays(1).atStartOfDay(ZONE).toInstant().minusNanos(1);
        return forecasts.findByLocationIdAndDateBetweenOrderByDateAsc(locationId, start, end).stream()
                .map(WeatherController::dto).toList();
    }

    private static WeatherForecastDto dto(WeatherForecast row) {
        return new WeatherForecastDto(row.locationId(), row.date(), row.weatherCode(), row.temperatureMaxC(),
                row.temperatureMinC(), row.precipitationMm(), row.precipitationProbabilityPct(), row.windSpeedMaxKmh(),
                row.uvIndexMax(), row.sunrise(), row.sunset(), row.currentTemperatureC(), row.apparentTemperatureC(),
                row.humidityPct(), row.currentPrecipitationMm(), row.cloudCoverPct(), row.pressureMslHpa(),
                row.currentWindSpeedKmh(), row.currentWindDirectionDeg(), row.currentWindGustsKmh(), row.isDay());
    }
}
