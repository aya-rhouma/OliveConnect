package isims.oliveconnect.entity;

import isims.oliveconnect.entity.enums.DataOrigin;
import isims.oliveconnect.entity.enums.HarvestRequestStatus;
import isims.oliveconnect.entity.enums.HarvestRequestType;
import isims.oliveconnect.entity.enums.Priority;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Demande de récolte (collection harvestRequests, schéma dans db/init-lot2.js).
 * farmerId est recopié depuis le verger pour filtrer et agréger sans jointure.
 * priority est stockée en rang 1..3 grâce à MongoConversionsConfig.
 */
@Document("harvestRequests")
@Getter
@Setter
@NoArgsConstructor
public class HarvestRequest {

    @Id
    private String id;
    private String code;

    @Field(targetType = FieldType.OBJECT_ID)
    private String orchardId;

    @Field(targetType = FieldType.OBJECT_ID)
    private String farmerId;

    private HarvestRequestType type;
    private Priority priority;
    private LocalDate desiredDate;
    private double estimatedQuantityKg;
    private HarvestRequestStatus status;
    private String comment;

    @Field(targetType = FieldType.OBJECT_ID)
    private String tourId;

    private Instant declaredAt;
    private Instant updatedAt;
    private List<StatusChange> statusHistory = new ArrayList<>();

    @Version
    private Long version;

    private DataOrigin dataOrigin;

    /** Entrée de l'historique des statuts (imbriquée, 20 au maximum). */
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StatusChange {
        private HarvestRequestStatus status;
        private Instant at;

        @Field(targetType = FieldType.OBJECT_ID)
        private String by;
    }
}
