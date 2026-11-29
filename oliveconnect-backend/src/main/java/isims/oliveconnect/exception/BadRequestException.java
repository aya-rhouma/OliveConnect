package isims.oliveconnect.exception;

/** Donnée de requête invalide : identifiant mal formé, référence inconnue... (HTTP 400). */
public class BadRequestException extends RuntimeException {
    public BadRequestException(String message) {
        super(message);
    }
}
