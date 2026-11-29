package isims.oliveconnect.exception;

public class ResourceNotFoundException extends NotFoundException {
    public ResourceNotFoundException(String code) {
        super("Ressource introuvable : " + code);
    }
}
