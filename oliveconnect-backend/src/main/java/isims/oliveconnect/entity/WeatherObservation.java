package isims.oliveconnect.entity;

import isims.oliveconnect.entity.enums.DataOrigin;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/** Observation météo importée ou saisie. */
@Data @NoArgsConstructor @AllArgsConstructor
@Document(collection = "weatherObservations")
public class WeatherObservation {
    @Id private String id;
    private String locationId;
    private Instant date;
    private String source;
    private Double t2mC;
    private Double t2mMaxC;
    private Double t2mMinC;
    private Double precipitationMm;
    private Double humidityPct;
    private Double windSpeedMs;
    private double requestLat;
    private double requestLon;
    private Instant importedAt;
    private DataOrigin dataOrigin;
}
