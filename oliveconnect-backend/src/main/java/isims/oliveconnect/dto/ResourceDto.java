package isims.oliveconnect.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import isims.oliveconnect.entity.enums.DataOrigin;
import isims.oliveconnect.entity.enums.ResourceStatus;
import isims.oliveconnect.entity.enums.ResourceType;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.Instant;

/** Ressource humaine ou matérielle ; {@code version} protège contre les doubles réservations. */
public record ResourceDto(
        @NotBlank @Pattern(regexp = "RES-\\d{3,6}") String code,
        @NotNull ResourceType type,
        @NotBlank @Size(min = 2, max = 120) String name,
        @NotNull ResourceStatus status,
        @Positive Double capacityKg,
        @Pattern(regexp = "\\+?[0-9 ]{8,15}") String phone,
        @Size(max = 500) String notes,
        Instant updatedAt,
        Long version,
        @NotNull DataOrigin dataOrigin
) {
    /** Une benne doit déclarer sa capacité, nécessaire au taux de remplissage du tableau de bord. */
    @JsonIgnore
    @AssertTrue(message = "capacityKg est obligatoire pour une benne (TRAILER)")
    public boolean isCapacityPresentForTrailer() {
        return type != ResourceType.TRAILER || capacityKg != null;
    }
}
