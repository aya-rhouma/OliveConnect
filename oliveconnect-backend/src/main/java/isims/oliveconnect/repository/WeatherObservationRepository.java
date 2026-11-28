package isims.oliveconnect.repository;

import isims.oliveconnect.entity.WeatherObservation;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface WeatherObservationRepository extends MongoRepository<WeatherObservation, String> {
    Optional<WeatherObservation> findByLocationIdAndDateAndSource(String locationId, Instant date, String source);
    List<WeatherObservation> findByLocationIdAndDateBetweenOrderByDateAsc(String locationId, Instant from, Instant to);
}
