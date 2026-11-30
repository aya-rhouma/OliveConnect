package isims.oliveconnect.service;

import isims.oliveconnect.dto.AgricultureStatisticDto;
import isims.oliveconnect.entity.AgricultureStatistic;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/** Lecture seule des statistiques agricoles importées (T54) ; l'écriture reste dans le cadre d'import du lot 3. */
@Service
public class AgricultureStatisticQueryService {

    private static final int MAX_ROWS = 2000;

    private final MongoTemplate mongo;

    public AgricultureStatisticQueryService(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    /** Statistiques triées par année croissante ; tous les filtres sont facultatifs. */
    public List<AgricultureStatisticDto> search(String indicator, String territory, Integer fromYear, Integer toYear) {
        Query query = new Query();
        if (indicator != null && !indicator.isBlank()) {
            query.addCriteria(Criteria.where("indicator").is(indicator));
        }
        if (territory != null && !territory.isBlank()) {
            query.addCriteria(Criteria.where("territory").is(territory));
        }
        if (fromYear != null || toYear != null) {
            Criteria years = Criteria.where("year");
            if (fromYear != null) {
                years = years.gte(fromYear);
            }
            if (toYear != null) {
                years = years.lte(toYear);
            }
            query.addCriteria(years);
        }
        query.with(Sort.by("year")).limit(MAX_ROWS);
        return mongo.find(query, AgricultureStatistic.class).stream().map(AgricultureStatisticQueryService::toDto).toList();
    }

    /** Valeurs proposées par les listes déroulantes de l'écran. */
    public Map<String, List<String>> filters() {
        return Map.of(
                "indicators", distinct("indicator"),
                "territories", distinct("territory"));
    }

    private List<String> distinct(String field) {
        return mongo.findDistinct(new Query(), field, AgricultureStatistic.class, String.class)
                .stream().filter(v -> v != null && !v.isBlank()).sorted().toList();
    }

    private static AgricultureStatisticDto toDto(AgricultureStatistic s) {
        return new AgricultureStatisticDto(s.getTerritory(), s.getTerritoryLevel(), s.getIndicator(), s.getYear(),
                s.getValue(), s.getUnit(), s.getSource(), s.getSourceDataset(), s.getImportedAt(), s.getDataOrigin());
    }
}
