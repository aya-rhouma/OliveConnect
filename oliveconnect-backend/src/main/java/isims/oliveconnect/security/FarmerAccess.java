package isims.oliveconnect.security;

import isims.oliveconnect.entity.enums.Role;
import org.bson.types.ObjectId;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Contrôle d'accès par farmerId, À UTILISER PAR LES TROIS LOTS.
 * Règle : un agriculteur (rôle FARMER) ne voit et ne modifie que ses propres données ;
 * les autres rôles ne sont pas restreints par agriculteur.
 *
 * Exemples dans un service :
 *   ObjectId only = farmerAccess.restrictedFarmerId();          // null = pas de filtre
 *   List<X> list = (only == null) ? repo.findAll() : repo.findByFarmerId(only);
 *
 *   farmerAccess.assertCanAccessFarmer(entity.getFarmerId());   // refuse avec 403 sinon
 */
@Component
public class FarmerAccess {

    /** Utilisateur de la requête en cours. */
    public AuthUser currentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthUser user)) {
            throw new AccessDeniedException("Utilisateur non authentifié");
        }
        return user;
    }

    public boolean isFarmer() {
        return currentUser().role() == Role.FARMER;
    }

    /**
     * farmerId imposé pour un agriculteur, null pour le personnel (aucune restriction).
     * Un compte FARMER sans farmerId est refusé : sans cela il serait traité comme du personnel.
     */
    public ObjectId restrictedFarmerId() {
        AuthUser user = currentUser();
        if (user.role() != Role.FARMER) {
            return null;
        }
        if (user.farmerId() == null) {
            throw new AccessDeniedException("Compte agriculteur sans agriculteur associé");
        }
        return user.farmerId();
    }

    /** Lève une AccessDeniedException (HTTP 403) si un agriculteur vise les données d'un autre. */
    public void assertCanAccessFarmer(ObjectId farmerId) {
        ObjectId only = restrictedFarmerId();
        if (only != null && !only.equals(farmerId)) {
            throw new AccessDeniedException("Accès refusé : ressource d'un autre agriculteur");
        }
    }
}
