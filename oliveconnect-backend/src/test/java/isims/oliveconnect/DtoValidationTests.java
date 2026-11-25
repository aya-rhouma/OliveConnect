package isims.oliveconnect;

import isims.oliveconnect.dto.WeighingDto;
import isims.oliveconnect.entity.enums.DataOrigin;
import isims.oliveconnect.entity.enums.Quality;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DtoValidationTests {

    private final Validator validator =
            Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void weighingValideNeContientAucuneErreur() {
        var dto = new WeighingDto(
                "WEIGH-0001",
                "TOUR-001",
                "ORCH-001",
                "FARM-001",
                "PRESS-001",
                1250,
                250,
                1000,
                Quality.A,
                Instant.parse("2026-11-05T09:30:00Z"),
                DataOrigin.SYNTHETIC
        );

        assertTrue(validator.validate(dto).isEmpty());
    }

    @Test
    void codeDePeseeInvalideEstRejete() {
        var dto = new WeighingDto(
                "MAUVAIS-CODE",
                "TOUR-001",
                "ORCH-001",
                "FARM-001",
                "PRESS-001",
                1250,
                250,
                1000,
                Quality.A,
                Instant.parse("2026-11-05T09:30:00Z"),
                DataOrigin.SYNTHETIC
        );

        assertFalse(validator.validate(dto).isEmpty());
    }
}