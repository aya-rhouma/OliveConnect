package isims.oliveconnect.controller;

import isims.oliveconnect.dto.PressCapacityUpdateDto;
import isims.oliveconnect.dto.PressCreateDto;
import isims.oliveconnect.dto.PressDto;
import isims.oliveconnect.dto.PressUpdateDto;
import isims.oliveconnect.entity.enums.PressStatus;
import isims.oliveconnect.exception.BusinessRuleException;
import isims.oliveconnect.exception.PressNotFoundException;
import isims.oliveconnect.service.PressService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;

/** CRUD des pressoirs et gestion de leur capacité disponible (T26). */
@RestController
@RequestMapping("/api/presses")
@PreAuthorize("hasAnyRole('ADMIN', 'PRESS_MANAGER')")
public class PressController {
    private final PressService service;

    public PressController(PressService service) {
        this.service = service;
    }

    @GetMapping
    public List<PressDto> list(@RequestParam(required = false) PressStatus status) {
        return service.list(status);
    }

    @GetMapping("/{code}")
    public PressDto get(@PathVariable String code) {
        return service.get(code);
    }

    @PostMapping
    public ResponseEntity<PressDto> create(@Valid @RequestBody PressCreateDto dto) {
        PressDto created = service.create(dto);
        return ResponseEntity.created(URI.create("/api/presses/" + created.code())).body(created);
    }

    @PutMapping("/{code}")
    public PressDto update(@PathVariable String code, @Valid @RequestBody PressUpdateDto dto) {
        return service.update(code, dto);
    }

    @PatchMapping("/{code}/available-capacity")
    public PressDto updateAvailableCapacity(@PathVariable String code,
                                            @Valid @RequestBody PressCapacityUpdateDto dto) {
        return service.updateAvailableCapacity(code, dto);
    }

    @DeleteMapping("/{code}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String code) {
        service.delete(code);
    }

    @ExceptionHandler(PressNotFoundException.class)
    public ProblemDetail notFound(PressNotFoundException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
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
