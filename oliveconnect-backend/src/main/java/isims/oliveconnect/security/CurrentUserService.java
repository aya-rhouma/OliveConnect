package isims.oliveconnect.security;

import isims.oliveconnect.service.UserDirectory;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/**
 * Identifiant MongoDB de l'utilisateur connecté, retrouvé par son email (nom d'authentification).
 * Provisoire en attendant le JWT du lot 1 (T21) : il suffira alors de lire l'id dans le jeton ici.
 */
@Component
public class CurrentUserService {

    private final UserDirectory users;

    public CurrentUserService(UserDirectory users) {
        this.users = users;
    }

    /** @throws ResponseStatusException 401 si personne n'est connecté ou si le compte est inconnu/désactivé */
    public String requireUserId() {
        return requireUser().id();
    }

    /** Utilisateur connecté avec son rôle et, pour un agriculteur, son farmerId. */
    public AppUser requireUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentification requise");
        }
        return users.findActiveUserByEmail(auth.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                        "Aucun compte actif pour " + auth.getName()));
    }
}
