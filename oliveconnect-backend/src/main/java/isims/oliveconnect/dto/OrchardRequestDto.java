package isims.oliveconnect.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;

/**
 * farmerId : imposé par le jeton pour un agriculteur, obligatoire pour le personnel.
 * totalAreaHa et treeCount ne sont pas saisis : le service les calcule (somme des parcelles).
 */
public record OrchardRequestDto(
        String farmerId,
        @NotBlank String name,
        @NotBlank String delegation,
        @NotNull @Valid GeoPointDto location,
        @NotEmpty @Valid List<ParcelDto> parcels,
        @Min(0) @Max(7) Integer maturityLevel
) {
}
