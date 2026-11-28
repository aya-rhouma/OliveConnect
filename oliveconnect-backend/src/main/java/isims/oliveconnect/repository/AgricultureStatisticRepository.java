package isims.oliveconnect.repository;

import isims.oliveconnect.entity.AgricultureStatistic;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface AgricultureStatisticRepository extends MongoRepository<AgricultureStatistic, String> {
    Optional<AgricultureStatistic> findBySourceAndSourceDatasetAndTerritoryAndIndicatorAndYear(
            String source, String sourceDataset, String territory, String indicator, int year);
    List<AgricultureStatistic> findByIndicatorAndTerritoryOrderByYearAsc(String indicator, String territory);
}
