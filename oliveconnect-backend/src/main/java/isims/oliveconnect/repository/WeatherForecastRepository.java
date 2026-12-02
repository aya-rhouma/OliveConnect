package isims.oliveconnect.repository;

import isims.oliveconnect.entity.WeatherForecast;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface WeatherForecastRepository extends MongoRepository<WeatherForecast, String> {
    Optional<WeatherForecast> findByLocationIdAndDateAndSource(String locationId, Instant date, String source);
    List<WeatherForecast> findByLocationIdAndDateBetweenOrderByDateAsc(String locationId, Instant from, Instant to);
}
