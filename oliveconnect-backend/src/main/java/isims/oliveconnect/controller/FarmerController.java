package isims.oliveconnect.controller;

import isims.oliveconnect.dto.FarmerDto;
import isims.oliveconnect.dto.FarmerRequestDto;
import isims.oliveconnect.service.FarmerService;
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

/** {ref} = code métier (FARM-123456) ou _id hexadécimal. */
@RestController
@RequestMapping("/api/farmers")
public class FarmerController {

    private final FarmerService service;

    public FarmerController(FarmerService service) {
        this.service = service;
    }

    /** Personnel : tous les agriculteurs. Agriculteur : sa propre fiche uniquement. */
    @GetMapping
    public List<FarmerDto> list() {
        return service.list();
    }

    @GetMapping("/{ref}")
    public FarmerDto get(@PathVariable String ref) {
        return service.get(ref);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','COLLECTION_MANAGER')")
    @ResponseStatus(HttpStatus.CREATED)
    public FarmerDto create(@Valid @RequestBody FarmerRequestDto request) {
        return service.create(request);
    }

    @PutMapping("/{ref}")
    @PreAuthorize("hasAnyRole('ADMIN','COLLECTION_MANAGER')")
    public FarmerDto update(@PathVariable String ref, @Valid @RequestBody FarmerRequestDto request) {
        return service.update(ref, request);
    }

    @DeleteMapping("/{ref}")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String ref) {
        service.delete(ref);
    }
}
