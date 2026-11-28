package isims.oliveconnect.entity;

import isims.oliveconnect.entity.enums.DataOrigin;
import isims.oliveconnect.entity.enums.NotificationType;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

import java.time.Instant;

/** Notification d'un utilisateur (collection notifications) ; pas de code métier. */
@Document("notifications")
@Getter
@Setter
@NoArgsConstructor
public class Notification {

    @Id
    private String id;

    @Field(targetType = FieldType.OBJECT_ID)
    private String userId;

    private NotificationType type;
    private String title;
    private String message;
    private String entityType;

    @Field(targetType = FieldType.OBJECT_ID)
    private String entityId;

    /** Code métier de l'objet concerné (ex. REQ-007), affiché sans requête supplémentaire. */
    private String entityCode;

    private boolean read;
    private Instant createdAt;
    private Instant readAt;
    private DataOrigin dataOrigin;
}
