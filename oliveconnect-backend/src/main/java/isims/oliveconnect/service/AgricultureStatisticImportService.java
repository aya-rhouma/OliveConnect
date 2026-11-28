package isims.oliveconnect.service;

import isims.oliveconnect.dto.ImportJobDto;
import isims.oliveconnect.dto.AgricultureStatisticDto;
import isims.oliveconnect.entity.AgricultureStatistic;
import isims.oliveconnect.entity.ImportJob;
import isims.oliveconnect.entity.enums.DataOrigin;
import isims.oliveconnect.entity.enums.ImportStatus;
import isims.oliveconnect.repository.AgricultureStatisticRepository;
import isims.oliveconnect.repository.ImportJobRepository;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class AgricultureStatisticImportService {
    private static final String SOURCE = "agriculture-statistics-csv";
    private static final List<String> REQUIRED_COLUMNS = List.of(
            "territory", "territoryLevel", "indicator", "year", "value", "unit",
            "source", "sourceDataset", "dataOrigin");
    private static final String OPEN_DATA_SOURCE = "OPEN_DATA_TN";
    private static final int MAX_ERRORS = 50;

    private final ImportJobRepository jobRepository;
    private final AgricultureStatisticRepository statisticRepository;
    private final Validator validator;

    public AgricultureStatisticImportService(ImportJobRepository jobRepository,
                                             AgricultureStatisticRepository statisticRepository,
                                             Validator validator) {
        this.jobRepository = jobRepository;
        this.statisticRepository = statisticRepository;
        this.validator = validator;
    }

    public ImportJobDto importCsv(MultipartFile file, String triggeredBy) {
        return importCsv(file, triggeredBy, null, null, null);
    }

    /** Imports a portal CSV after translating its source column names to the common model. */
    public ImportJobDto importOpenDataCsv(MultipartFile file, String dataset, Map<String, String> columnMapping,
                                          String unit, String triggeredBy) {
        if (dataset == null || dataset.isBlank()) throw new IllegalArgumentException("Le nom du jeu de données est obligatoire.");
        if (columnMapping == null || columnMapping.isEmpty()) throw new IllegalArgumentException("Le mapping des colonnes est obligatoire.");
        Map<String, String> mapping = new HashMap<>(columnMapping);
        mapping.put("source", "__source");
        mapping.put("sourceDataset", "__dataset");
        mapping.put("dataOrigin", "__origin");
        if (unit != null && !unit.isBlank()) mapping.put("unit", "__unit");
        return importCsv(file, triggeredBy, mapping, dataset, unit);
    }

    private ImportJobDto importCsv(MultipartFile file, String triggeredBy, Map<String, String> mapping,
                                   String dataset, String unit) {
        ImportJob job = new ImportJob(null, mapping == null ? SOURCE : OPEN_DATA_SOURCE, Instant.now(), null, ImportStatus.RUNNING,
                0, 0, 0, 0, new ArrayList<>(), triggeredBy);
        job = jobRepository.save(job);
        try {
            if (file == null || file.isEmpty()) {
                reject(job, "Le fichier CSV est vide.");
                return finish(job, true);
            }
            try (var reader = new BufferedReader(new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
                String headerLine = reader.readLine();
                if (headerLine == null) {
                    reject(job, "Le fichier CSV ne contient pas d'en-tête.");
                    return finish(job, true);
                }
                List<String> headers = parseCsvLine(headerLine);
                if (!headers.isEmpty()) headers.set(0, headers.get(0).replace("\uFEFF", ""));
                Map<String, Integer> columns = new HashMap<>();
                for (int i = 0; i < headers.size(); i++) columns.put(headers.get(i).trim(), i);
                if (mapping != null) {
                    Map<String, Integer> sourceColumns = new HashMap<>(columns);
                    columns.clear();
                    mapping.forEach((canonical, sourceHeader) -> {
                        if (sourceHeader.startsWith("__")) return;
                        Integer index = sourceColumns.get(sourceHeader);
                        if (index != null) columns.put(canonical, index);
                    });
                    columns.put("source", -1);
                    columns.put("sourceDataset", -2);
                    columns.put("dataOrigin", -3);
                    if (unit != null && !unit.isBlank()) columns.put("unit", -4);
                }
                List<String> missing = REQUIRED_COLUMNS.stream().filter(c -> !columns.containsKey(c)).toList();
                if (!missing.isEmpty()) {
                    reject(job, "Colonnes obligatoires absentes : " + String.join(", ", missing));
                    return finish(job, true);
                }

                String line;
                int lineNumber = 1;
                while ((line = reader.readLine()) != null) {
                    lineNumber++;
                    if (line.isBlank()) continue;
                    job.setReadCount(job.getReadCount() + 1);
                    try {
                        List<String> fields = parseCsvLine(line);
                        AgricultureStatisticDto dto = toDto(fields, columns, dataset, unit);
                        Set<ConstraintViolation<AgricultureStatisticDto>> violations = validator.validate(dto);
                        if (!violations.isEmpty()) {
                            reject(job, "Ligne " + lineNumber + " : " + violations.iterator().next().getMessage());
                            continue;
                        }
                        AgricultureStatistic candidate = toEntity(dto);
                        var existing = statisticRepository.findBySourceAndSourceDatasetAndTerritoryAndIndicatorAndYear(
                                candidate.getSource(), candidate.getSourceDataset(), candidate.getTerritory(),
                                candidate.getIndicator(), candidate.getYear());
                        boolean update = existing.isPresent();
                        if (update) {
                            candidate.setId(existing.get().getId());
                        }
                        candidate.setImportedAt(Instant.now());
                        statisticRepository.save(candidate);
                        if (update) job.setUpdatedCount(job.getUpdatedCount() + 1);
                        else job.setInsertedCount(job.getInsertedCount() + 1);
                    } catch (IllegalArgumentException ex) {
                        reject(job, "Ligne " + lineNumber + " : " + ex.getMessage());
                    }
                    jobRepository.save(job);
                }
            }
        } catch (IOException ex) {
            reject(job, "Lecture du fichier impossible : " + ex.getMessage());
            return finish(job, true);
        } catch (RuntimeException ex) {
            reject(job, "Import interrompu : " + ex.getMessage());
            return finish(job, true);
        }
        return finish(job, false);
    }

    public ImportJobDto getJob(String id) {
        return toDto(jobRepository.findById(id).orElseThrow(() -> new ImportJobNotFoundException(id)));
    }

    public List<ImportJobDto> getJobs(String source) {
        List<ImportJob> jobs = source == null || source.isBlank()
                ? jobRepository.findAll() : jobRepository.findBySourceOrderByStartedAtDesc(source);
        return jobs.stream().map(this::toDto).toList();
    }

    private AgricultureStatisticDto toDto(List<String> fields, Map<String, Integer> columns, String dataset, String unit) {
        if (columns.values().stream().anyMatch(i -> i >= fields.size())) throw new IllegalArgumentException("nombre de colonnes incorrect");
        String originText = dataset == null ? field(fields, columns, "dataOrigin") : "OPEN_DATA_TN";
        DataOrigin origin;
        try { origin = DataOrigin.valueOf(originText); }
        catch (IllegalArgumentException ex) { throw new IllegalArgumentException("dataOrigin inconnu : " + originText); }
        int year;
        double value;
        try {
            year = Integer.parseInt(field(fields, columns, "year"));
            value = Double.parseDouble(field(fields, columns, "value"));
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("year ou value n'est pas un nombre valide");
        }
        if (!Double.isFinite(value)) throw new IllegalArgumentException("value doit être un nombre fini");
        return new AgricultureStatisticDto(field(fields, columns, "territory"),
                field(fields, columns, "territoryLevel"), field(fields, columns, "indicator"), year,
                value, unit != null && !unit.isBlank() ? unit : field(fields, columns, "unit"),
                dataset == null ? field(fields, columns, "source") : OPEN_DATA_SOURCE,
                dataset == null ? field(fields, columns, "sourceDataset") : dataset, Instant.now(), origin);
    }

    private AgricultureStatistic toEntity(AgricultureStatisticDto dto) {
        return new AgricultureStatistic(null, dto.territory(), dto.territoryLevel(), dto.indicator(),
                dto.year(), dto.value(), dto.unit(), dto.source(), dto.sourceDataset(), dto.importedAt(), dto.dataOrigin());
    }

    private String field(List<String> fields, Map<String, Integer> columns, String name) {
        int index = columns.get(name);
        if (index < 0) throw new IllegalArgumentException("champ manquant : " + name);
        if (index >= fields.size()) throw new IllegalArgumentException("champ manquant : " + name);
        return fields.get(index).trim();
    }

    private List<String> parseCsvLine(String line) {
        List<String> values = new ArrayList<>();
        StringBuilder value = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                if (quoted && i + 1 < line.length() && line.charAt(i + 1) == '"') { value.append('"'); i++; }
                else quoted = !quoted;
            } else if (c == ',' && !quoted) { values.add(value.toString()); value.setLength(0); }
            else value.append(c);
        }
        if (quoted) throw new IllegalArgumentException("guillemet CSV non fermé");
        values.add(value.toString());
        return values;
    }

    private void reject(ImportJob job, String message) {
        job.setRejectedCount(job.getRejectedCount() + 1);
        if (job.getErrors().size() < MAX_ERRORS) job.getErrors().add(message);
    }

    private ImportJobDto finish(ImportJob job, boolean fatal) {
        job.setFinishedAt(Instant.now());
        if (fatal || (job.getReadCount() == 0 && job.getRejectedCount() > 0)) job.setStatus(ImportStatus.FAILED);
        else if (job.getRejectedCount() > 0) job.setStatus(ImportStatus.PARTIAL);
        else job.setStatus(ImportStatus.SUCCESS);
        return toDto(jobRepository.save(job));
    }

    private ImportJobDto toDto(ImportJob job) {
        return new ImportJobDto(job.getId(), job.getSource(), job.getStartedAt(), job.getFinishedAt(),
                job.getStatus(), job.getReadCount(), job.getInsertedCount(), job.getUpdatedCount(),
                job.getRejectedCount(), job.getErrors(), job.getTriggeredBy());
    }

    public static class ImportJobNotFoundException extends RuntimeException {
        public ImportJobNotFoundException(String id) { super("Import introuvable : " + id); }
    }
}
