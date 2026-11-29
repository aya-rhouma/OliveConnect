package isims.oliveconnect.dto;

import isims.oliveconnect.entity.enums.Role;
import jakarta.validation.constraints.*;

/** Tous les champs sont optionnels : seuls ceux renseignés sont modifiés. */
public record UserUpdateDto(
        String fullName,
        Role role,
        String farmerId,
        Boolean enabled,
        @Size(min = 8, max = 72) String password
) {
}
