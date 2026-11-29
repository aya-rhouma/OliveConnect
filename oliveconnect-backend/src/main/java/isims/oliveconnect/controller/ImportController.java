package isims.oliveconnect.controller;

import isims.oliveconnect.dto.ImportJobDto;
import isims.oliveconnect.dto.OpenDataImportMappingDto;
import isims.oliveconnect.service.AgricultureStatisticImportService;
import isims.oliveconnect.service.DailyOperationalImportService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/imports")
public class ImportController {
    private final AgricultureStatisticImportService importService;
    private final DailyOperationalImportService operationalImportService;

    public ImportController(AgricultureStatisticImportService importService, DailyOperationalImportService operationalImportService) {
        this.importService = importService;
        this.operationalImportService = operationalImportService;
    }

    @PostMapping(value = "/agriculture-statistics", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ImportJobDto> importAgricultureStatistics(@RequestParam("file") MultipartFile file,
                                                                    @RequestParam(required = false) String triggeredBy) {
        return ResponseEntity.status(HttpStatus.CREATED).body(importService.importCsv(file, triggeredBy));
    }

    @PostMapping(value = "/orchard-maturity", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ImportJobDto> importOrchardMaturity(@RequestParam("file") MultipartFile file) {
        return ResponseEntity.status(HttpStatus.CREATED).body(operationalImportService.importMaturity(file));
    }

    @PostMapping(value = "/press-capacity", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ImportJobDto> importPressCapacity(@RequestParam("file") MultipartFile file) {
        return ResponseEntity.status(HttpStatus.CREATED).body(operationalImportService.importPressCapacity(file));
    }

    @PostMapping(value = "/agriculture-statistics/open-data", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ImportJobDto> importOpenDataStatistics(@RequestPart("file") MultipartFile file,
                                                                  @RequestPart("mapping") OpenDataImportMappingDto mapping,
                                                                  @RequestParam(required = false) String triggeredBy) {
        return ResponseEntity.status(HttpStatus.CREATED).body(importService.importOpenDataCsv(
                file, mapping.dataset(), mapping.columns(), mapping.unit(), triggeredBy));
    }

    @GetMapping("/{id}")
    public ImportJobDto getJob(@PathVariable String id) { return importService.getJob(id); }

    @GetMapping
    public List<ImportJobDto> getJobs(@RequestParam(required = false) String source) {
        return importService.getJobs(source);
    }

    @ExceptionHandler(AgricultureStatisticImportService.ImportJobNotFoundException.class)
    public ResponseEntity<Void> jobNotFound() { return ResponseEntity.notFound().build(); }
}
