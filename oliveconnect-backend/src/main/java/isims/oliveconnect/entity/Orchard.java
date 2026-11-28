package isims.oliveconnect.entity;

import isims.oliveconnect.entity.enums.DataOrigin;
import isims.oliveconnect.entity.enums.IrrigationType;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.bson.types.ObjectId;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.geo.GeoJsonPoint;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "orchards")
public class Orchard {

    @Id
    private ObjectId id;
    private String code;
    private ObjectId farmerId;
    private String name;
    private String delegation;
    private GeoJsonPoint location;
    private double totalAreaHa;
    private int treeCount;
    private List<Parcel> parcels = new ArrayList<>();
    private Integer maturityLevel;
    private DataOrigin dataOrigin = DataOrigin.USER_ENTRY;
    private Instant createdAt;
    private Instant updatedAt;

    public ObjectId getId() { return id; }
    public void setId(ObjectId id) { this.id = id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public ObjectId getFarmerId() { return farmerId; }
    public void setFarmerId(ObjectId farmerId) { this.farmerId = farmerId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDelegation() { return delegation; }
    public void setDelegation(String delegation) { this.delegation = delegation; }
    public GeoJsonPoint getLocation() { return location; }
    public void setLocation(GeoJsonPoint location) { this.location = location; }
    public double getTotalAreaHa() { return totalAreaHa; }
    public void setTotalAreaHa(double totalAreaHa) { this.totalAreaHa = totalAreaHa; }
    public int getTreeCount() { return treeCount; }
    public void setTreeCount(int treeCount) { this.treeCount = treeCount; }
    public List<Parcel> getParcels() { return parcels; }
    public void setParcels(List<Parcel> parcels) { this.parcels = parcels; }
    public Integer getMaturityLevel() { return maturityLevel; }
    public void setMaturityLevel(Integer maturityLevel) { this.maturityLevel = maturityLevel; }
    public DataOrigin getDataOrigin() { return dataOrigin; }
    public void setDataOrigin(DataOrigin dataOrigin) { this.dataOrigin = dataOrigin; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

    public static class Parcel {
        private String parcelCode;
        private double areaHa;
        private int treeCount;
        private ObjectId varietyId;
        private int plantationYear;
        private IrrigationType irrigation;

        public String getParcelCode() { return parcelCode; }
        public void setParcelCode(String parcelCode) { this.parcelCode = parcelCode; }
        public double getAreaHa() { return areaHa; }
        public void setAreaHa(double areaHa) { this.areaHa = areaHa; }
        public int getTreeCount() { return treeCount; }
        public void setTreeCount(int treeCount) { this.treeCount = treeCount; }
        public ObjectId getVarietyId() { return varietyId; }
        public void setVarietyId(ObjectId varietyId) { this.varietyId = varietyId; }
        public int getPlantationYear() { return plantationYear; }
        public void setPlantationYear(int plantationYear) { this.plantationYear = plantationYear; }
        public IrrigationType getIrrigation() { return irrigation; }
        public void setIrrigation(IrrigationType irrigation) { this.irrigation = irrigation; }
    }
}
