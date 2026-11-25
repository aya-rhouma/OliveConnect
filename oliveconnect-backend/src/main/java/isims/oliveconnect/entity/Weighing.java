package isims.oliveconnect.entity;

import isims.oliveconnect.entity.enums.DataOrigin;
import isims.oliveconnect.entity.enums.Quality;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

import java.time.Instant;

/** Pesée reçue par un pressoir. Les références Mongo sont des ObjectId. */
@Data @NoArgsConstructor @AllArgsConstructor
@Document(collection = "weighings")
public class Weighing {
    @Id private String id;
    private String code;
    @Field(targetType = FieldType.OBJECT_ID) private String tourId;
    @Field(targetType = FieldType.OBJECT_ID) private String orchardId;
    @Field(targetType = FieldType.OBJECT_ID) private String farmerId;
    @Field(targetType = FieldType.OBJECT_ID) private String pressId;
    private double grossWeightKg;
    private double tareKg;
    private double netWeightKg;
    private Quality quality;
    private Instant receivedAt;
    @Field(targetType = FieldType.OBJECT_ID) private String recordedBy;
    private DataOrigin dataOrigin;
}
