package isims.oliveconnect.dto;

import isims.oliveconnect.entity.enums.DataOrigin;
import isims.oliveconnect.entity.enums.SupplyItem;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

/** Stock d'une fourniture (filets, vibreurs) avec ses derniers mouvements. */
public record SupplyDto(
        @NotBlank @Pattern(regexp = "SUP-\\d{3,6}") String code,
        @NotNull SupplyItem item,
        @NotBlank @Size(min = 2, max = 120) String label,
        @NotBlank @Size(max = 20) String unit,
        @PositiveOrZero int quantityInStock,
        @PositiveOrZero int minimumStock,
        @Size(max = 100) List<@Valid @NotNull SupplyMovementDto> movements,
        Instant updatedAt,
        Long version,
        @NotNull DataOrigin dataOrigin
) {
    /** Vrai quand le stock passe sous le seuil : déclenche une notification SUPPLY_LOW. */
    public boolean isBelowMinimum() {
        return quantityInStock < minimumStock;
    }
}
