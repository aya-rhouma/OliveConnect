package isims.oliveconnect.entity;

import isims.oliveconnect.entity.enums.DataOrigin;
import isims.oliveconnect.entity.enums.FarmerStatus;
import java.time.Instant;
import org.bson.types.ObjectId;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "farmers")
public class Farmer {

    @Id
    private ObjectId id;
    private String code;
    private String firstName;
    private String lastName;
    private String phone;
    private Address address;
    private FarmerStatus status = FarmerStatus.ACTIVE;
    private DataOrigin dataOrigin = DataOrigin.USER_ENTRY;
    private Instant createdAt;
    private Instant updatedAt;

    public ObjectId getId() { return id; }
    public void setId(ObjectId id) { this.id = id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getFirstName() { return firstName; }
    public void setFirstName(String firstName) { this.firstName = firstName; }
    public String getLastName() { return lastName; }
    public void setLastName(String lastName) { this.lastName = lastName; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public Address getAddress() { return address; }
    public void setAddress(Address address) { this.address = address; }
    public FarmerStatus getStatus() { return status; }
    public void setStatus(FarmerStatus status) { this.status = status; }
    public DataOrigin getDataOrigin() { return dataOrigin; }
    public void setDataOrigin(DataOrigin dataOrigin) { this.dataOrigin = dataOrigin; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

    public static class Address {
        private String governorate;
        private String delegation;
        private String village;

        public String getGovernorate() { return governorate; }
        public void setGovernorate(String governorate) { this.governorate = governorate; }
        public String getDelegation() { return delegation; }
        public void setDelegation(String delegation) { this.delegation = delegation; }
        public String getVillage() { return village; }
        public void setVillage(String village) { this.village = village; }
    }
}
