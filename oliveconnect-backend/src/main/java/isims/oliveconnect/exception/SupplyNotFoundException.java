package isims.oliveconnect.exception;

public class SupplyNotFoundException extends NotFoundException {
    public SupplyNotFoundException(String code) {
        super("Fourniture introuvable : " + code);
    }
}
