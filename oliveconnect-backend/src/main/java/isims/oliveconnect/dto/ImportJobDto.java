package isims.oliveconnect.dto;

import isims.oliveconnect.entity.enums.ImportStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

/** État et résultat d'un traitement d'import. */
public record ImportJobDto(
        String id,
        @NotBlank String source,
        @NotNull Instant startedAt,
        Instant finishedAt,
        @NotNull ImportStatus status,
        @PositiveOrZero long readCount,
        @PositiveOrZero long insertedCount,
        @PositiveOrZero long updatedCount,
        @PositiveOrZero long rejectedCount,
        @Size(max = 50) List<@NotBlank @Size(max = 1000) String> errors,
        String triggeredBy
) {}
