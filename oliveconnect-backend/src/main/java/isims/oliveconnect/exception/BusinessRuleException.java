package isims.oliveconnect.exception;

/**
 * Opération valide en forme mais refusée par une règle métier (ex. supprimer une ressource
 * déjà utilisée dans une tournée). Renvoyée en 409 Conflict par les contrôleurs.
 */
public class BusinessRuleException extends RuntimeException {
    public BusinessRuleException(String message) {
        super(message);
    }
}
