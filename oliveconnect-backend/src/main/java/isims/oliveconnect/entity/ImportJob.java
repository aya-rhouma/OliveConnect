package isims.oliveconnect.entity;

import isims.oliveconnect.entity.enums.ImportStatus;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.List;

/** Résultat et état d'un traitement d'import. */
@Data @NoArgsConstructor @AllArgsConstructor
@Document(collection = "importJobs")
public class ImportJob {
    @Id private String id;
    private String source;
    private Instant startedAt;
    private Instant finishedAt;
    private ImportStatus status;
    private long readCount;
    private long insertedCount;
    private long updatedCount;
    private long rejectedCount;
    private List<String> errors;
    private String triggeredBy;
}
