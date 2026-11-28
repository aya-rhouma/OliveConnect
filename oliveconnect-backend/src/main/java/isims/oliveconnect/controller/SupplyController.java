package isims.oliveconnect.controller;

import isims.oliveconnect.dto.SupplyCreateDto;
import isims.oliveconnect.dto.SupplyDto;
import isims.oliveconnect.dto.SupplyMovementDto;
import isims.oliveconnect.dto.SupplyUpdateDto;
import isims.oliveconnect.security.CurrentUserService;
import isims.oliveconnect.service.SupplyService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;

/**
 * Approvisionnements (T31) : stocks de filets et de vibreurs, écran « Ressources et approvisionnements ».
 * Les erreurs sont gérées par Lot2ExceptionHandler.
 */
@RestController
@RequestMapping("/api/supplies")
public class SupplyController {

    private final SupplyService service;
    private final CurrentUserService currentUser;

    public SupplyController(SupplyService service, CurrentUserService currentUser) {
        this.service = service;
        this.currentUser = currentUser;
    }

    @GetMapping
    public List<SupplyDto> list() {
        return service.list(currentUser.requireUser());
    }

    /** Stocks sous leur seuil minimal (encart d'alerte de l'écran). */
    @GetMapping("/low-stock")
    public List<SupplyDto> lowStock() {
        return service.belowMinimum(currentUser.requireUser());
    }

    @GetMapping("/{code}")
    public SupplyDto get(@PathVariable String code) {
        return service.get(code, currentUser.requireUser());
    }

    @PostMapping
    public ResponseEntity<SupplyDto> create(@Valid @RequestBody SupplyCreateDto dto) {
        SupplyDto created = service.create(dto, currentUser.requireUser());
        return ResponseEntity.created(URI.create("/api/supplies/" + created.code())).body(created);
    }

    @PutMapping("/{code}")
    public SupplyDto update(@PathVariable String code, @Valid @RequestBody SupplyUpdateDto dto) {
        return service.update(code, dto, currentUser.requireUser());
    }

    /** Approvisionnement (IN) ou sortie pour une tournée (OUT) ; renvoie le stock à jour. */
    @PostMapping("/{code}/movements")
    public SupplyDto addMovement(@PathVariable String code, @Valid @RequestBody SupplyMovementDto dto) {
        return service.addMovement(code, dto, currentUser.requireUser());
    }
}
