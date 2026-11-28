package isims.oliveconnect.dto;

import isims.oliveconnect.entity.enums.VarietyUsage;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

public record VarietyRequestDto(
        @NotBlank String name,
        @NotNull VarietyUsage usage,
        @Valid OilContentRangeDto oilContentPercent,
        @Valid HarvestPeriodDto harvestPeriod,
        String description
) {
}
