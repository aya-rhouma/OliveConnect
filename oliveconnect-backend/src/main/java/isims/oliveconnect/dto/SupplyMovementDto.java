package isims.oliveconnect.dto;

import isims.oliveconnect.entity.enums.MovementType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.Instant;

/**
 * Mouvement de stock : approvisionnement (IN, avec fournisseur) ou sortie pour une tournée (OUT).
 * Sert aussi de corps de requête pour enregistrer un approvisionnement ({@code at} rempli par le service si absent).
 */
public record SupplyMovementDto(
        @NotNull MovementType type,
        @Positive int quantity,
        Instant at,
        @Size(max = 120) String supplier,
        @Pattern(regexp = "TOUR-\\d{3,6}") String tourCode
) {}
