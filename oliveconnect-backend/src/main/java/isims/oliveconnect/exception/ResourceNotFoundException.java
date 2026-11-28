package isims.oliveconnect.exception;

public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String code) {
        super("Ressource introuvable : " + code);
    }
}
