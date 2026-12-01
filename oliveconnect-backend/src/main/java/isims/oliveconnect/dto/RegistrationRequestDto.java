package isims.oliveconnect.dto;

import isims.oliveconnect.entity.enums.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Demande publique de création de compte ; le rôle sera activé par un administrateur. */
public record RegistrationRequestDto(
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Size(min = 8, max = 72) String password,
        @NotBlank @Size(max = 120) String fullName,
        @NotNull Role role,
        @Size(max = 40) String phone,
        @Size(max = 100) String governorate,
        @Size(max = 100) String delegation
) {
}
