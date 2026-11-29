package isims.oliveconnect.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/** Mise à jour isolée de la capacité actuellement disponible. */
public record PressCapacityUpdateDto(@NotNull @PositiveOrZero Double availableCapacityKg) {}
