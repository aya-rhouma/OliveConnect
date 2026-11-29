package isims.oliveconnect.dto;

import jakarta.validation.constraints.*;

public record HarvestPeriodDto(
        @NotNull @Min(1) @Max(12) Integer startMonth,
        @NotNull @Min(1) @Max(12) Integer endMonth
) {
}
