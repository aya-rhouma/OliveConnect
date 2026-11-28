package isims.oliveconnect.controller;

import isims.oliveconnect.dto.ResourceCreateDto;
import isims.oliveconnect.dto.ResourceDto;
import isims.oliveconnect.dto.ResourceUpdateDto;
import isims.oliveconnect.entity.enums.ResourceStatus;
import isims.oliveconnect.entity.enums.ResourceType;
import isims.oliveconnect.exception.BusinessRuleException;
import isims.oliveconnect.exception.ResourceNotFoundException;
import isims.oliveconnect.service.ResourceService;
import jakarta.validation.Valid;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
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
 * Les erreurs sont renvoyées au format ProblemDetail (champ {@code detail} lisible par l'écran).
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

    @GetMapping("/{code}")
    public ResourceDto get(@PathVariable String code) {
        return service.get(code);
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

    // ------------------------------------------------------------- erreurs

    @ExceptionHandler(ResourceNotFoundException.class)
    public ProblemDetail notFound(ResourceNotFoundException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
    }

    /** Version périmée : l'écran doit recharger la ressource avant de réessayer. */
    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ProblemDetail staleVersion(OptimisticLockingFailureException e) {
        var problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "La ressource a été modifiée par quelqu'un d'autre : rechargez-la puis recommencez.");
        problem.setTitle("Conflit de version");
        return problem;
    }

    @ExceptionHandler(BusinessRuleException.class)
    public ProblemDetail businessRule(BusinessRuleException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail badRequest(IllegalArgumentException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
    }
}
