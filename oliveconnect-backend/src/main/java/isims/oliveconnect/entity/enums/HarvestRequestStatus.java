package isims.oliveconnect.entity.enums;

import java.util.Set;

/**
 * Workflow d'une demande de récolte :
 * DECLARED -> VALIDATED -> PLANNED -> IN_PROGRESS -> COMPLETED,
 * avec annulation possible tant que la collecte n'a pas commencé, et retour à VALIDATED
 * quand la demande est retirée d'une tournée ou que son arrêt est sauté.
 */
public enum HarvestRequestStatus {
    DECLARED, VALIDATED, PLANNED, IN_PROGRESS, COMPLETED, CANCELLED;

    /** Statuts atteignables directement depuis ce statut. */
    public Set<HarvestRequestStatus> nextStatuses() {
        return switch (this) {
            case DECLARED -> Set.of(VALIDATED, CANCELLED);
            case VALIDATED -> Set.of(PLANNED, CANCELLED);
            case PLANNED -> Set.of(IN_PROGRESS, VALIDATED, CANCELLED); // VALIDATED : retirée d'une tournée
            case IN_PROGRESS -> Set.of(COMPLETED, VALIDATED); // VALIDATED : arrêt sauté, à replanifier
            case COMPLETED, CANCELLED -> Set.of();
        };
    }

    public boolean canTransitionTo(HarvestRequestStatus target) {
        return target != null && nextStatuses().contains(target);
    }

    public boolean isFinal() {
        return nextStatuses().isEmpty();
    }
}
