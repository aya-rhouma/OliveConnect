package isims.oliveconnect.dto;

import jakarta.validation.constraints.*;

public record AddressDto(
        @NotBlank String governorate,
        @NotBlank String delegation,
        String village
) {
}
