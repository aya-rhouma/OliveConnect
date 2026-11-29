package isims.oliveconnect.entity;

import isims.oliveconnect.entity.enums.DataOrigin;
import isims.oliveconnect.entity.enums.VarietyUsage;
import java.time.Instant;
import org.bson.types.ObjectId;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "varieties")
public class Variety {

    @Id
    private ObjectId id;
    private String code;
    private String name;
    private VarietyUsage usage;
    private OilContentRange oilContentPercent;
    private HarvestPeriod harvestPeriod;
    private String description;
    private DataOrigin dataOrigin = DataOrigin.USER_ENTRY;
    private Instant createdAt;
    private Instant updatedAt;

    public ObjectId getId() { return id; }
    public void setId(ObjectId id) { this.id = id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public VarietyUsage getUsage() { return usage; }
    public void setUsage(VarietyUsage usage) { this.usage = usage; }
    public OilContentRange getOilContentPercent() { return oilContentPercent; }
    public void setOilContentPercent(OilContentRange oilContentPercent) { this.oilContentPercent = oilContentPercent; }
    public HarvestPeriod getHarvestPeriod() { return harvestPeriod; }
    public void setHarvestPeriod(HarvestPeriod harvestPeriod) { this.harvestPeriod = harvestPeriod; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public DataOrigin getDataOrigin() { return dataOrigin; }
    public void setDataOrigin(DataOrigin dataOrigin) { this.dataOrigin = dataOrigin; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

    public static class OilContentRange {
        private double min;
        private double max;

        public double getMin() { return min; }
        public void setMin(double min) { this.min = min; }
        public double getMax() { return max; }
        public void setMax(double max) { this.max = max; }
    }

    public static class HarvestPeriod {
        private int startMonth;
        private int endMonth;

        public int getStartMonth() { return startMonth; }
        public void setStartMonth(int startMonth) { this.startMonth = startMonth; }
        public int getEndMonth() { return endMonth; }
        public void setEndMonth(int endMonth) { this.endMonth = endMonth; }
    }
}
