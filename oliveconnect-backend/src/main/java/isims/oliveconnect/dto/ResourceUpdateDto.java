package isims.oliveconnect.dto;

import isims.oliveconnect.entity.enums.ResourceStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * Modification d'une ressource. Le type ne change pas (une benne reste une benne).
 * {@code version} est celle lue par le client : si la ressource a été modifiée entre-temps
 * (autre écran, affectation à une tournée), la mise à jour est refusée avec 409.
 */
public record ResourceUpdateDto(
        @NotBlank @Size(min = 2, max = 120) String name,
        @NotNull ResourceStatus status,
        @Positive Double capacityKg,
        @Pattern(regexp = "\\+?[0-9 ]{8,15}") String phone,
        @Size(max = 500) String notes,
        @NotNull @PositiveOrZero Long version
) {}
