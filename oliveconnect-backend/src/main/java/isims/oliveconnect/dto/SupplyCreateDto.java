package isims.oliveconnect.dto;

import isims.oliveconnect.entity.enums.SupplyItem;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/** Nouvelle fourniture suivie en stock ; le code SUP-xxx est attribué par le service. */
public record SupplyCreateDto(
        @NotNull SupplyItem item,
        @NotBlank @Size(min = 2, max = 120) String label,
        @NotBlank @Size(max = 20) String unit,
        @PositiveOrZero int initialQuantity,
        @PositiveOrZero int minimumStock
) {}
