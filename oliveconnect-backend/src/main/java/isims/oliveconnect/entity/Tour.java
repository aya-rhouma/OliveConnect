package isims.oliveconnect.entity;

import isims.oliveconnect.entity.enums.DataOrigin;
import isims.oliveconnect.entity.enums.StopStatus;
import isims.oliveconnect.entity.enums.TourStatus;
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
 * Tournée de collecte (collection tours). Les arrêts ordonnés sont imbriqués ;
 * resourceIds sert au calendrier par ressource et au contrôle de double réservation.
 */
@Document("tours")
@Getter
@Setter
@NoArgsConstructor
public class Tour {

    @Id
    private String id;
    private String code;
    private LocalDate date;
    private TourStatus status;

    @Field(targetType = FieldType.OBJECT_ID)
    private String teamLeaderId;

    @Field(targetType = FieldType.OBJECT_ID)
    private String pressId;

    @Field(targetType = FieldType.OBJECT_ID)
    private List<String> resourceIds = new ArrayList<>();

    private List<Stop> stops = new ArrayList<>();
    private Instant startedAt;
    private Instant completedAt;
    private Instant createdAt;

    @Version
    private Long version;

    private DataOrigin dataOrigin;

    /** Arrêt dans un verger pour une demande de récolte. */
    @Getter
    @Setter
    @NoArgsConstructor
    public static class Stop {
        private int order;

        @Field(targetType = FieldType.OBJECT_ID)
        private String harvestRequestId;

        @Field(targetType = FieldType.OBJECT_ID)
        private String orchardId;

        private Instant plannedAt;
        private StopStatus status;
        private Double collectedQuantityKg;
    }
}
