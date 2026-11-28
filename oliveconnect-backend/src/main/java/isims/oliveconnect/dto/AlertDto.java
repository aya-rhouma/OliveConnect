package isims.oliveconnect.dto;

import isims.oliveconnect.entity.enums.AlertSeverity;
import isims.oliveconnect.entity.enums.AlertStatus;
import isims.oliveconnect.entity.enums.AlertType;
import isims.oliveconnect.entity.enums.DataOrigin;
import java.time.Instant;
import java.util.List;

public record AlertDto(
        String id,
        String code,
        String farmerId,
        String orchardId,
        AlertType type,
        AlertSeverity severity,
        AlertStatus status,
        String description,
        GeoPointDto location,
        String createdBy,
        String handledBy,
        List<StatusChangeDto> statusHistory,
        DataOrigin dataOrigin,
        Instant createdAt,
        Instant updatedAt
) {
}
