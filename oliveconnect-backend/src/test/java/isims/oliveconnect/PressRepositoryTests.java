package isims.oliveconnect;

import isims.oliveconnect.entity.Press;
import isims.oliveconnect.entity.enums.DataOrigin;
import isims.oliveconnect.entity.enums.PressStatus;
import isims.oliveconnect.repository.PressRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataMongoTest
class PressRepositoryTests {
    @Autowired
    private PressRepository pressRepository;

    @Test
    void retrouveUnPressParCode() {
        pressRepository.deleteAll();

        Press press = new Press(
                null,
                "PRESS-123",
                "Presse de test",
                new Press.Location("Point", List.of(10.75, 34.74)),
                20000,
                15000,
                PressStatus.ACTIVE,
                new Press.OpeningHours("08:00", "17:00"),
                null,
                DataOrigin.SYNTHETIC
        );

        pressRepository.save(press);

        assertThat(pressRepository.findByCode("PRESS-123"))
                .isPresent()
                .get()
                .extracting(Press::getName)
                .isEqualTo("Presse de test");

        pressRepository.deleteAll();
    }
}
