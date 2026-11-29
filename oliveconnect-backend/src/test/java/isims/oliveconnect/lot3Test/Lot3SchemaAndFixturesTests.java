package isims.oliveconnect.lot3Test;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Contrats du script Mongo T09 et jeux de démonstration T12. */
class Lot3SchemaAndFixturesTests {
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void scriptMongoDeclareLesValidationsEtIndexDuLot3() throws IOException {
        String script = Files.readString(repoFile("db/init-lot3.js"));
        for (String collection : List.of("presses", "weighings", "weatherObservations",
                "agricultureStatistics", "importJobs", "operationHistory")) {
            assertTrue(script.contains("ensure(\"" + collection + "\""),
                    "collection manquante dans init-lot3.js : " + collection);
        }
        assertTrue(script.contains("validationLevel: \"strict\""));
        assertTrue(script.contains("validationAction: \"error\""));
        assertTrue(script.contains("createIndex({ code: 1 }, { unique: true })"));
        assertTrue(script.contains("createIndex({ location: \"2dsphere\" })"));
        assertTrue(script.contains("availableCapacityKg"));
        assertTrue(script.contains("$expr"));
        assertTrue(script.contains("humidityPct"));
        assertTrue(script.contains("sourceDataset"));
    }

    @Test
    void fixtureDesPressoirsEtFluxSimuleSontLisiblesEtCoherents() throws IOException {
        JsonNode presses = mapper.readTree(Files.readString(repoFile("db/seed/presses.json")));
        JsonNode feed = mapper.readTree(Files.readString(repoFile("db/seed/press-capacity-feed.json")));

        assertEquals(5, presses.size());
        List<String> pressCodes = new ArrayList<>();
        for (JsonNode press : presses) {
            String code = press.path("code").asString();
            pressCodes.add(code);
            assertTrue(code.matches("PRESS-\\d{3,6}"));
            assertTrue(press.path("capacityKg").asDouble() > 0);
            assertTrue(press.path("availableCapacityKg").asDouble() >= 0);
            assertTrue(press.path("availableCapacityKg").asDouble() <= press.path("capacityKg").asDouble());
        }
        assertEquals(5, feed.path("items").size());
        assertTrue(pressCodes.contains(feed.path("items").get(0).path("pressCode").asString()));
        assertEquals("PRESS-999", feed.path("items").get(4).path("pressCode").asString(),
                "le flux garde son cas de référence inconnue pour la démo");
        assertEquals("PRESS-CAPACITY-SIM", feed.path("feedId").asString());
    }

    @Test
    void autresFixturesDeDemoLot3SontPresente() throws IOException {
        for (String fixture : List.of("weighings.json", "weather-observations.json",
                "agriculture-statistics.json", "import-jobs.json", "operation-history.json")) {
            assertTrue(Files.exists(repoFile("db/seed/" + fixture)), "fixture manquante : " + fixture);
            assertFalse(Files.readString(repoFile("db/seed/" + fixture)).isBlank());
        }
    }

    private Path repoFile(String relativePath) {
        Path directory = Path.of("").toAbsolutePath();
        for (int i = 0; i < 5 && directory != null; i++, directory = directory.getParent()) {
            Path candidate = directory.resolve(relativePath).normalize();
            if (Files.exists(candidate)) return candidate;
        }
        throw new IllegalStateException("Fichier du dépôt introuvable : " + relativePath);
    }
}
