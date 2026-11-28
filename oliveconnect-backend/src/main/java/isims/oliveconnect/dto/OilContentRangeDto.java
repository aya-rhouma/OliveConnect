package isims.oliveconnect.dto;

import jakarta.validation.constraints.*;

public record OilContentRangeDto(
        @NotNull @DecimalMin("0") @DecimalMax("100") Double min,
        @NotNull @DecimalMin("0") @DecimalMax("100") Double max
) {
}
