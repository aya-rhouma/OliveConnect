package isims.oliveconnect.exception;

public class TourNotFoundException extends NotFoundException {
    public TourNotFoundException(String code) {
        super("Tournée introuvable : " + code);
    }
}
