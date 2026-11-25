package isims.oliveconnect.entity;

import isims.oliveconnect.entity.enums.DataOrigin;
import isims.oliveconnect.entity.enums.ResourceStatus;
import isims.oliveconnect.entity.enums.ResourceType;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/**
 * Ressource humaine ou matérielle (collection resources). @Version fait échouer la seconde
 * de deux affectations concurrentes au lieu de laisser une double réservation passer.
 */
@Document("resources")
@Getter
@Setter
@NoArgsConstructor
public class Resource {

    @Id
    private String id;
    private String code;
    private ResourceType type;
    private String name;
    private ResourceStatus status;
    private Double capacityKg;
    private String phone;
    private String notes;
    private Instant updatedAt;

    @Version
    private Long version;

    private DataOrigin dataOrigin;
}
