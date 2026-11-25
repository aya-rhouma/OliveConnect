package isims.oliveconnect.dto;

import isims.oliveconnect.entity.enums.HarvestRequestStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * Demande de changement de statut d'une demande de récolte. {@code version} est la version lue par
 * le client : si le document a changé entre-temps, le service refuse la modification (@Version).
 */
public record StatusChangeRequestDto(
        @NotNull HarvestRequestStatus targetStatus,
        @Size(max = 500) String comment,
        @NotNull @PositiveOrZero Long version
) {}
