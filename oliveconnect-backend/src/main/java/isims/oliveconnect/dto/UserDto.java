package isims.oliveconnect.dto;

import isims.oliveconnect.entity.User;
import isims.oliveconnect.entity.enums.DataOrigin;
import isims.oliveconnect.entity.enums.Role;
import java.time.Instant;

/** Vue d'un compte : ne contient jamais le hash du mot de passe. */
public record UserDto(
        String id,
        String code,
        String email,
        String fullName,
        Role role,
        String farmerId,
        boolean enabled,
        DataOrigin dataOrigin,
        Instant createdAt,
        Instant updatedAt
) {

    public static UserDto from(User u) {
        return new UserDto(
                u.getId().toHexString(), u.getCode(), u.getEmail(), u.getFullName(), u.getRole(),
                u.getFarmerId() == null ? null : u.getFarmerId().toHexString(),
                u.isEnabled(), u.getDataOrigin(), u.getCreatedAt(), u.getUpdatedAt());
    }
}
