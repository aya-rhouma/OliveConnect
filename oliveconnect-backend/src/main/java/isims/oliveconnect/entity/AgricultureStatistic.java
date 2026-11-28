package isims.oliveconnect.entity;

import isims.oliveconnect.entity.enums.DataOrigin;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/** Indicateur agricole associé à un territoire et à une année. */
@Data @NoArgsConstructor @AllArgsConstructor
@Document(collection = "agricultureStatistics")
public class AgricultureStatistic {
    @Id private String id;
    private String territory;
    private String territoryLevel;
    private String indicator;
    private int year;
    private double value;
    private String unit;
    private String source;
    private String sourceDataset;
    private Instant importedAt;
    private DataOrigin dataOrigin;
}
