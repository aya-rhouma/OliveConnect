package isims.oliveconnect.dto;

import isims.oliveconnect.entity.enums.DataOrigin;
import isims.oliveconnect.entity.enums.HarvestRequestStatus;
import isims.oliveconnect.entity.enums.HarvestRequestType;
import isims.oliveconnect.entity.enums.Priority;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Demande de récolte exposée par l'API ; les références sont des codes métier. */
public record HarvestRequestDto(
        @NotBlank @Pattern(regexp = "REQ-\\d{3,6}") String code,
        @NotBlank @Pattern(regexp = "ORCH-\\d{3,6}") String orchardCode,
        @NotBlank @Pattern(regexp = "FARM-\\d{3,6}") String farmerCode,
        @NotNull HarvestRequestType type,
        @NotNull Priority priority,
        @NotNull LocalDate desiredDate,
        @Positive double estimatedQuantityKg,
        @NotNull HarvestRequestStatus status,
        @Size(max = 500) String comment,
        @Pattern(regexp = "TOUR-\\d{3,6}") String tourCode,
        @NotNull Instant declaredAt,
        Instant updatedAt,
        @NotEmpty @Size(max = 20) List<@Valid @NotNull StatusChangeDto> statusHistory,
        Long version,
        @NotNull DataOrigin dataOrigin
) {
    /** Entrée de l'historique des statuts (sert au calcul du délai de collecte). */
    public record StatusChangeDto(
            @NotNull HarvestRequestStatus status,
            @NotNull Instant at,
            String byUsername
    ) {}
}
