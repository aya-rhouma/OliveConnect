package isims.oliveconnect.security;

/**
 * Utilisateur connecté, lu dans la collection users du lot 1.
 * Rôles du lot 1 : ADMIN, FARMER, COLLECTION_MANAGER, TEAM_LEADER, LOGISTICS_MANAGER, PRESS_MANAGER.
 *
 * @param farmerId renseigné seulement pour un compte agriculteur
 */
public record AppUser(String id, String email, String role, String farmerId) {

    public static final String ADMIN = "ADMIN";
    public static final String FARMER = "FARMER";
    public static final String COLLECTION_MANAGER = "COLLECTION_MANAGER";
    public static final String TEAM_LEADER = "TEAM_LEADER";
    public static final String LOGISTICS_MANAGER = "LOGISTICS_MANAGER";

    public boolean hasAnyRole(String... roles) {
        for (String r : roles) if (r.equals(role)) return true;
        return false;
    }

    public boolean isFarmer() {
        return FARMER.equals(role) && farmerId != null;
    }
}
