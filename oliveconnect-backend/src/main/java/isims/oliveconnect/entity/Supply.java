package isims.oliveconnect.entity;

import isims.oliveconnect.entity.enums.DataOrigin;
import isims.oliveconnect.entity.enums.MovementType;
import isims.oliveconnect.entity.enums.SupplyItem;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Stock d'une fourniture (collection supplies) avec ses derniers mouvements (100 au maximum). */
@Document("supplies")
@Getter
@Setter
@NoArgsConstructor
public class Supply {

    @Id
    private String id;
    private String code;
    private SupplyItem item;
    private String label;
    private String unit;
    private int quantityInStock;
    private int minimumStock;
    private List<Movement> movements = new ArrayList<>();
    private Instant updatedAt;

    @Version
    private Long version;

    private DataOrigin dataOrigin;

    /** Approvisionnement (IN) ou sortie pour une tournée (OUT). */
    @Getter
    @Setter
    @NoArgsConstructor
    public static class Movement {
        private MovementType type;
        private int quantity;
        private Instant at;
        private String supplier;

        @Field(targetType = FieldType.OBJECT_ID)
        private String tourId;

        @Field(targetType = FieldType.OBJECT_ID)
        private String by;
    }
}
