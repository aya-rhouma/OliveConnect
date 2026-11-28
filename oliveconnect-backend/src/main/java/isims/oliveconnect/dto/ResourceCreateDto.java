package isims.oliveconnect.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import isims.oliveconnect.entity.enums.ResourceStatus;
import isims.oliveconnect.entity.enums.ResourceType;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Création d'une ressource par le responsable logistique ; le code RES-xxx est attribué par le service. */
public record ResourceCreateDto(
        @NotNull ResourceType type,
        @NotBlank @Size(min = 2, max = 120) String name,
        ResourceStatus status,
        @Positive Double capacityKg,
        @Pattern(regexp = "\\+?[0-9 ]{8,15}") String phone,
        @Size(max = 500) String notes
) {
    @JsonIgnore
    @AssertTrue(message = "capacityKg est obligatoire pour une benne (TRAILER)")
    public boolean isCapacityPresentForTrailer() {
        return type != ResourceType.TRAILER || capacityKg != null;
    }
}
