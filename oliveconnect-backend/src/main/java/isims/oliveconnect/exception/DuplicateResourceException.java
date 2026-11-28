package isims.oliveconnect.exception;

/** Doublon sur une valeur unique (HTTP 409). */
public class DuplicateResourceException extends RuntimeException {
    public DuplicateResourceException(String message) {
        super(message);
    }
}
