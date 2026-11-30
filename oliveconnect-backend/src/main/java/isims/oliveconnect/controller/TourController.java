package isims.oliveconnect.controller;

import isims.oliveconnect.dto.StopUpdateDto;
import isims.oliveconnect.dto.TourCreateDto;
import isims.oliveconnect.dto.TourDto;
import isims.oliveconnect.security.CurrentUserService;
import isims.oliveconnect.service.TourService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;

/**
 * Tournées de collecte (T34) : planification par le responsable (écran T53), suivi par le
 * chef d'équipe (vue T57). Les erreurs sont gérées par Lot2ExceptionHandler.
 */
@RestController
@RequestMapping("/api/tours")
public class TourController {

    private final TourService service;
    private final CurrentUserService currentUser;

    public TourController(TourService service, CurrentUserService currentUser) {
        this.service = service;
        this.currentUser = currentUser;
    }

    /** Planifie une tournée : demandes VALIDATED dans l'ordre de passage, ressources libres ce jour-là. */
    @PostMapping
    public ResponseEntity<TourDto> create(@Valid @RequestBody TourCreateDto dto) {
        TourDto created = service.create(dto, currentUser.requireUser());
        return ResponseEntity.created(URI.create("/api/tours/" + created.code())).body(created);
    }

    /** Tournées d'une période (3 mois au plus), par date. */
    @GetMapping
    public List<TourDto> list(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                              @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.list(from, to, currentUser.requireUser());
    }

    /** Chefs d'équipe actifs, pour la liste de choix de la planification (écran T53). */
    @GetMapping("/team-leaders")
    public List<TourService.TeamLeader> teamLeaders() {
        return service.teamLeaders(currentUser.requireUser());
    }

    /** Pressoirs actifs et leur capacité disponible, pour choisir la destination (écran T53). */
    @GetMapping("/presses")
    public List<TourService.PressOption> presses() {
        return service.activePresses(currentUser.requireUser());
    }

    @GetMapping("/{code}")
    public TourDto get(@PathVariable String code) {
        return service.get(code, currentUser.requireUser());
    }

    @PostMapping("/{code}/start")
    public TourDto start(@PathVariable String code) {
        return service.start(code, currentUser.requireUser());
    }

    /** Compte rendu d'un arrêt (DONE avec la quantité, ou SKIPPED). */
    @PatchMapping("/{code}/stops/{order}")
    public TourDto recordStop(@PathVariable String code, @PathVariable int order, @Valid @RequestBody StopUpdateDto dto) {
        return service.recordStop(code, order, dto, currentUser.requireUser());
    }

    @PostMapping("/{code}/complete")
    public TourDto complete(@PathVariable String code) {
        return service.complete(code, currentUser.requireUser());
    }

    @PostMapping("/{code}/cancel")
    public TourDto cancel(@PathVariable String code) {
        return service.cancel(code, currentUser.requireUser());
    }
}
