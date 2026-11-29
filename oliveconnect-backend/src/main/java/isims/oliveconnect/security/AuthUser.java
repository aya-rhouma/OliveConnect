package isims.oliveconnect.security;

import isims.oliveconnect.entity.User;
import isims.oliveconnect.entity.enums.Role;
import org.bson.types.ObjectId;

import java.security.Principal;

/**
 * Utilisateur authentifié, reconstruit à chaque requête à partir du jeton JWT.
 * farmerId n'est renseigné que pour le rôle FARMER.
 *
 * <p>Implémente Principal : {@code authentication.getName()} renvoie l'email du compte, comme le
 * font les services du lot 2 (UserDirectory.findActiveUserByEmail) avec l'ancienne authentification.
 */
public record AuthUser(ObjectId id, String code, String email, String fullName, Role role, ObjectId farmerId)
        implements Principal {

    public static AuthUser from(User u) {
        return new AuthUser(u.getId(), u.getCode(), u.getEmail(), u.getFullName(), u.getRole(), u.getFarmerId());
    }

    @Override
    public String getName() {
        return email;
    }
}
