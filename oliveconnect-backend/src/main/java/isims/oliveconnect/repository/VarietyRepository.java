package isims.oliveconnect.repository;

import isims.oliveconnect.entity.Variety;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.repository.MongoRepository;
import java.util.Optional;

public interface VarietyRepository extends MongoRepository<Variety, ObjectId> {

    Optional<Variety> findByCode(String code);

    boolean existsByCode(String code);

    /** Dernier code attribué (le code est complété sur 3 chiffres : le tri alphabétique suffit). */
    Optional<Variety> findTopByOrderByCodeDesc();

    boolean existsByNameIgnoreCase(String name);

    Optional<Variety> findByNameIgnoreCase(String name);
}
