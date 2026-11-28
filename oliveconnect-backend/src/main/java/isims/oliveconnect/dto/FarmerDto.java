package isims.oliveconnect.dto;

import isims.oliveconnect.entity.enums.DataOrigin;
import isims.oliveconnect.entity.enums.FarmerStatus;
import java.time.Instant;

public record FarmerDto(
        String id,
        String code,
        String firstName,
        String lastName,
        String phone,
        AddressDto address,
        FarmerStatus status,
        DataOrigin dataOrigin,
        Instant createdAt,
        Instant updatedAt
) {
}
