package isims.oliveconnect.lot3Test;

import isims.oliveconnect.config.CodeConvention;
import isims.oliveconnect.dto.AgricultureStatisticDto;
import isims.oliveconnect.dto.PressDto;
import isims.oliveconnect.dto.WeatherObservationDto;
import isims.oliveconnect.dto.WeighingDto;
import isims.oliveconnect.entity.enums.DataOrigin;
import isims.oliveconnect.entity.enums.ImportStatus;
import isims.oliveconnect.entity.enums.PressStatus;
import isims.oliveconnect.entity.enums.Quality;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Contrats communs T06 et validations DTO/configuration de test T16. */
class Lot3ConventionsAndDtoTests {
    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void conventionsDeCodeLot3AcceptentLesCodesMetierEtRefusentLesAutres() {
        assertEquals("PRESS-007", CodeConvention.format(CodeConvention.PRESS, 7, 3));
        assertEquals("WEIGH-0007", CodeConvention.format(CodeConvention.WEIGHING, 7, 4));
        assertTrue(CodeConvention.isValid("PRESS-001", CodeConvention.PRESS));
        assertTrue(CodeConvention.isValid("WEIGH-0001", CodeConvention.WEIGHING));
        assertFalse(CodeConvention.isValid("press-001", CodeConvention.PRESS));
        assertFalse(CodeConvention.isValid("PRESS-01", CodeConvention.PRESS));
        assertFalse(CodeConvention.isValid("WEIGH-0001", CodeConvention.PRESS));
        assertThrows(IllegalArgumentException.class, () -> CodeConvention.format("UNKNOWN", 1, 3));
    }

    @Test
    void enumsLot3ExposentLesValeursUtiliseesParMongoEtLesDtos() {
        assertEquals(List.of("ACTIVE", "INACTIVE", "MAINTENANCE"),
                java.util.Arrays.stream(PressStatus.values()).map(Enum::name).toList());
        assertEquals(List.of("A", "B", "C"),
                java.util.Arrays.stream(Quality.values()).map(Enum::name).toList());
        assertTrue(java.util.Arrays.stream(DataOrigin.values()).anyMatch(v -> v == DataOrigin.NASA_POWER));
        assertTrue(java.util.Arrays.stream(DataOrigin.values()).anyMatch(v -> v == DataOrigin.OPEN_DATA_TN));
        assertEquals(List.of("RUNNING", "SUCCESS", "PARTIAL", "FAILED"),
                java.util.Arrays.stream(ImportStatus.values()).map(Enum::name).toList());
    }

    @Test
    void dtosLot3ValidesSontAcceptes() {
        var now = Instant.parse("2026-11-21T06:00:00Z");
        var press = new PressDto("PRESS-001", "Pressoir Sfax",
                new PressDto.LocationDto("Point", List.of(10.76, 34.74)), 20000, 12000,
                PressStatus.ACTIVE, new PressDto.OpeningHoursDto("07:00", "18:00"), now, DataOrigin.SYNTHETIC);
        var weighing = new WeighingDto("WEIGH-0001", "TOUR-001", "ORCH-001", "FARM-001", "PRESS-001",
                1250, 250, 1000, Quality.A, now, DataOrigin.SYNTHETIC);
        var weather = new WeatherObservationDto("SFAX-CENTRE", now, "NASA_POWER", 19.4, 24.1, 14.8,
                0.0, 61.0, 3.2, 34.7406, 10.7603, now, DataOrigin.NASA_POWER);
        var statistic = new AgricultureStatisticDto("Sfax", "GOVERNORATE", "OLIVE_OIL_PRODUCTION",
                2025, 82000, "tonnes", "OPEN_DATA_TN", "DEMO-OLIVE-2025", now, DataOrigin.OPEN_DATA_TN);

        assertTrue(validator.validate(press).isEmpty());
        assertTrue(validator.validate(weighing).isEmpty());
        assertTrue(validator.validate(weather).isEmpty());
        assertTrue(validator.validate(statistic).isEmpty());
    }

    @Test
    void dtosLot3RejettentCodesEtValeursHorsPlage() {
        var now = Instant.parse("2026-11-21T06:00:00Z");
        var badPress = new PressDto("PRESS-1", "Pressoir Sfax",
                new PressDto.LocationDto("Point", List.of(10.76, 34.74)), 20000, 12000,
                PressStatus.ACTIVE, new PressDto.OpeningHoursDto("07:00", "18:00"), now, DataOrigin.SYNTHETIC);
        var badWeighing = new WeighingDto("BAD-CODE", "TOUR-001", "ORCH-001", "FARM-001", "PRESS-001",
                1250, 250, 1000, Quality.A, now, DataOrigin.SYNTHETIC);
        var badWeather = new WeatherObservationDto("SFAX-CENTRE", now, "NASA_POWER", 19.4, 24.1, 14.8,
                -1.0, 101.0, 3.2, 91.0, 10.76, now, DataOrigin.NASA_POWER);
        var badStatistic = new AgricultureStatisticDto("Sfax", "GOVERNORATE", "OLIVE_OIL_PRODUCTION",
                1800, 82000, "tonnes", "INS", "DEMO-OLIVE-2025", now, DataOrigin.SYNTHETIC);

        assertFalse(validator.validate(badPress).isEmpty());
        assertFalse(validator.validate(badWeighing).isEmpty());
        assertFalse(validator.validate(badWeather).isEmpty());
        assertFalse(validator.validate(badStatistic).isEmpty());
    }
}
