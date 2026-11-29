package isims.oliveconnect.service;

import isims.oliveconnect.dto.DashboardIndicatorsDto;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationResults;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

/** Calcule les indicateurs du tableau de bord côté MongoDB. */
@Service
public class DashboardService {
    private final MongoTemplate mongoTemplate;

    public DashboardService(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    public DashboardIndicatorsDto indicators() {
        Map<String, StatusTotals> requests = totalsByStatus("harvestRequests", "estimatedQuantityKg");
        Map<String, StatusTotals> tours = totalsByStatus("tours", null);
        Document weighingTotals = aggregateTotals("weighings", "netWeightKg");
        Map<String, StatusTotals> alerts = totalsByStatus("alerts", null);

        long requestCount = totalCount(requests);
        long tourCount = totalCount(tours);
        return new DashboardIndicatorsDto(requestCount,
                count(requests, "DECLARED") + count(requests, "VALIDATED"), count(requests, "COMPLETED"),
                totalSum(requests), tourCount, count(tours, "IN_PROGRESS"), count(tours, "COMPLETED"),
                number(weighingTotals, "count").longValue(), number(weighingTotals, "netWeightKg").doubleValue(),
                count(alerts, "OPEN"));
    }

    private Map<String, StatusTotals> totalsByStatus(String collection, String sumField) {
        var group = Aggregation.group("status").count().as("count");
        if (sumField != null) group = group.sum(sumField).as("sum");
        Aggregation aggregation = Aggregation.newAggregation(group);
        AggregationResults<Document> results = mongoTemplate.aggregate(aggregation, collection, Document.class);
        Map<String, StatusTotals> totals = new HashMap<>();
        for (Document row : results.getMappedResults()) {
            Object status = row.get("_id");
            if (status != null) totals.put(status.toString(), new StatusTotals(
                    number(row, "count").longValue(), number(row, "sum").doubleValue()));
        }
        return totals;
    }

    private Document aggregateTotals(String collection, String sumField) {
        Aggregation aggregation = Aggregation.newAggregation(
                Aggregation.group().count().as("count").sum(sumField).as(sumField));
        Document result = mongoTemplate.aggregate(aggregation, collection, Document.class).getUniqueMappedResult();
        return result == null ? new Document("count", 0L).append(sumField, 0D) : result;
    }

    private static long count(Map<String, StatusTotals> totals, String status) {
        return totals.getOrDefault(status, StatusTotals.ZERO).count;
    }

    private static long totalCount(Map<String, StatusTotals> totals) {
        return totals.values().stream().mapToLong(StatusTotals::count).sum();
    }

    private static double totalSum(Map<String, StatusTotals> totals) {
        return totals.values().stream().mapToDouble(StatusTotals::sum).sum();
    }

    private static Number number(Document document, String field) {
        Number value = document.get(field, Number.class);
        return value == null ? 0 : value;
    }

    private record StatusTotals(long count, double sum) {
        private static final StatusTotals ZERO = new StatusTotals(0, 0);
    }
}
