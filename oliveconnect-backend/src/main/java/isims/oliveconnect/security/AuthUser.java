package isims.oliveconnect.security;

import isims.oliveconnect.entity.User;
import isims.oliveconnect.entity.enums.Role;
import org.bson.types.ObjectId;

/**
 * Utilisateur authentifié, reconstruit à chaque requête à partir du jeton JWT.
 * farmerId n'est renseigné que pour le rôle FARMER.
 */
public record AuthUser(ObjectId id, String code, String email, String fullName, Role role, ObjectId farmerId) {

    public static AuthUser from(User u) {
        return new AuthUser(u.getId(), u.getCode(), u.getEmail(), u.getFullName(), u.getRole(), u.getFarmerId());
    }
}
