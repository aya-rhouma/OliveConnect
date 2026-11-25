package isims.oliveconnect.dto;

import isims.oliveconnect.entity.enums.DataOrigin;
import isims.oliveconnect.entity.enums.StopStatus;
import isims.oliveconnect.entity.enums.TourStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Tournée de collecte avec ses arrêts ordonnés (imbriqués en base). */
public record TourDto(
        @NotBlank @Pattern(regexp = "TOUR-\\d{3,6}") String code,
        @NotNull LocalDate date,
        @NotNull TourStatus status,
        String teamLeaderUsername,
        @Pattern(regexp = "PRESS-\\d{3,6}") String pressCode,
        @NotNull @Size(max = 30) List<@NotNull @Pattern(regexp = "RES-\\d{3,6}") String> resourceCodes,
        @NotEmpty @Size(max = 30) List<@Valid @NotNull StopDto> stops,
        Instant startedAt,
        Instant completedAt,
        Long version,
        @NotNull DataOrigin dataOrigin
) {
    public record StopDto(
            @Positive int order,
            @NotBlank @Pattern(regexp = "REQ-\\d{3,6}") String requestCode,
            @NotBlank @Pattern(regexp = "ORCH-\\d{3,6}") String orchardCode,
            Instant plannedAt,
            @NotNull StopStatus status,
            @PositiveOrZero Double collectedQuantityKg
    ) {}
}
