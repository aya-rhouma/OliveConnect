package isims.oliveconnect.exception;

/** Objet métier introuvable (ou invisible pour l'utilisateur connecté) : réponse 404. */
public abstract class NotFoundException extends RuntimeException {
    protected NotFoundException(String message) {
        super(message);
    }
}
