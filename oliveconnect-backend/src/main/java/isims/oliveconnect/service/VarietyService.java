package isims.oliveconnect.service;

import isims.oliveconnect.dto.VarietyDto;
import isims.oliveconnect.dto.VarietyRequestDto;
import isims.oliveconnect.entity.Variety;
import isims.oliveconnect.entity.enums.DataOrigin;
import isims.oliveconnect.exception.BadRequestException;
import isims.oliveconnect.exception.BusinessRuleException;
import isims.oliveconnect.exception.DuplicateResourceException;
import isims.oliveconnect.exception.ResourceNotFoundException;
import isims.oliveconnect.repository.OrchardRepository;
import isims.oliveconnect.repository.VarietyRepository;
import org.bson.types.ObjectId;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Variétés d'olives (T30). Lecture pour tous les comptes, écriture réservée à l'administrateur. */
@Service
public class VarietyService {

    private final VarietyRepository varieties;
    private final OrchardRepository orchards;

    public VarietyService(VarietyRepository varieties, OrchardRepository orchards) {
        this.varieties = varieties;
        this.orchards = orchards;
    }

    public List<VarietyDto> list() {
        return varieties.findAll(Sort.by("name")).stream().map(Lot1Mapper::varietyDto).toList();
    }

    public VarietyDto get(String ref) {
        return Lot1Mapper.varietyDto(find(ref));
    }

    public VarietyDto create(VarietyRequestDto request) {
        String name = request.name().trim();
        if (varieties.existsByNameIgnoreCase(name)) {
            throw new DuplicateResourceException("Une variété nommée « " + name + " » existe déjà");
        }
        Variety variety = new Variety();
        apply(variety, request, name);
        Instant now = Lot1Support.now();
        variety.setCreatedAt(now);
        variety.setUpdatedAt(now);
        variety.setDataOrigin(DataOrigin.USER_ENTRY);
        return Lot1Mapper.varietyDto(insert(variety));
    }

    public VarietyDto update(String ref, VarietyRequestDto request) {
        Variety variety = find(ref);
        String name = request.name().trim();
        varieties.findByNameIgnoreCase(name)
                .filter(other -> !other.getId().equals(variety.getId()))
                .ifPresent(other -> {
                    throw new DuplicateResourceException("Une variété nommée « " + name + " » existe déjà");
                });
        apply(variety, request, name);
        variety.setUpdatedAt(Lot1Support.now());
        return Lot1Mapper.varietyDto(varieties.save(variety));
    }

    public void delete(String ref) {
        Variety variety = find(ref);
        if (orchards.existsByParcels_VarietyId(variety.getId())) {
            throw new BusinessRuleException("Cette variété est utilisée par des parcelles : suppression refusée");
        }
        varieties.delete(variety);
    }

    Variety find(String ref) {
        Optional<Variety> found = Lot1Support.isId(ref)
                ? varieties.findById(new ObjectId(ref))
                : varieties.findByCode(ref);
        return found.orElseThrow(() -> new ResourceNotFoundException(ref));
    }

    private void apply(Variety variety, VarietyRequestDto request, String name) {
        variety.setName(name);
        variety.setUsage(request.usage());
        if (request.oilContentPercent() == null) {
            variety.setOilContentPercent(null);
        } else {
            double min = request.oilContentPercent().min();
            double max = request.oilContentPercent().max();
            if (min > max) {
                throw new BadRequestException("La teneur en huile minimale dépasse la teneur maximale");
            }
            Variety.OilContentRange range = new Variety.OilContentRange();
            range.setMin(min);
            range.setMax(max);
            variety.setOilContentPercent(range);
        }
        if (request.harvestPeriod() == null) {
            variety.setHarvestPeriod(null);
        } else {
            Variety.HarvestPeriod period = new Variety.HarvestPeriod();
            period.setStartMonth(request.harvestPeriod().startMonth());
            period.setEndMonth(request.harvestPeriod().endMonth());
            variety.setHarvestPeriod(period);
        }
        String description = request.description();
        variety.setDescription(description == null || description.isBlank() ? null : description.trim());
    }

    private Variety insert(Variety variety) {
        for (int attempt = 0; attempt < Lot1Support.CODE_ATTEMPTS; attempt++) {
            variety.setCode(Lot1Support.newCode(Lot1Support.VARIETY));
            try {
                return varieties.insert(variety);
            } catch (DuplicateKeyException e) {
                // collision de code (ou de nom créé en parallèle) : on retente
            }
        }
        throw new DuplicateResourceException("Impossible de créer la variété (code ou nom déjà utilisé), réessayez");
    }
}
