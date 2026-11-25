package isims.oliveconnect.repository;

import isims.oliveconnect.entity.Press;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface PressRepository extends MongoRepository<Press, String> {
    Optional<Press> findByCode(String code);
    boolean existsByCode(String code);
}
