package isims.oliveconnect.entity;

import isims.oliveconnect.entity.enums.AlertSeverity;
import isims.oliveconnect.entity.enums.AlertStatus;
import isims.oliveconnect.entity.enums.AlertType;
import isims.oliveconnect.entity.enums.DataOrigin;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.bson.types.ObjectId;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.geo.GeoJsonPoint;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "alerts")
public class Alert {

    @Id
    private ObjectId id;
    private String code;
    private ObjectId farmerId;
    private ObjectId orchardId;
    private AlertType type;
    private AlertSeverity severity;
    private AlertStatus status = AlertStatus.OPEN;
    private String description;
    private GeoJsonPoint location;
    private ObjectId createdBy;
    private ObjectId handledBy;
    private List<StatusChange> statusHistory = new ArrayList<>();
    private DataOrigin dataOrigin = DataOrigin.USER_ENTRY;
    private Instant createdAt;
    private Instant updatedAt;

    public ObjectId getId() { return id; }
    public void setId(ObjectId id) { this.id = id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public ObjectId getFarmerId() { return farmerId; }
    public void setFarmerId(ObjectId farmerId) { this.farmerId = farmerId; }
    public ObjectId getOrchardId() { return orchardId; }
    public void setOrchardId(ObjectId orchardId) { this.orchardId = orchardId; }
    public AlertType getType() { return type; }
    public void setType(AlertType type) { this.type = type; }
    public AlertSeverity getSeverity() { return severity; }
    public void setSeverity(AlertSeverity severity) { this.severity = severity; }
    public AlertStatus getStatus() { return status; }
    public void setStatus(AlertStatus status) { this.status = status; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public GeoJsonPoint getLocation() { return location; }
    public void setLocation(GeoJsonPoint location) { this.location = location; }
    public ObjectId getCreatedBy() { return createdBy; }
    public void setCreatedBy(ObjectId createdBy) { this.createdBy = createdBy; }
    public ObjectId getHandledBy() { return handledBy; }
    public void setHandledBy(ObjectId handledBy) { this.handledBy = handledBy; }
    public List<StatusChange> getStatusHistory() { return statusHistory; }
    public void setStatusHistory(List<StatusChange> statusHistory) { this.statusHistory = statusHistory; }
    public DataOrigin getDataOrigin() { return dataOrigin; }
    public void setDataOrigin(DataOrigin dataOrigin) { this.dataOrigin = dataOrigin; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

    public static class StatusChange {
        private AlertStatus status;
        private Instant at;
        private ObjectId by;
        private String comment;

        public AlertStatus getStatus() { return status; }
        public void setStatus(AlertStatus status) { this.status = status; }
        public Instant getAt() { return at; }
        public void setAt(Instant at) { this.at = at; }
        public ObjectId getBy() { return by; }
        public void setBy(ObjectId by) { this.by = by; }
        public String getComment() { return comment; }
        public void setComment(String comment) { this.comment = comment; }
    }
}
