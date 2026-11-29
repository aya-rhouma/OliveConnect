package isims.oliveconnect.controller;

import isims.oliveconnect.exception.BusinessRuleException;
import isims.oliveconnect.exception.NotFoundException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Erreurs des API du lot 2, au format ProblemDetail ({@code detail} est affichable tel quel).
 * Limité aux contrôleurs du lot 2 pour ne pas changer le comportement des autres lots.
 * Priorité maximale : sans elle, le GlobalExceptionHandler du lot 1 (qui vise tous les contrôleurs)
 * pourrait répondre à sa place, et le frontend ne reconnaîtrait plus « Conflit de version ».
 */
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(assignableTypes = {
        ResourceController.class, HarvestRequestController.class, SupplyController.class, TourController.class})
public class Lot2ExceptionHandler {

    @ExceptionHandler(NotFoundException.class)
    public ProblemDetail notFound(NotFoundException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
    }

    /** Version périmée : l'écran doit recharger l'objet avant de réessayer. */
    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ProblemDetail staleVersion() {
        var problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "L'élément a été modifié par quelqu'un d'autre : rechargez-le puis recommencez.");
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
