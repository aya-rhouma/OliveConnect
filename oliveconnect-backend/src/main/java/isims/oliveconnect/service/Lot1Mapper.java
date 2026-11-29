package isims.oliveconnect.service;

import isims.oliveconnect.dto.AddressDto;
import isims.oliveconnect.dto.AlertDto;
import isims.oliveconnect.dto.FarmerDto;
import isims.oliveconnect.dto.GeoPointDto;
import isims.oliveconnect.dto.HarvestPeriodDto;
import isims.oliveconnect.dto.OilContentRangeDto;
import isims.oliveconnect.dto.OrchardDto;
import isims.oliveconnect.dto.ParcelDto;
import isims.oliveconnect.dto.StatusChangeDto;
import isims.oliveconnect.dto.VarietyDto;
import isims.oliveconnect.entity.Alert;
import isims.oliveconnect.entity.Farmer;
import isims.oliveconnect.entity.Orchard;
import isims.oliveconnect.entity.Variety;
import org.springframework.data.mongodb.core.geo.GeoJsonPoint;

import java.util.List;

import static isims.oliveconnect.service.Lot1Support.hex;

/** Conversions entité -> DTO du lot 1 (les identifiants sortent en texte hexadécimal). */
public final class Lot1Mapper {

    private Lot1Mapper() {
    }

    public static GeoPointDto pointDto(GeoJsonPoint p) {
        return p == null ? null : new GeoPointDto(p.getX(), p.getY());
    }

    /** GeoJSON : [longitude, latitude]. */
    public static GeoJsonPoint toPoint(GeoPointDto g) {
        return new GeoJsonPoint(g.longitude(), g.latitude());
    }

    public static AddressDto addressDto(Farmer.Address a) {
        return a == null ? null : new AddressDto(a.getGovernorate(), a.getDelegation(), a.getVillage());
    }

    public static FarmerDto farmerDto(Farmer f) {
        return new FarmerDto(hex(f.getId()), f.getCode(), f.getFirstName(), f.getLastName(), f.getPhone(),
                addressDto(f.getAddress()), f.getStatus(), f.getDataOrigin(), f.getCreatedAt(), f.getUpdatedAt());
    }

    public static VarietyDto varietyDto(Variety v) {
        OilContentRangeDto oil = v.getOilContentPercent() == null ? null
                : new OilContentRangeDto(v.getOilContentPercent().getMin(), v.getOilContentPercent().getMax());
        HarvestPeriodDto period = v.getHarvestPeriod() == null ? null
                : new HarvestPeriodDto(v.getHarvestPeriod().getStartMonth(), v.getHarvestPeriod().getEndMonth());
        return new VarietyDto(hex(v.getId()), v.getCode(), v.getName(), v.getUsage(), oil, period,
                v.getDescription(), v.getDataOrigin(), v.getCreatedAt(), v.getUpdatedAt());
    }

    public static ParcelDto parcelDto(Orchard.Parcel p) {
        return new ParcelDto(p.getParcelCode(), p.getAreaHa(), p.getTreeCount(), hex(p.getVarietyId()),
                p.getPlantationYear(), p.getIrrigation());
    }

    public static OrchardDto orchardDto(Orchard o) {
        List<ParcelDto> parcels = o.getParcels().stream().map(Lot1Mapper::parcelDto).toList();
        return new OrchardDto(hex(o.getId()), o.getCode(), hex(o.getFarmerId()), o.getName(), o.getDelegation(),
                pointDto(o.getLocation()), o.getTotalAreaHa(), o.getTreeCount(), parcels, o.getMaturityLevel(),
                o.getDataOrigin(), o.getCreatedAt(), o.getUpdatedAt());
    }

    public static StatusChangeDto statusChangeDto(Alert.StatusChange s) {
        return new StatusChangeDto(s.getStatus(), s.getAt(), hex(s.getBy()), s.getComment());
    }

    public static AlertDto alertDto(Alert a) {
        List<StatusChangeDto> history = a.getStatusHistory() == null ? List.of()
                : a.getStatusHistory().stream().map(Lot1Mapper::statusChangeDto).toList();
        return new AlertDto(hex(a.getId()), a.getCode(), hex(a.getFarmerId()), hex(a.getOrchardId()), a.getType(),
                a.getSeverity(), a.getStatus(), a.getDescription(), pointDto(a.getLocation()),
                hex(a.getCreatedBy()), hex(a.getHandledBy()), history, a.getDataOrigin(),
                a.getCreatedAt(), a.getUpdatedAt());
    }
}
