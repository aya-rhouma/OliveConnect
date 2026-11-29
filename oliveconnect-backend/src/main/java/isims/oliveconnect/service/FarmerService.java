package isims.oliveconnect.service;

import isims.oliveconnect.config.CodeConvention;
import isims.oliveconnect.dto.FarmerDto;
import isims.oliveconnect.dto.FarmerRequestDto;
import isims.oliveconnect.entity.Farmer;
import isims.oliveconnect.entity.enums.DataOrigin;
import isims.oliveconnect.entity.enums.FarmerStatus;
import isims.oliveconnect.exception.BusinessRuleException;
import isims.oliveconnect.exception.DuplicateResourceException;
import isims.oliveconnect.exception.ResourceNotFoundException;
import isims.oliveconnect.repository.AlertRepository;
import isims.oliveconnect.repository.FarmerRepository;
import isims.oliveconnect.repository.OrchardRepository;
import isims.oliveconnect.repository.UserRepository;
import isims.oliveconnect.security.FarmerAccess;
import org.bson.types.ObjectId;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Agriculteurs (T24). Un agriculteur (rôle FARMER) ne voit que sa propre fiche ; le personnel voit tout.
 * Les références acceptent le code métier (FARM-123456) ou l'_id hexadécimal.
 */
@Service
public class FarmerService {

    private final FarmerRepository farmers;
    private final OrchardRepository orchards;
    private final AlertRepository alerts;
    private final UserRepository users;
    private final FarmerAccess access;

    public FarmerService(FarmerRepository farmers, OrchardRepository orchards, AlertRepository alerts,
                         UserRepository users, FarmerAccess access) {
        this.farmers = farmers;
        this.orchards = orchards;
        this.alerts = alerts;
        this.users = users;
        this.access = access;
    }

    public List<FarmerDto> list() {
        ObjectId only = access.restrictedFarmerId();
        if (only != null) {
            return farmers.findById(only).map(f -> List.of(Lot1Mapper.farmerDto(f))).orElse(List.of());
        }
        return farmers.findAll(Sort.by("lastName", "firstName")).stream().map(Lot1Mapper::farmerDto).toList();
    }

    public FarmerDto get(String ref) {
        return Lot1Mapper.farmerDto(find(ref));
    }

    public FarmerDto create(FarmerRequestDto request) {
        Farmer farmer = new Farmer();
        apply(farmer, request);
        farmer.setStatus(request.status() == null ? FarmerStatus.ACTIVE : request.status());
        Instant now = Lot1Support.now();
        farmer.setCreatedAt(now);
        farmer.setUpdatedAt(now);
        farmer.setDataOrigin(DataOrigin.USER_ENTRY);
        return Lot1Mapper.farmerDto(insert(farmer));
    }

    public FarmerDto update(String ref, FarmerRequestDto request) {
        Farmer farmer = findRaw(ref);
        apply(farmer, request);
        if (request.status() != null) {
            farmer.setStatus(request.status());
        }
        farmer.setUpdatedAt(Lot1Support.now());
        return Lot1Mapper.farmerDto(farmers.save(farmer));
    }

    public void delete(String ref) {
        Farmer farmer = findRaw(ref);
        if (orchards.existsByFarmerId(farmer.getId()) || alerts.existsByFarmerId(farmer.getId())
                || users.existsByFarmerId(farmer.getId())) {
            throw new BusinessRuleException("Cet agriculteur a des vergers, des alertes ou un compte : "
                    + "suppression refusée, passez son statut à INACTIVE");
        }
        farmers.delete(farmer);
    }

    /** Agriculteur visible par l'utilisateur courant ; 404 sinon (même réponse si c'est celui d'un autre). */
    Farmer find(String ref) {
        Farmer farmer = findRaw(ref);
        ObjectId only = access.restrictedFarmerId();
        if (only != null && !only.equals(farmer.getId())) {
            throw new ResourceNotFoundException(ref);
        }
        return farmer;
    }

    /** Sans restriction par rôle : à réserver aux opérations du personnel. */
    Farmer findRaw(String ref) {
        Optional<Farmer> found = Lot1Support.isId(ref)
                ? farmers.findById(new ObjectId(ref))
                : farmers.findByCode(ref);
        return found.orElseThrow(() -> new ResourceNotFoundException(ref));
    }

    private void apply(Farmer farmer, FarmerRequestDto request) {
        farmer.setFirstName(request.firstName().trim());
        farmer.setLastName(request.lastName().trim());
        farmer.setPhone(request.phone().trim());
        Farmer.Address address = new Farmer.Address();
        address.setGovernorate(request.address().governorate().trim());
        address.setDelegation(request.address().delegation().trim());
        String village = request.address().village();
        address.setVillage(village == null || village.isBlank() ? null : village.trim());
        farmer.setAddress(address);
    }

    private Farmer insert(Farmer farmer) {
        for (int attempt = 0; attempt < Lot1Support.CODE_ATTEMPTS; attempt++) {
            farmer.setCode(Lot1Support.newCode(CodeConvention.FARMER));
            try {
                return farmers.insert(farmer);
            } catch (DuplicateKeyException e) {
                // collision de code : on retente avec un nouveau code
            }
        }
        throw new DuplicateResourceException("Impossible de générer un code d'agriculteur unique, réessayez");
    }
}
