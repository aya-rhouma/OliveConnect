package isims.oliveconnect.repository;

import isims.oliveconnect.entity.Press;
import isims.oliveconnect.entity.enums.PressStatus;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface PressRepository extends MongoRepository<Press, String> {
    Optional<Press> findByCode(String code);
    boolean existsByCode(String code);
    List<Press> findByStatus(PressStatus status);
}
