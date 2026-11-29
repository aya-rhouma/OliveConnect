package isims.oliveconnect.exception;

public class PressNotFoundException extends RuntimeException {
    public PressNotFoundException(String code) {
        super("Pressoir introuvable : " + code);
    }
}
