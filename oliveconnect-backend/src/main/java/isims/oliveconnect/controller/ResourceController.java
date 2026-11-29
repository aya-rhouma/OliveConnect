package isims.oliveconnect.controller;

import isims.oliveconnect.dto.ResourceCalendarDto;
import isims.oliveconnect.dto.ResourceCreateDto;
import isims.oliveconnect.dto.ResourceDto;
import isims.oliveconnect.dto.ResourceUpdateDto;
import isims.oliveconnect.entity.enums.ResourceStatus;
import isims.oliveconnect.entity.enums.ResourceType;
import isims.oliveconnect.service.ResourceService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;

/**
 * Ressources humaines et matérielles (T25), écran « Ressources et approvisionnements ».
 * Les erreurs sont gérées par Lot2ExceptionHandler (format ProblemDetail).
 */
@RestController
@RequestMapping("/api/resources")
public class ResourceController {

    private final ResourceService service;

    public ResourceController(ResourceService service) {
        this.service = service;
    }

    @GetMapping
    public List<ResourceDto> list(@RequestParam(required = false) ResourceType type,
                                  @RequestParam(required = false) ResourceStatus status) {
        return service.list(type, status);
    }

    /** Ressources libres à une date (planification des tournées). */
    @GetMapping("/available")
    public List<ResourceDto> available(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                                       @RequestParam(required = false) ResourceType type) {
        return service.availableOn(date, type);
    }

    /** Calendrier des tournées de toutes les ressources (composant calendrier, T41). */
    @GetMapping("/calendar")
    public List<ResourceCalendarDto> calendar(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                              @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                              @RequestParam(required = false) ResourceType type) {
        return service.calendar(from, to, type);
    }

    @GetMapping("/{code}")
    public ResourceDto get(@PathVariable String code) {
        return service.get(code);
    }

    /** Calendrier d'une ressource. */
    @GetMapping("/{code}/calendar")
    public ResourceCalendarDto calendarOf(@PathVariable String code,
                                          @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                          @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.calendarOf(code, from, to);
    }

    @PostMapping
    public ResponseEntity<ResourceDto> create(@Valid @RequestBody ResourceCreateDto dto) {
        ResourceDto created = service.create(dto);
        return ResponseEntity.created(URI.create("/api/resources/" + created.code())).body(created);
    }

    @PutMapping("/{code}")
    public ResourceDto update(@PathVariable String code, @Valid @RequestBody ResourceUpdateDto dto) {
        return service.update(code, dto);
    }

    @DeleteMapping("/{code}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String code) {
        service.delete(code);
    }
}
