package isims.oliveconnect.repository;

import isims.oliveconnect.entity.ImportJob;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface ImportJobRepository extends MongoRepository<ImportJob, String> {
    List<ImportJob> findBySourceOrderByStartedAtDesc(String source);
}
