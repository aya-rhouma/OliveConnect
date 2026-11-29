package isims.oliveconnect.dto;

import isims.oliveconnect.entity.enums.AlertStatus;
import java.time.Instant;

public record StatusChangeDto(
        AlertStatus status,
        Instant at,
        String by,
        String comment
) {
}
