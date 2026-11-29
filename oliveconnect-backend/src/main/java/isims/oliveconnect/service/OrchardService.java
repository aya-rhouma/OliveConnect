package isims.oliveconnect.service;

import isims.oliveconnect.config.CodeConvention;
import isims.oliveconnect.dto.OrchardDto;
import isims.oliveconnect.dto.OrchardRequestDto;
import isims.oliveconnect.dto.ParcelDto;
import isims.oliveconnect.entity.Orchard;
import isims.oliveconnect.entity.Variety;
import isims.oliveconnect.entity.enums.DataOrigin;
import isims.oliveconnect.exception.BadRequestException;
import isims.oliveconnect.exception.BusinessRuleException;
import isims.oliveconnect.exception.DuplicateResourceException;
import isims.oliveconnect.exception.ResourceNotFoundException;
import isims.oliveconnect.repository.AlertRepository;
import isims.oliveconnect.repository.OrchardRepository;
import isims.oliveconnect.repository.VarietyRepository;
import isims.oliveconnect.security.FarmerAccess;
import org.bson.types.ObjectId;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Sort;
import org.springframework.data.geo.Distance;
import org.springframework.data.geo.Metrics;
import org.springframework.data.geo.Point;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Vergers (T27) : CRUD, recherche de proximité et couche GeoJSON de la carte.
 * Un agriculteur ne voit et ne modifie que ses vergers. La surface et le nombre d'arbres du verger
 * sont calculés à partir des parcelles. Le propriétaire d'un verger ne peut pas être modifié
 * (farmerId est recopié dans les alertes et dans les données des autres lots).
 */
@Service
public class OrchardService {

    private static final double MAX_RADIUS_KM = 100;

    private final OrchardRepository orchards;
    private final VarietyRepository varieties;
    private final AlertRepository alerts;
    private final FarmerService farmers;
    private final FarmerAccess access;

    public OrchardService(OrchardRepository orchards, VarietyRepository varieties, AlertRepository alerts,
                          FarmerService farmers, FarmerAccess access) {
        this.orchards = orchards;
        this.varieties = varieties;
        this.alerts = alerts;
        this.farmers = farmers;
        this.access = access;
    }

    // ------------------------------------------------------------------ lecture

    /** farmerRef (optionnel) : filtre du personnel sur un agriculteur ; ignoré pour un agriculteur. */
    public List<OrchardDto> list(String farmerRef) {
        ObjectId only = access.restrictedFarmerId();
        List<Orchard> result;
        if (only != null) {
            result = orchards.findByFarmerId(only);
        } else if (farmerRef != null && !farmerRef.isBlank()) {
            result = orchards.findByFarmerId(farmers.findRaw(farmerRef).getId());
        } else {
            result = orchards.findAll(Sort.by("code"));
        }
        return result.stream().map(Lot1Mapper::orchardDto).toList();
    }

    public OrchardDto get(String ref) {
        return Lot1Mapper.orchardDto(find(ref));
    }

    /** Vergers à moins de radiusKm kilomètres du point, du plus proche au plus éloigné. */
    public List<OrchardDto> nearby(double lat, double lng, double radiusKm) {
        if (lat < -90 || lat > 90 || lng < -180 || lng > 180) {
            throw new BadRequestException("Coordonnées invalides (lat entre -90 et 90, lng entre -180 et 180)");
        }
        if (radiusKm <= 0 || radiusKm > MAX_RADIUS_KM) {
            throw new BadRequestException("radiusKm doit être compris entre 0 (exclu) et " + (int) MAX_RADIUS_KM);
        }
        Point point = new Point(lng, lat);
        Distance distance = new Distance(radiusKm, Metrics.KILOMETERS);
        ObjectId only = access.restrictedFarmerId();
        List<Orchard> result = only == null
                ? orchards.findByLocationNear(point, distance)
                : orchards.findByFarmerIdAndLocationNear(only, point, distance);
        return result.stream().map(Lot1Mapper::orchardDto).toList();
    }

    /**
     * Couche GeoJSON (FeatureCollection) consommée par la carte interactive du lot 3.
     * Propriétés : id, code, name, farmerId, delegation, treeCount, totalAreaHa, maturityLevel, mainVariety.
     */
    public Map<String, Object> geoJson() {
        Map<ObjectId, String> varietyNames = new HashMap<>();
        for (Variety v : varieties.findAll()) {
            varietyNames.put(v.getId(), v.getName());
        }
        ObjectId only = access.restrictedFarmerId();
        List<Orchard> visible = only == null ? orchards.findAll(Sort.by("code")) : orchards.findByFarmerId(only);

        List<Map<String, Object>> features = new ArrayList<>();
        for (Orchard o : visible) {
            Map<String, Object> properties = new LinkedHashMap<>();
            properties.put("id", Lot1Support.hex(o.getId()));
            properties.put("code", o.getCode());
            properties.put("name", o.getName());
            properties.put("farmerId", Lot1Support.hex(o.getFarmerId()));
            properties.put("delegation", o.getDelegation());
            properties.put("treeCount", o.getTreeCount());
            properties.put("totalAreaHa", o.getTotalAreaHa());
            properties.put("maturityLevel", o.getMaturityLevel());
            properties.put("mainVariety", mainVariety(o, varietyNames));

            Map<String, Object> geometry = new LinkedHashMap<>();
            geometry.put("type", "Point");
            geometry.put("coordinates", List.of(o.getLocation().getX(), o.getLocation().getY()));

            Map<String, Object> feature = new LinkedHashMap<>();
            feature.put("type", "Feature");
            feature.put("geometry", geometry);
            feature.put("properties", properties);
            features.add(feature);
        }
        Map<String, Object> collection = new LinkedHashMap<>();
        collection.put("type", "FeatureCollection");
        collection.put("features", features);
        return collection;
    }

    // ------------------------------------------------------------------ écriture

    public OrchardDto create(OrchardRequestDto request) {
        Orchard orchard = new Orchard();
        orchard.setFarmerId(resolveOwner(request.farmerId()));
        applyContent(orchard, request);
        Instant now = Lot1Support.now();
        orchard.setCreatedAt(now);
        orchard.setUpdatedAt(now);
        orchard.setDataOrigin(DataOrigin.USER_ENTRY);
        return Lot1Mapper.orchardDto(insert(orchard));
    }

    public OrchardDto update(String ref, OrchardRequestDto request) {
        Orchard orchard = find(ref);
        if (request.farmerId() != null && !request.farmerId().isBlank() && !access.isFarmer()) {
            ObjectId requested = resolveFarmerForBody(request.farmerId());
            if (!requested.equals(orchard.getFarmerId())) {
                throw new BusinessRuleException("Le propriétaire d'un verger ne peut pas être modifié");
            }
        }
        applyContent(orchard, request);
        orchard.setUpdatedAt(Lot1Support.now());
        return Lot1Mapper.orchardDto(orchards.save(orchard));
    }

    public void delete(String ref) {
        Orchard orchard = find(ref);
        if (alerts.existsByOrchardId(orchard.getId())) {
            throw new BusinessRuleException("Ce verger a des alertes : suppression refusée");
        }
        orchards.delete(orchard);
    }

    // ------------------------------------------------------------------ interne

    /** Verger visible par l'utilisateur courant ; 404 sinon (même réponse si c'est celui d'un autre). */
    Orchard find(String ref) {
        Optional<Orchard> found = Lot1Support.isId(ref)
                ? orchards.findById(new ObjectId(ref))
                : orchards.findByCode(ref);
        Orchard orchard = found.orElseThrow(() -> new ResourceNotFoundException(ref));
        ObjectId only = access.restrictedFarmerId();
        if (only != null && !only.equals(orchard.getFarmerId())) {
            throw new ResourceNotFoundException(ref);
        }
        return orchard;
    }

    private ObjectId resolveOwner(String farmerRef) {
        ObjectId only = access.restrictedFarmerId();
        if (only != null) {
            return only; // agriculteur : toujours son propre verger, un farmerId saisi est ignoré
        }
        if (farmerRef == null || farmerRef.isBlank()) {
            throw new BadRequestException("farmerId est obligatoire pour créer un verger");
        }
        return resolveFarmerForBody(farmerRef);
    }

    private ObjectId resolveFarmerForBody(String farmerRef) {
        try {
            return farmers.findRaw(farmerRef).getId();
        } catch (ResourceNotFoundException e) {
            throw new BadRequestException("Agriculteur inconnu : " + farmerRef);
        }
    }

    private ObjectId resolveVariety(String ref) {
        Optional<Variety> found = Lot1Support.isId(ref)
                ? varieties.findById(new ObjectId(ref))
                : varieties.findByCode(ref);
        return found.orElseThrow(() -> new BadRequestException("Variété inconnue : " + ref)).getId();
    }

    private void applyContent(Orchard orchard, OrchardRequestDto request) {
        orchard.setName(request.name().trim());
        orchard.setDelegation(request.delegation().trim());
        orchard.setLocation(Lot1Mapper.toPoint(request.location()));
        orchard.setMaturityLevel(request.maturityLevel());

        List<Orchard.Parcel> parcels = new ArrayList<>();
        Set<String> parcelCodes = new HashSet<>();
        BigDecimal totalArea = BigDecimal.ZERO;
        int totalTrees = 0;
        for (ParcelDto dto : request.parcels()) {
            String parcelCode = dto.parcelCode().trim();
            if (!parcelCodes.add(parcelCode)) {
                throw new BadRequestException("Code de parcelle en double : " + parcelCode);
            }
            Orchard.Parcel parcel = new Orchard.Parcel();
            parcel.setParcelCode(parcelCode);
            parcel.setAreaHa(dto.areaHa());
            parcel.setTreeCount(dto.treeCount());
            parcel.setVarietyId(resolveVariety(dto.varietyId()));
            parcel.setPlantationYear(dto.plantationYear());
            parcel.setIrrigation(dto.irrigation());
            parcels.add(parcel);
            totalArea = totalArea.add(BigDecimal.valueOf(dto.areaHa()));
            totalTrees += dto.treeCount();
        }
        orchard.setParcels(parcels);
        orchard.setTotalAreaHa(totalArea.doubleValue());
        orchard.setTreeCount(totalTrees);
    }

    private String mainVariety(Orchard orchard, Map<ObjectId, String> names) {
        return orchard.getParcels().stream()
                .max(Comparator.comparingInt(Orchard.Parcel::getTreeCount))
                .map(p -> names.get(p.getVarietyId()))
                .orElse(null);
    }

    private Orchard insert(Orchard orchard) {
        for (int attempt = 0; attempt < Lot1Support.CODE_ATTEMPTS; attempt++) {
            orchard.setCode(Lot1Support.newCode(CodeConvention.ORCHARD));
            try {
                return orchards.insert(orchard);
            } catch (DuplicateKeyException e) {
                // collision de code : on retente avec un nouveau code
            }
        }
        throw new DuplicateResourceException("Impossible de générer un code de verger unique, réessayez");
    }
}
