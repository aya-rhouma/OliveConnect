package isims.oliveconnect.dto;

import isims.oliveconnect.entity.enums.FarmerStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

public record FarmerRequestDto(
        @NotBlank String firstName,
        @NotBlank String lastName,
        @NotBlank String phone,
        @NotNull @Valid AddressDto address,
        FarmerStatus status
) {
}
