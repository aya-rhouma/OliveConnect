package isims.oliveconnect.dto;

import isims.oliveconnect.entity.enums.DataOrigin;
import isims.oliveconnect.entity.enums.VarietyUsage;
import java.time.Instant;

public record VarietyDto(
        String id,
        String code,
        String name,
        VarietyUsage usage,
        OilContentRangeDto oilContentPercent,
        HarvestPeriodDto harvestPeriod,
        String description,
        DataOrigin dataOrigin,
        Instant createdAt,
        Instant updatedAt
) {
}
