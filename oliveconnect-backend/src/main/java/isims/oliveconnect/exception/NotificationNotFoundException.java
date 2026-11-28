package isims.oliveconnect.exception;

/** Notification absente ou appartenant à un autre utilisateur (même réponse 404 dans les deux cas). */
public class NotificationNotFoundException extends RuntimeException {
    public NotificationNotFoundException(String id) {
        super("Notification introuvable : " + id);
    }
}
