package isims.oliveconnect.dto;

import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

/**
 * Planification d'une tournée par le responsable de collecte. L'ordre de {@code requestCodes}
 * donne l'ordre des arrêts ; chaque demande doit être VALIDATED et chaque ressource libre ce jour-là.
 */
public record TourCreateDto(
        @NotNull @FutureOrPresent LocalDate date,
        @NotEmpty @Size(max = 30) List<@NotNull @Pattern(regexp = "REQ-\\d{3,6}") String> requestCodes,
        @NotEmpty @Size(max = 30) List<@NotNull @Pattern(regexp = "RES-\\d{3,6}") String> resourceCodes,
        @Pattern(regexp = "PRESS-\\d{3,6}") String pressCode,
        String teamLeaderUsername
) {}
