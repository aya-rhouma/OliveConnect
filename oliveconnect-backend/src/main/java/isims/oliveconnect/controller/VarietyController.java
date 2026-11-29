package isims.oliveconnect.controller;

import isims.oliveconnect.dto.VarietyDto;
import isims.oliveconnect.dto.VarietyRequestDto;
import isims.oliveconnect.service.VarietyService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** {ref} = code métier (VAR-123456) ou _id hexadécimal. */
@RestController
@RequestMapping("/api/varieties")
public class VarietyController {

    private final VarietyService service;

    public VarietyController(VarietyService service) {
        this.service = service;
    }

    @GetMapping
    public List<VarietyDto> list() {
        return service.list();
    }

    @GetMapping("/{ref}")
    public VarietyDto get(@PathVariable String ref) {
        return service.get(ref);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    public VarietyDto create(@Valid @RequestBody VarietyRequestDto request) {
        return service.create(request);
    }

    @PutMapping("/{ref}")
    @PreAuthorize("hasRole('ADMIN')")
    public VarietyDto update(@PathVariable String ref, @Valid @RequestBody VarietyRequestDto request) {
        return service.update(ref, request);
    }

    @DeleteMapping("/{ref}")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String ref) {
        service.delete(ref);
    }
}
