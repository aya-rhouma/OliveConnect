package isims.oliveconnect.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import isims.oliveconnect.entity.enums.StopStatus;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * Compte rendu d'un arrêt par le chef d'équipe : DONE avec la quantité ramassée, ou SKIPPED
 * (verger inaccessible...) ; la demande d'un arrêt sauté revient à VALIDATED pour être replanifiée.
 */
public record StopUpdateDto(
        @NotNull StopStatus status,
        @PositiveOrZero Double collectedQuantityKg
) {
    @JsonIgnore
    @AssertTrue(message = "status doit être DONE (avec collectedQuantityKg) ou SKIPPED")
    public boolean isConsistent() {
        return status == StopStatus.SKIPPED || (status == StopStatus.DONE && collectedQuantityKg != null);
    }
}
