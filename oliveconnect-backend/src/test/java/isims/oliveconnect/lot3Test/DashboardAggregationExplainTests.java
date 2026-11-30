package isims.oliveconnect.lot3Test;

import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Vérifie que les pipelines du tableau de bord sont explicables par MongoDB (T63). */
@SpringBootTest
class DashboardAggregationExplainTests {
    private static final List<DashboardAggregation> DASHBOARD_AGGREGATIONS = List.of(
            new DashboardAggregation("harvestRequests", "estimatedQuantityKg"),
            new DashboardAggregation("tours", null),
            new DashboardAggregation("weighings", "netWeightKg"),
            new DashboardAggregation("alerts", null));

    @Autowired
    MongoTemplate mongo;

    @Test
    void explainExposeLePlanEtLesStatistiquesDesAgregationsDuTableauDeBord() {
        for (DashboardAggregation aggregation : DASHBOARD_AGGREGATIONS) {
            Document explain = mongo.executeCommand(new Document("explain",
                    new Document("aggregate", aggregation.collection())
                            .append("pipeline", aggregation.pipeline())
                            .append("cursor", new Document()))
                    .append("verbosity", "executionStats"));

            assertThat(explain.get("queryPlanner"))
                    .as("plan MongoDB de l'agrégation %s", aggregation.collection())
                    .isNotNull();
            assertThat(explain.get("executionStats"))
                    .as("statistiques d'exécution de l'agrégation %s", aggregation.collection())
                    .isNotNull();
        }
    }

    private record DashboardAggregation(String collection, String sumField) {
        private List<Document> pipeline() {
            Document group = new Document("_id", "$status").append("count", new Document("$sum", 1));
            if (sumField != null) group.append("sum", new Document("$sum", "$" + sumField));
            return List.of(new Document("$group", group));
        }
    }
}
