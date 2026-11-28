package isims.oliveconnect.controller;

import isims.oliveconnect.controller.NotificationController.PageResponse;
import isims.oliveconnect.dto.HarvestRequestCreateDto;
import isims.oliveconnect.dto.HarvestRequestDto;
import isims.oliveconnect.dto.StatusChangeRequestDto;
import isims.oliveconnect.entity.enums.HarvestRequestStatus;
import isims.oliveconnect.exception.BusinessRuleException;
import isims.oliveconnect.exception.HarvestRequestNotFoundException;
import isims.oliveconnect.security.CurrentUserService;
import isims.oliveconnect.service.HarvestRequestService;
import jakarta.validation.Valid;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;

/**
 * Demandes de récolte (T28) : déclaration par l'agriculteur, file et validation par le
 * responsable de collecte, annulation. Les droits sont vérifiés dans HarvestRequestService.
 */
@RestController
@RequestMapping("/api/harvest-requests")
public class HarvestRequestController {

    private final HarvestRequestService service;
    private final CurrentUserService currentUser;

    public HarvestRequestController(HarvestRequestService service, CurrentUserService currentUser) {
        this.service = service;
        this.currentUser = currentUser;
    }

    /** Déclaration de récolte (écran agriculteur, T44). */
    @PostMapping
    public ResponseEntity<HarvestRequestDto> declare(@Valid @RequestBody HarvestRequestCreateDto dto) {
        HarvestRequestDto created = service.declare(dto, currentUser.requireUser());
        return ResponseEntity.created(URI.create("/api/harvest-requests/" + created.code())).body(created);
    }

    /** Demandes de l'agriculteur connecté. */
    @GetMapping("/mine")
    public PageResponse<HarvestRequestDto> mine(@RequestParam(defaultValue = "0") int page,
                                                @RequestParam(defaultValue = "20") int size) {
        return PageResponse.of(service.listMine(currentUser.requireUser(), page, size));
    }

    /** File du responsable de collecte (écran T48) ; par défaut DECLARED et VALIDATED. */
    @GetMapping("/queue")
    public List<HarvestRequestDto> queue(@RequestParam(required = false) List<HarvestRequestStatus> status) {
        return service.queue(status, currentUser.requireUser());
    }

    @GetMapping("/{code}")
    public HarvestRequestDto get(@PathVariable String code) {
        return service.get(code, currentUser.requireUser());
    }

    /** Validation ou annulation ; le corps contient la version lue par l'écran. */
    @PatchMapping("/{code}/status")
    public HarvestRequestDto changeStatus(@PathVariable String code, @Valid @RequestBody StatusChangeRequestDto dto) {
        return service.changeStatus(code, dto, currentUser.requireUser());
    }

    // ------------------------------------------------------------- erreurs

    @ExceptionHandler(HarvestRequestNotFoundException.class)
    public ProblemDetail notFound(HarvestRequestNotFoundException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ProblemDetail staleVersion() {
        var problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "La demande a été modifiée par quelqu'un d'autre : rechargez-la puis recommencez.");
        problem.setTitle("Conflit de version");
        return problem;
    }

    @ExceptionHandler(BusinessRuleException.class)
    public ProblemDetail businessRule(BusinessRuleException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail forbidden(AccessDeniedException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, e.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail badRequest(IllegalArgumentException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
    }
}
