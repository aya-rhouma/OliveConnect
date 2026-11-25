package isims.oliveconnect.config;

import java.util.Map;
import java.util.regex.Pattern;

/** Conventions communes des identifiants métier OliveConnect. */
public final class CodeConvention {
    public static final String FARMER = "FARM", ORCHARD = "ORCH", REQUEST = "REQ",
            TOUR = "TOUR", PRESS = "PRESS", WEIGHING = "WEIGH";

    public static final String PATTERN = "^[A-Z]{3,6}-\\d{3,6}$";
    private static final Map<String, String> PREFIXES = Map.of(
            "FARMER", FARMER, "ORCHARD", ORCHARD, "REQUEST", REQUEST,
            "TOUR", TOUR, "PRESS", PRESS, "WEIGHING", WEIGHING);
    private static final java.security.SecureRandom RND = new java.security.SecureRandom();

    private CodeConvention() {}

    /** Code de démo : PRESS-001 (width = 3) ou WEIGH-0001 (width = 4). */
    public static String format(String prefix, int n, int width) {
        requirePrefix(prefix);
        if (n < 0 || width < 3 || width > 6 || n >= Math.pow(10, width)) {
            throw new IllegalArgumentException("n doit être positif ou nul et width compris entre 3 et 6");
        }
        return String.format("%s-%0" + width + "d", prefix, n);
    }

    /** Code généré à l'exécution : pas de compteur partagé, l'index unique + un retry gèrent les collisions. */
    public static String random(String prefix) {
        requirePrefix(prefix);
        return String.format("%s-%06d", prefix, RND.nextInt(1_000_000));
    }

    public static boolean isValid(String code, String prefix) {
        return code != null && isKnownPrefix(prefix)
                && Pattern.matches("^" + Pattern.quote(prefix) + "-\\d{3,6}$", code);
    }

    /** Retourne le préfixe associé à une entité (ex. PRESS pour PRESS-001). */
    public static String prefixFor(String entity) {
        String prefix = PREFIXES.get(entity);
        if (prefix == null) {
            throw new IllegalArgumentException("Entité sans convention de code : " + entity);
        }
        return prefix;
    }

    private static boolean isKnownPrefix(String prefix) {
        return prefix != null && PREFIXES.containsValue(prefix);
    }

    private static void requirePrefix(String prefix) {
        if (!isKnownPrefix(prefix)) {
            throw new IllegalArgumentException("Préfixe de code inconnu : " + prefix);
        }
    }
}
