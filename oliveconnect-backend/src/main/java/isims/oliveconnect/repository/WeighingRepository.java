package isims.oliveconnect.repository;

import isims.oliveconnect.entity.Weighing;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface WeighingRepository extends MongoRepository<Weighing, String> {
    Optional<Weighing> findByCode(String code);
    boolean existsByCode(String code);
    boolean existsByPressId(String pressId);
    List<Weighing> findByTourIdOrderByReceivedAtDesc(String tourId);
    List<Weighing> findByOrchardIdOrderByReceivedAtDesc(String orchardId);
    List<Weighing> findByPressIdOrderByReceivedAtDesc(String pressId);
    List<Weighing> findByFarmerIdOrderByReceivedAtDesc(String farmerId);
}
