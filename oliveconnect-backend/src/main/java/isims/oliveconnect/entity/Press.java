package isims.oliveconnect.entity;

import isims.oliveconnect.entity.enums.DataOrigin;
import isims.oliveconnect.entity.enums.PressStatus;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.List;

/** Entité MongoDB représentant un pressoir. */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "presses")
public class Press {
    @Id private String id;
    private String code;
    private String name;
    private Location location;
    private double capacityKg;
    private double availableCapacityKg;
    private PressStatus status;
    private OpeningHours openingHours;
    private Instant updatedAt;
    private DataOrigin dataOrigin;

    @Data @NoArgsConstructor @AllArgsConstructor
    public static class Location {
        private String type = "Point";
        /** Ordre GeoJSON : longitude, latitude. */
        private List<Double> coordinates;
    }

    @Data @NoArgsConstructor @AllArgsConstructor
    public static class OpeningHours {
        private String openAt;
        private String closeAt;
    }
}
