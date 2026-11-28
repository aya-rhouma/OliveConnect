package isims.oliveconnect.repository;

import isims.oliveconnect.entity.Resource;
import isims.oliveconnect.entity.enums.ResourceStatus;
import isims.oliveconnect.entity.enums.ResourceType;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ResourceRepository extends MongoRepository<Resource, String> {

    Optional<Resource> findByCode(String code);

    boolean existsByCode(String code);

    List<Resource> findByCodeIn(Collection<String> codes);

    /** Index {type, status}. */
    List<Resource> findByTypeAndStatusOrderByCodeAsc(ResourceType type, ResourceStatus status);

    List<Resource> findByStatusOrderByTypeAscCodeAsc(ResourceStatus status);

    List<Resource> findByTypeOrderByCodeAsc(ResourceType type);

    List<Resource> findAllByOrderByCodeAsc();
}
