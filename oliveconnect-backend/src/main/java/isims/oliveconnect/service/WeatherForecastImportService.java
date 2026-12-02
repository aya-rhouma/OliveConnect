package isims.oliveconnect.service;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import isims.oliveconnect.dto.ImportJobDto;
import isims.oliveconnect.entity.ImportJob;
import isims.oliveconnect.entity.WeatherForecast;
import isims.oliveconnect.entity.enums.ImportStatus;
import isims.oliveconnect.repository.ImportJobRepository;
import isims.oliveconnect.repository.WeatherForecastRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/** Import quotidien des conditions courantes et des prévisions à sept jours. */
@Service
public class WeatherForecastImportService {
    public static final String SOURCE = "OPEN_METEO";
    private static final ZoneId ZONE = ZoneId.of("Africa/Tunis");
    private final ImportJobRepository jobs;
    private final WeatherForecastRepository forecasts;
    private final ObjectMapper mapper;
    private final RestClient client = RestClient.create();
    private final String configuredLocations;

    public WeatherForecastImportService(ImportJobRepository jobs, WeatherForecastRepository forecasts,
                                        ObjectMapper mapper,
                                        @Value("${oliveconnect.weather.locations:}") String configuredLocations) {
        this.jobs = jobs;
        this.forecasts = forecasts;
        this.mapper = mapper;
        this.configuredLocations = configuredLocations;
    }

    @Scheduled(cron = "${oliveconnect.weather.forecast-cron:0 25 6 * * *}", zone = "Africa/Tunis")
    public void importDaily() { importForecasts(); }

    public ImportJobDto importForecasts() {
        ImportJob job = jobs.save(new ImportJob(null, SOURCE, Instant.now(), null, ImportStatus.RUNNING,
                0, 0, 0, 0, new ArrayList<>(), null));
        boolean failed = false;
        try {
            List<Location> locations = parseLocations();
            if (locations.isEmpty()) throw new IllegalStateException("Aucun emplacement météo configuré.");
            for (Location location : locations) {
                try { importLocation(location, job); }
                catch (RuntimeException ex) { reject(job, location.id + " : " + message(ex)); }
                jobs.save(job);
            }
        } catch (RuntimeException ex) {
            reject(job, message(ex));
            failed = true;
        }
        job.setFinishedAt(Instant.now());
        job.setStatus(failed || (job.getReadCount() == 0 && job.getRejectedCount() > 0)
                ? ImportStatus.FAILED : job.getRejectedCount() > 0 ? ImportStatus.PARTIAL : ImportStatus.SUCCESS);
        return toDto(jobs.save(job));
    }

    private void importLocation(Location location, ImportJob job) {
        String body = client.get().uri(uri -> uri.scheme("https").host("api.open-meteo.com")
                .path("/v1/forecast").queryParam("latitude", location.latitude)
                .queryParam("longitude", location.longitude).queryParam("timezone", "Africa/Tunis")
                .queryParam("forecast_days", 7)
                .queryParam("current", "temperature_2m,relative_humidity_2m,apparent_temperature,is_day,precipitation,rain,showers,weather_code,cloud_cover,pressure_msl,wind_speed_10m,wind_direction_10m,wind_gusts_10m")
                .queryParam("daily", "weather_code,temperature_2m_max,temperature_2m_min,precipitation_sum,precipitation_probability_max,wind_speed_10m_max,uv_index_max,sunrise,sunset")
                .build()).retrieve().body(String.class);
        try {
            if (body == null || body.isBlank()) throw new IllegalStateException("Réponse Open-Meteo vide.");
            JsonNode root = mapper.readTree(body);
            JsonNode dates = root.path("daily").path("time");
            if (!dates.isArray() || dates.isEmpty()) throw new IllegalStateException("Aucune prévision retournée.");
            Instant importedAt = Instant.now();
            for (int i = 0; i < dates.size(); i++) {
                LocalDate day = LocalDate.parse(dates.get(i).asString());
                Instant date = day.atStartOfDay(ZONE).toInstant();
                job.setReadCount(job.getReadCount() + 1);
                var previous = forecasts.findByLocationIdAndDateAndSource(location.id, date, SOURCE);
                var row = new WeatherForecast(previous.map(WeatherForecast::id).orElse(null), location.id, date, SOURCE,
                        intValue(root.path("daily").path("weather_code"), i),
                        number(root.path("daily").path("temperature_2m_max"), i),
                        number(root.path("daily").path("temperature_2m_min"), i),
                        number(root.path("daily").path("precipitation_sum"), i),
                        number(root.path("daily").path("precipitation_probability_max"), i),
                        number(root.path("daily").path("wind_speed_10m_max"), i),
                        number(root.path("daily").path("uv_index_max"), i),
                        instant(root.path("daily").path("sunrise"), i), instant(root.path("daily").path("sunset"), i),
                        i == 0 ? scalar(root.path("current").path("temperature_2m")) : null,
                        i == 0 ? scalar(root.path("current").path("apparent_temperature")) : null,
                        i == 0 ? scalar(root.path("current").path("relative_humidity_2m")) : null,
                        i == 0 ? scalar(root.path("current").path("precipitation")) : null,
                        i == 0 ? scalar(root.path("current").path("cloud_cover")) : null,
                        i == 0 ? scalar(root.path("current").path("pressure_msl")) : null,
                        i == 0 ? scalar(root.path("current").path("wind_speed_10m")) : null,
                        i == 0 && root.path("current").path("wind_direction_10m").isNumber() ? root.path("current").path("wind_direction_10m").asInt() : null,
                        i == 0 ? scalar(root.path("current").path("wind_gusts_10m")) : null,
                        i == 0 && root.path("current").path("is_day").isBoolean() ? root.path("current").path("is_day").asBoolean() : null,
                        importedAt, location.latitude, location.longitude);
                forecasts.save(row);
                if (previous.isPresent()) job.setUpdatedCount(job.getUpdatedCount() + 1);
                else job.setInsertedCount(job.getInsertedCount() + 1);
            }
        } catch (RuntimeException ex) { throw new IllegalStateException("Réponse Open-Meteo illisible : " + message(ex), ex); }
    }

    public List<Location> locations() { return parseLocations(); }

    private List<Location> parseLocations() {
        List<Location> result = new ArrayList<>();
        if (configuredLocations == null || configuredLocations.isBlank()) return result;
        for (String item : configuredLocations.split(";")) {
            String[] parts = item.trim().split(":");
            if (parts.length != 3) throw new IllegalArgumentException("Emplacement météo invalide : ID:latitude:longitude attendu.");
            result.add(new Location(parts[0].trim(), Double.parseDouble(parts[1]), Double.parseDouble(parts[2])));
        }
        return result;
    }

    private static Double number(JsonNode array, int index) {
        JsonNode n = array.path(index);
        return n.isNumber() && Double.isFinite(n.asDouble()) ? n.asDouble() : null;
    }
    private static Double scalar(JsonNode n) { return n.isNumber() && Double.isFinite(n.asDouble()) ? n.asDouble() : null; }
    private static Integer intValue(JsonNode array, int index) {
        JsonNode n = array.path(index);
        return n.isNumber() ? n.asInt() : null;
    }
    private static Instant instant(JsonNode array, int index) {
        JsonNode n = array.path(index);
        return n.isTextual() ? LocalDateTime.parse(n.asString()).atZone(ZONE).toInstant() : null;
    }
    private static void reject(ImportJob job, String reason) {
        job.setRejectedCount(job.getRejectedCount() + 1);
        if (job.getErrors().size() < 50) job.getErrors().add(reason);
    }
    private static String message(RuntimeException ex) { return ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage(); }
    private static ImportJobDto toDto(ImportJob job) {
        return new ImportJobDto(job.getId(), job.getSource(), job.getStartedAt(), job.getFinishedAt(), job.getStatus(),
                job.getReadCount(), job.getInsertedCount(), job.getUpdatedCount(), job.getRejectedCount(), job.getErrors(), job.getTriggeredBy());
    }

    public record Location(String id, double latitude, double longitude) {}
}
