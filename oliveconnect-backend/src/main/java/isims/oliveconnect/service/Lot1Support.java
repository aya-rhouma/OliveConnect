package isims.oliveconnect.service;

import isims.oliveconnect.config.CodeConvention;
import isims.oliveconnect.exception.BadRequestException;
import org.bson.types.ObjectId;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * Outils communs aux services du lot 1 : identifiants, dates et codes métier.
 *
 * <p>Les codes suivent la convention de l'équipe (PREFIXE-123456, index unique + nouvelle tentative).
 * FARM et ORCH passent par CodeConvention ; USER, VAR et ALRT sont gérés ici car CodeConvention
 * ne les connaît pas encore.
 */
public final class Lot1Support {

    public static final String USER = "USER";
    public static final String VARIETY = "VAR";
    public static final String ALERT = "ALRT";

    static final int MAX_PAGE_SIZE = 50;
    static final int CODE_ATTEMPTS = 5;

    private static final SecureRandom RANDOM = new SecureRandom();

    private Lot1Support() {
    }

    /** Vrai si la valeur est un _id MongoDB (24 caractères hexadécimaux). */
    public static boolean isId(String value) {
        return value != null && ObjectId.isValid(value);
    }

    public static ObjectId toObjectId(String value, String field) {
        if (!isId(value)) {
            throw new BadRequestException("Identifiant invalide pour " + field);
        }
        return new ObjectId(value);
    }

    public static String hex(ObjectId id) {
        return id == null ? null : id.toHexString();
    }

    /** MongoDB ne conserve que les millisecondes : on tronque comme le fait le lot 2. */
    public static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MILLIS);
    }

    public static String newCode(String prefix) {
        if (CodeConvention.FARMER.equals(prefix) || CodeConvention.ORCHARD.equals(prefix)) {
            return CodeConvention.random(prefix);
        }
        return String.format("%s-%06d", prefix, RANDOM.nextInt(1_000_000));
    }
}
