package isims.oliveconnect.repository;

import isims.oliveconnect.entity.Alert;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.repository.MongoRepository;
import isims.oliveconnect.entity.enums.AlertStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.Optional;

public interface AlertRepository extends MongoRepository<Alert, ObjectId> {

    Optional<Alert> findByCode(String code);

    boolean existsByCode(String code);

    /** Dernier code attribué (le code est complété sur 3 chiffres : le tri alphabétique suffit). */
    Optional<Alert> findTopByOrderByCodeDesc();

    Page<Alert> findByFarmerId(ObjectId farmerId, Pageable pageable);

    Page<Alert> findByStatus(AlertStatus status, Pageable pageable);

    Page<Alert> findByFarmerIdAndStatus(ObjectId farmerId, AlertStatus status, Pageable pageable);

    boolean existsByFarmerId(ObjectId farmerId);

    boolean existsByOrchardId(ObjectId orchardId);
}
