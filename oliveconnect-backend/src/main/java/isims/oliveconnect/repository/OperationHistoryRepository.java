package isims.oliveconnect.repository;

import isims.oliveconnect.entity.OperationHistory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface OperationHistoryRepository extends MongoRepository<OperationHistory, String> {
    Page<OperationHistory> findByEntityTypeAndEntityIdOrderByTimestampDesc(
            String entityType, String entityId, Pageable pageable);
    Page<OperationHistory> findByActorIdOrderByTimestampDesc(String actorId, Pageable pageable);
}
