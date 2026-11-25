package isims.oliveconnect.entity.enums;

import java.util.Arrays;

/**
 * Priorité d'une demande de récolte. En base, elle est stockée sous forme de rang
 * (1 = HIGH ... 3 = LOW) pour que l'index {status, priority, desiredDate} trie dans l'ordre métier.
 */
public enum Priority {
    HIGH(1), MEDIUM(2), LOW(3);

    private final int rank;

    Priority(int rank) {
        this.rank = rank;
    }

    public int rank() {
        return rank;
    }

    public static Priority fromRank(int rank) {
        return Arrays.stream(values())
                .filter(p -> p.rank == rank)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Rang de priorité inconnu : " + rank));
    }
}
