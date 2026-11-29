package isims.oliveconnect.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * Modification du libellé, de l'unité ou du seuil d'alerte. La quantité en stock ne se modifie
 * pas ici : elle ne change que par des mouvements (approvisionnement ou sortie), pour garder la trace.
 */
public record SupplyUpdateDto(
        @NotBlank @Size(min = 2, max = 120) String label,
        @NotBlank @Size(max = 20) String unit,
        @PositiveOrZero int minimumStock,
        @NotNull @PositiveOrZero Long version
) {}
