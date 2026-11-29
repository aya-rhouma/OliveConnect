package isims.oliveconnect.dto;

import isims.oliveconnect.entity.enums.Role;
import jakarta.validation.constraints.*;

/** farmerId obligatoire si role = FARMER, interdit sinon (vérifié par le service). */
public record UserCreateDto(
        @NotBlank @Email String email,
        @NotBlank @Size(min = 8, max = 72) String password,
        @NotBlank String fullName,
        @NotNull Role role,
        String farmerId
) {
}
