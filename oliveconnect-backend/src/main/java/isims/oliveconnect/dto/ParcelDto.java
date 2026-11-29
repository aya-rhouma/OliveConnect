package isims.oliveconnect.dto;

import isims.oliveconnect.entity.enums.IrrigationType;
import jakarta.validation.constraints.*;

public record ParcelDto(
        @NotBlank String parcelCode,
        @NotNull @Positive Double areaHa,
        @NotNull @PositiveOrZero Integer treeCount,
        @NotBlank String varietyId,
        @NotNull @Min(1900) Integer plantationYear,
        @NotNull IrrigationType irrigation
) {
}
