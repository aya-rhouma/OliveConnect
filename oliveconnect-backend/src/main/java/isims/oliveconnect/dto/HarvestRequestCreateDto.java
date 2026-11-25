package isims.oliveconnect.dto;

import isims.oliveconnect.entity.enums.HarvestRequestType;
import isims.oliveconnect.entity.enums.Priority;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Déclaration de récolte saisie par l'agriculteur. Le code, le statut (DECLARED), l'agriculteur
 * (déduit du verger) et les dates techniques sont fixés par le service, pas par le client.
 */
public record HarvestRequestCreateDto(
        @NotBlank @Pattern(regexp = "ORCH-\\d{3,6}") String orchardCode,
        @NotNull HarvestRequestType type,
        @NotNull Priority priority,
        @NotNull @FutureOrPresent LocalDate desiredDate,
        @Positive double estimatedQuantityKg,
        @Size(max = 500) String comment
) {}
