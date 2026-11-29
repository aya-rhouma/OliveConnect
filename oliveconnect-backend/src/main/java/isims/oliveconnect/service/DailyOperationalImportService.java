package isims.oliveconnect.service;

import isims.oliveconnect.dto.ImportJobDto;
import isims.oliveconnect.entity.ImportJob;
import isims.oliveconnect.entity.enums.ImportStatus;
import isims.oliveconnect.repository.ImportJobRepository;
import isims.oliveconnect.repository.OrchardRepository;
import isims.oliveconnect.repository.PressRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Imports journaliers des niveaux de maturité et de capacité des pressoirs. */
@Service
public class DailyOperationalImportService {
    private static final int MAX_ERRORS = 50;
    private final ImportJobRepository jobs;
    private final OrchardRepository orchards;
    private final PressRepository presses;
    private final String maturityFile;
    private final String pressCapacityFile;

    public DailyOperationalImportService(ImportJobRepository jobs, OrchardRepository orchards,
                                         PressRepository presses,
                                         @Value("${oliveconnect.imports.maturity-file:}") String maturityFile,
                                         @Value("${oliveconnect.imports.press-capacity-file:}") String pressCapacityFile) {
        this.jobs = jobs;
        this.orchards = orchards;
        this.presses = presses;
        this.maturityFile = maturityFile;
        this.pressCapacityFile = pressCapacityFile;
    }

    @Scheduled(cron = "${oliveconnect.imports.daily-cron:0 30 6 * * *}", zone = "Africa/Tunis")
    public void importDaily() {
        if (maturityFile != null && !maturityFile.isBlank()) importMaturity(Path.of(maturityFile));
        if (pressCapacityFile != null && !pressCapacityFile.isBlank()) importPressCapacity(Path.of(pressCapacityFile));
    }

    public ImportJobDto importMaturity(Path file) { return importFile(file, "ORCHARD_MATURITY", true); }
    public ImportJobDto importPressCapacity(Path file) { return importFile(file, "PRESS_CAPACITY", false); }

    public ImportJobDto importMaturity(MultipartFile file) { return importUpload(file, "ORCHARD_MATURITY", true); }
    public ImportJobDto importPressCapacity(MultipartFile file) { return importUpload(file, "PRESS_CAPACITY", false); }

    private ImportJobDto importUpload(MultipartFile upload, String source, boolean maturity) {
        try {
            if (upload == null || upload.isEmpty()) return importLines(List.of(), source, maturity);
            return importLines(List.of(new String(upload.getBytes(), StandardCharsets.UTF_8).split("\\R", -1)), source, maturity);
        } catch (IOException ex) {
            return failedUpload(source, ex);
        }
    }

    private ImportJobDto failedUpload(String source, IOException ex) {
        ImportJob job = jobs.save(new ImportJob(null, source, Instant.now(), null, ImportStatus.RUNNING,
                0, 0, 0, 0, new ArrayList<>(), null));
        reject(job, "Lecture du fichier impossible : " + message(ex));
        job.setFinishedAt(Instant.now());
        job.setStatus(ImportStatus.FAILED);
        job = jobs.save(job);
        return toDto(job);
    }

    private ImportJobDto importFile(Path file, String source, boolean maturity) {
        try {
            if (file == null || !Files.isRegularFile(file)) throw new IllegalArgumentException("Fichier d'import introuvable : " + file);
            List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
            return importLines(lines, source, maturity);
        } catch (IOException | RuntimeException ex) {
            return importLines(null, source, maturity, ex);
        }
    }

    private ImportJobDto importLines(List<String> lines, String source, boolean maturity) {
        return importLines(lines, source, maturity, null);
    }

    private ImportJobDto importLines(List<String> lines, String source, boolean maturity, Exception initialError) {
        ImportJob job = jobs.save(new ImportJob(null, source, Instant.now(), null, ImportStatus.RUNNING,
                0, 0, 0, 0, new ArrayList<>(), null));
        boolean fatal = false;
        try {
            if (initialError != null) throw new IllegalArgumentException(message(initialError));
            if (lines == null || lines.isEmpty()) throw new IllegalArgumentException("Le fichier CSV est vide.");
            List<String> headers = parse(lines.getFirst());
            Map<String, Integer> columns = new HashMap<>();
            for (int i = 0; i < headers.size(); i++) columns.put(headers.get(i).trim().replace("\uFEFF", ""), i);
            String key = maturity ? "orchardCode" : "pressCode";
            String value = maturity ? "maturityLevel" : "availableCapacityKg";
            if (!columns.containsKey(key) || !columns.containsKey(value))
                throw new IllegalArgumentException("Colonnes obligatoires : " + key + "," + value);
            for (int i = 1; i < lines.size(); i++) {
                if (lines.get(i).isBlank()) continue;
                job.setReadCount(job.getReadCount() + 1);
                try {
                    List<String> fields = parse(lines.get(i));
                    String code = field(fields, columns, key).trim();
                    String rawValue = field(fields, columns, value).trim();
                    if (code.isBlank()) throw new IllegalArgumentException("code obligatoire");
                    if (maturity) {
                        int level = Integer.parseInt(rawValue);
                        if (level < 0 || level > 7) throw new IllegalArgumentException("maturityLevel doit être compris entre 0 et 7");
                        var orchard = orchards.findByCode(code).orElseThrow(() -> new IllegalArgumentException("verger inconnu : " + code));
                        orchard.setMaturityLevel(level);
                        orchard.setUpdatedAt(Instant.now());
                        orchards.save(orchard);
                    } else {
                        double capacity = Double.parseDouble(rawValue);
                        if (!Double.isFinite(capacity) || capacity < 0) throw new IllegalArgumentException("availableCapacityKg doit être positif ou nul");
                        var press = presses.findByCode(code).orElseThrow(() -> new IllegalArgumentException("pressoir inconnu : " + code));
                        if (capacity > press.getCapacityKg()) throw new IllegalArgumentException("availableCapacityKg dépasse capacityKg (" + press.getCapacityKg() + ")");
                        press.setAvailableCapacityKg(capacity);
                        press.setUpdatedAt(Instant.now());
                        presses.save(press);
                    }
                    job.setUpdatedCount(job.getUpdatedCount() + 1);
                } catch (RuntimeException ex) {
                    reject(job, "Ligne " + (i + 1) + " : " + message(ex));
                }
                jobs.save(job);
            }
        } catch (RuntimeException ex) {
            reject(job, message(ex));
            fatal = true;
        }
        job.setFinishedAt(Instant.now());
        job.setStatus(fatal || (job.getReadCount() == 0 && job.getRejectedCount() > 0) ? ImportStatus.FAILED
                : job.getRejectedCount() > 0 ? ImportStatus.PARTIAL : ImportStatus.SUCCESS);
        job = jobs.save(job);
        return toDto(job);
    }

    private static ImportJobDto toDto(ImportJob job) {
        return new ImportJobDto(job.getId(), job.getSource(), job.getStartedAt(), job.getFinishedAt(), job.getStatus(),
                job.getReadCount(), job.getInsertedCount(), job.getUpdatedCount(), job.getRejectedCount(), job.getErrors(), job.getTriggeredBy());
    }

    private static String field(List<String> fields, Map<String, Integer> columns, String name) {
        int index = columns.get(name);
        if (index >= fields.size()) throw new IllegalArgumentException("valeur manquante : " + name);
        return fields.get(index);
    }

    private static List<String> parse(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder value = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                if (quoted && i + 1 < line.length() && line.charAt(i + 1) == '"') { value.append('"'); i++; }
                else quoted = !quoted;
            } else if (c == ',' && !quoted) { fields.add(value.toString()); value.setLength(0); }
            else value.append(c);
        }
        if (quoted) throw new IllegalArgumentException("guillemet CSV non fermé");
        fields.add(value.toString());
        return fields;
    }

    private static void reject(ImportJob job, String message) {
        job.setRejectedCount(job.getRejectedCount() + 1);
        if (job.getErrors().size() < MAX_ERRORS) job.getErrors().add(message);
    }
    private static String message(Exception ex) { return ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage(); }
}
