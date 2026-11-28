package isims.oliveconnect.service;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import isims.oliveconnect.dto.ImportJobDto;
import isims.oliveconnect.entity.ImportJob;
import isims.oliveconnect.entity.WeatherObservation;
import isims.oliveconnect.entity.enums.DataOrigin;
import isims.oliveconnect.entity.enums.ImportStatus;
import isims.oliveconnect.repository.ImportJobRepository;
import isims.oliveconnect.repository.WeatherObservationRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** Import quotidien des observations météo NASA POWER dans le suivi commun des imports. */
@Service
public class NasaPowerImportService {
    private static final String SOURCE = "NASA_POWER";
    private static final String PARAMETERS = "T2M,T2M_MAX,T2M_MIN,PRECTOTCORR,RH2M,WS2M";
    private static final DateTimeFormatter NASA_DATE = DateTimeFormatter.BASIC_ISO_DATE;

    private final ImportJobRepository jobRepository;
    private final WeatherObservationRepository weatherRepository;
    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String configuredLocations;

    public NasaPowerImportService(ImportJobRepository jobRepository,
                                  WeatherObservationRepository weatherRepository,
                                  ObjectMapper objectMapper,
                                  @Value("${oliveconnect.weather.locations:}") String configuredLocations) {
        this.jobRepository = jobRepository;
        this.weatherRepository = weatherRepository;
        this.restClient = RestClient.create();
        this.objectMapper = objectMapper;
        this.configuredLocations = configuredLocations;
    }

    /** NASA publie parfois les observations avec retard; les sept derniers jours sont repris chaque matin. */
    @Scheduled(cron = "${oliveconnect.weather.import-cron:0 15 6 * * *}", zone = "Africa/Tunis")
    public void importDaily() {
        importPeriod(LocalDate.now(ZoneOffset.UTC).minusDays(7), LocalDate.now(ZoneOffset.UTC).minusDays(1));
    }

    public ImportJobDto importPeriod(LocalDate start, LocalDate end) {
        ImportJob job = jobRepository.save(new ImportJob(null, SOURCE, Instant.now(), null, ImportStatus.RUNNING,
                0, 0, 0, 0, new ArrayList<>(), null));
        boolean fatal = false;
        try {
            if (start == null || end == null || end.isBefore(start)) {
                throw new IllegalArgumentException("La période d'import NASA POWER est invalide.");
            }
            List<Location> locations = parseLocations();
            if (locations.isEmpty()) throw new IllegalStateException("Aucun emplacement météo configuré.");
            for (Location location : locations) {
                try {
                    JsonNode response = request(location, start, end);
                    JsonNode parameters = response.path("properties").path("parameter");
                    if (parameters.isMissingNode() || !parameters.isObject()) {
                        throw new IllegalStateException("Réponse NASA POWER sans propriétés météo.");
                    }
                    JsonNode dates = parameters.path("T2M");
                    if (!dates.isObject() || dates.isEmpty()) {
                        throw new IllegalStateException("NASA POWER n'a renvoyé aucune observation.");
                    }
                    for (var dateField : dates.properties()) {
                        job.setReadCount(job.getReadCount() + 1);
                        try {
                            LocalDate date = LocalDate.parse(dateField.getKey(), NASA_DATE);
                            WeatherObservation observation = new WeatherObservation(null, location.id,
                                    date.atStartOfDay().toInstant(ZoneOffset.UTC), SOURCE,
                                    value(parameters, "T2M", dateField.getKey()),
                                    value(parameters, "T2M_MAX", dateField.getKey()),
                                    value(parameters, "T2M_MIN", dateField.getKey()),
                                    value(parameters, "PRECTOTCORR", dateField.getKey()),
                                    value(parameters, "RH2M", dateField.getKey()),
                                    value(parameters, "WS2M", dateField.getKey()),
                                    location.latitude, location.longitude, Instant.now(), DataOrigin.NASA_POWER);
                            var existing = weatherRepository.findByLocationIdAndDateAndSource(
                                    location.id, observation.getDate(), SOURCE);
                            if (existing.isPresent()) {
                                observation.setId(existing.get().getId());
                                job.setUpdatedCount(job.getUpdatedCount() + 1);
                            } else job.setInsertedCount(job.getInsertedCount() + 1);
                            weatherRepository.save(observation);
                        } catch (RuntimeException ex) {
                            reject(job, location.id + " " + dateField.getKey() + " : " + safeMessage(ex));
                        }
                    }
                } catch (RuntimeException ex) {
                    reject(job, location.id + " : " + safeMessage(ex));
                }
                jobRepository.save(job);
            }
        } catch (RuntimeException ex) {
            reject(job, safeMessage(ex));
            fatal = true;
        }
        job.setFinishedAt(Instant.now());
        if (fatal || (job.getReadCount() == 0 && job.getRejectedCount() > 0)) job.setStatus(ImportStatus.FAILED);
        else if (job.getRejectedCount() > 0) job.setStatus(ImportStatus.PARTIAL);
        else job.setStatus(ImportStatus.SUCCESS);
        return toDto(jobRepository.save(job));
    }

    private JsonNode request(Location location, LocalDate start, LocalDate end) {
        String body = restClient.get().uri(uri -> uri
                        .scheme("https").host("power.larc.nasa.gov").path("/api/temporal/daily/point")
                        .queryParam("parameters", PARAMETERS).queryParam("community", "AG")
                        .queryParam("longitude", location.longitude).queryParam("latitude", location.latitude)
                        .queryParam("start", NASA_DATE.format(start)).queryParam("end", NASA_DATE.format(end))
                        .queryParam("format", "JSON").build())
                .retrieve().body(String.class);
        try {
            if (body == null || body.isBlank()) throw new IllegalStateException("Réponse NASA POWER vide.");
            return objectMapper.readTree(body);
        } catch (RuntimeException ex) {
            throw new IllegalStateException("Réponse NASA POWER illisible.", ex);
        }
    }

    private List<Location> parseLocations() {
        List<Location> locations = new ArrayList<>();
        if (configuredLocations == null || configuredLocations.isBlank()) return locations;
        for (String entry : configuredLocations.split(";")) {
            String[] parts = entry.trim().split(":");
            if (parts.length != 3 || parts[0].isBlank()) {
                throw new IllegalArgumentException("Format d'emplacement attendu : ID:latitude:longitude");
            }
            try {
                double latitude = Double.parseDouble(parts[1]);
                double longitude = Double.parseDouble(parts[2]);
                if (!Double.isFinite(latitude) || latitude < -90 || latitude > 90
                        || !Double.isFinite(longitude) || longitude < -180 || longitude > 180) {
                    throw new IllegalArgumentException("coordonnées hors limites");
                }
                locations.add(new Location(parts[0].trim(), latitude, longitude));
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException("Coordonnées invalides pour " + parts[0]);
            }
        }
        return locations;
    }

    private Double value(JsonNode parameters, String name, String date) {
        JsonNode node = parameters.path(name).path(date);
        if (!node.isNumber()) return null;
        double number = node.asDouble();
        // POWER marque les valeurs manquantes par -999; elles sont nulles dans notre modèle.
        return !Double.isFinite(number) || number <= -999 ? null : number;
    }

    private void reject(ImportJob job, String message) {
        job.setRejectedCount(job.getRejectedCount() + 1);
        if (job.getErrors().size() < 50) job.getErrors().add(message);
    }

    private String safeMessage(RuntimeException ex) {
        return ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
    }

    private ImportJobDto toDto(ImportJob job) {
        return new ImportJobDto(job.getId(), job.getSource(), job.getStartedAt(), job.getFinishedAt(),
                job.getStatus(), job.getReadCount(), job.getInsertedCount(), job.getUpdatedCount(),
                job.getRejectedCount(), job.getErrors(), job.getTriggeredBy());
    }

    private record Location(String id, double latitude, double longitude) {}
}
