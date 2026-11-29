package isims.oliveconnect.repository;

import isims.oliveconnect.entity.Farmer;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.repository.MongoRepository;
import java.util.Optional;

public interface FarmerRepository extends MongoRepository<Farmer, ObjectId> {

    Optional<Farmer> findByCode(String code);

    boolean existsByCode(String code);

    /** Dernier code attribué (le code est complété sur 3 chiffres : le tri alphabétique suffit). */
    Optional<Farmer> findTopByOrderByCodeDesc();
}
