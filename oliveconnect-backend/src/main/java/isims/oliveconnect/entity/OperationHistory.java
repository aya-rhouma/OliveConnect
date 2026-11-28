package isims.oliveconnect.entity;

import isims.oliveconnect.entity.enums.DataOrigin;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

import java.time.Instant;
import java.util.Map;

/** Entrée immuable de traçabilité d'une opération. */
@Data @NoArgsConstructor @AllArgsConstructor
@Document(collection = "operationHistory")
public class OperationHistory {
    @Id private String id;
    /** Null pour une action système. */
    @Field(targetType = FieldType.OBJECT_ID) private String actorId;
    private String action;
    private String entityType;
    @Field(targetType = FieldType.OBJECT_ID) private String entityId;
    private Instant timestamp;
    private Map<String, Object> details;
    private DataOrigin dataOrigin;
}
