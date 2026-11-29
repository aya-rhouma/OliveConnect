package isims.oliveconnect.exception;

/** Demande absente, ou demande d'un autre agriculteur (même réponse 404 dans les deux cas). */
public class HarvestRequestNotFoundException extends NotFoundException {
    public HarvestRequestNotFoundException(String code) {
        super("Demande de récolte introuvable : " + code);
    }
}
