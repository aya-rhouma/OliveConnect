package isims.oliveconnect.repository;

import isims.oliveconnect.entity.User;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.repository.MongoRepository;
import java.util.Optional;

public interface UserRepository extends MongoRepository<User, ObjectId> {

    Optional<User> findByCode(String code);

    boolean existsByCode(String code);

    /** Dernier code attribué (le code est complété sur 3 chiffres : le tri alphabétique suffit). */
    Optional<User> findTopByOrderByCodeDesc();

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    boolean existsByFarmerId(ObjectId farmerId);
}
