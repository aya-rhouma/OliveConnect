package isims.oliveconnect.dto;

import isims.oliveconnect.entity.enums.AlertStatus;
import jakarta.validation.constraints.*;

public record AlertStatusUpdateDto(
        @NotNull AlertStatus status,
        String comment
) {
}
