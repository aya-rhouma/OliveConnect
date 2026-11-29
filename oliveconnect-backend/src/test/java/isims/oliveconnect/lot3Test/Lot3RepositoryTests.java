package isims.oliveconnect.lot3Test;

import isims.oliveconnect.entity.AgricultureStatistic;
import isims.oliveconnect.entity.ImportJob;
import isims.oliveconnect.entity.OperationHistory;
import isims.oliveconnect.entity.Press;
import isims.oliveconnect.entity.WeatherObservation;
import isims.oliveconnect.entity.Weighing;
import isims.oliveconnect.entity.enums.DataOrigin;
import isims.oliveconnect.entity.enums.ImportStatus;
import isims.oliveconnect.entity.enums.PressStatus;
import isims.oliveconnect.entity.enums.Quality;
import isims.oliveconnect.repository.AgricultureStatisticRepository;
import isims.oliveconnect.repository.ImportJobRepository;
import isims.oliveconnect.repository.OperationHistoryRepository;
import isims.oliveconnect.repository.PressRepository;
import isims.oliveconnect.repository.WeatherObservationRepository;
import isims.oliveconnect.repository.WeighingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Persistance et méthodes DAO pour les six collections lot 3 (T19/T20). */
@SpringBootTest
class Lot3RepositoryTests {
    private static final Instant NOW = Instant.parse("2026-11-21T06:00:00Z");
    private static final String TOUR_ID = "65a000000000000000000001";
    private static final String ORCHARD_ID = "65a000000000000000000002";
    private static final String FARMER_ID = "65a000000000000000000003";
    private static final String PRESS_ID = "65a000000000000000000004";

    @Autowired PressRepository presses;
    @Autowired WeighingRepository weighings;
    @Autowired WeatherObservationRepository weather;
    @Autowired AgricultureStatisticRepository statistics;
    @Autowired ImportJobRepository jobs;
    @Autowired OperationHistoryRepository history;

    @BeforeEach
    void cleanLot3Collections() {
        presses.deleteAll();
        weighings.deleteAll();
        weather.deleteAll();
        statistics.deleteAll();
        jobs.deleteAll();
        history.deleteAll();
    }

    @Test
    void sauvegardeEtRechercheLesDocumentsDesSixCollectionsLot3() {
        presses.save(new Press(null, "PRESS-101", "Pressoir test",
                new Press.Location("Point", List.of(10.76, 34.74)), 20000, 12000,
                PressStatus.ACTIVE, new Press.OpeningHours("07:00", "18:00"), NOW, DataOrigin.SYNTHETIC));
        weighings.save(new Weighing(null, "WEIGH-101", TOUR_ID, ORCHARD_ID, FARMER_ID, PRESS_ID,
                1250, 250, 1000, Quality.A, NOW, null, DataOrigin.SYNTHETIC));
        weather.save(new WeatherObservation(null, "SFAX-CENTRE", NOW, "NASA_POWER", 19.4, 24.1, 14.8,
                0.0, 61.0, 3.2, 34.7406, 10.7603, NOW, DataOrigin.NASA_POWER));
        statistics.save(new AgricultureStatistic(null, "Sfax", "GOVERNORATE", "OLIVE_OIL_PRODUCTION",
                2025, 82000, "tonnes", "INS", "DEMO-OLIVE-2025", NOW, DataOrigin.SYNTHETIC));
        jobs.save(new ImportJob(null, "NASA_POWER", NOW, NOW, ImportStatus.SUCCESS,
                2, 2, 0, 0, List.of(), "test"));
        history.save(new OperationHistory(null, null, "CAPACITY_UPDATED", "PRESS", PRESS_ID, NOW,
                Map.of("availableCapacityKg", 12000), DataOrigin.SYNTHETIC));

        assertThat(presses.findByCode("PRESS-101")).isPresent();
        assertThat(weighings.findByPressIdOrderByReceivedAtDesc(PRESS_ID)).extracting(Weighing::getCode)
                .containsExactly("WEIGH-101");
        assertThat(weather.findByLocationIdAndDateAndSource("SFAX-CENTRE", NOW, "NASA_POWER")).isPresent();
        assertThat(statistics.findBySourceAndSourceDatasetAndTerritoryAndIndicatorAndYear(
                "INS", "DEMO-OLIVE-2025", "Sfax", "OLIVE_OIL_PRODUCTION", 2025)).isPresent();
        assertThat(jobs.findBySourceOrderByStartedAtDesc("NASA_POWER")).hasSize(1);
        assertThat(history.findByEntityTypeAndEntityIdOrderByTimestampDesc("PRESS", PRESS_ID,
                PageRequest.of(0, 10)).getContent()).hasSize(1);
    }
}
