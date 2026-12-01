package isims.oliveconnect.lot1Test;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** T59 : vergers (T27) : calcul des totaux, contrôle d'accès par farmerId, proximité, couche GeoJSON. */
@SpringBootTest
@AutoConfigureMockMvc
class Lot1OrchardApiTests extends Lot1ApiTestSupport {

    private Ref farmerA;
    private Ref farmerB;
    private Ref variety;
    private String tokenA;
    private String tokenB;

    @BeforeAll
    void createFixtures() throws Exception {
        farmerA = createFarmer("A");
        farmerB = createFarmer("B");
        variety = createVariety("verger");
        tokenA = login(createUser("FARMER", farmerA.id(), "farmer-a"), PASSWORD);
        tokenB = login(createUser("FARMER", farmerB.id(), "farmer-b"), PASSWORD);
    }

    @Test
    void nominal_lesTotauxSontCalculesDepuisLesParcellesEtLeVergerAppartientALAgriculteur() throws Exception {
        ResultActions created = postAs(adminToken, "/api/orchards", orchardBody(farmerA.id(), variety.id(), "nominal"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.farmerId").value(farmerA.id()))
                .andExpect(jsonPath("$.totalAreaHa").value(4.0))
                .andExpect(jsonPath("$.treeCount").value(150))
                .andExpect(jsonPath("$.parcels.length()").value(2))
                .andExpect(jsonPath("$.maturityLevel").value(3));
        String code = json(created, "$.code");
        track("orchards", code);
        assertThat(code).matches("ORCH-\\d+");

        // la couche GeoJSON de la carte contient le verger
        getAs(adminToken, "/api/orchards/geojson")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("FeatureCollection"))
                .andExpect(jsonPath("$.features[?(@.properties.code == '%s')]", code).exists());
    }

    @Test
    void nominal_laRechercheParProximiteRetrouveLeVergerAuCentreDeSfax() throws Exception {
        Ref orchard = createOrchard(farmerA.id(), variety.id(), "proximite");

        getAs(adminToken, "/api/orchards/nearby?lat=34.7406&lng=10.7603&radiusKm=5")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.code == '%s')]", orchard.code()).exists());
    }

    @Test
    void alternatif_unAgriculteurNeVoitPasLeVergerDUnAutre() throws Exception {
        Ref orchard = createOrchard(farmerA.id(), variety.id(), "acces");

        getAs(tokenA, "/api/orchards/" + orchard.code()).andExpect(status().isOk());
        getAs(tokenB, "/api/orchards/" + orchard.code()).andExpect(status().isNotFound());

        // sa liste ne contient que ses vergers : aucun pour B, qui n'en a pas
        getAs(tokenB, "/api/orchards").andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void alternatif_unVergerSansParcelleEstRefuse() throws Exception {
        postAs(adminToken, "/api/orchards", Map.of(
                "farmerId", farmerA.id(), "name", "Sans parcelle " + run, "delegation", "Sfax Ville",
                "location", Map.of("longitude", 10.76, "latitude", 34.74), "parcels", List.of()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void alternatif_unAgriculteurCreeToujoursUnVergerPourLuiMeme() throws Exception {
        // farmerId saisi = celui de l'autre agriculteur : ignoré, le jeton impose le propriétaire
        ResultActions created = postAs(tokenA, "/api/orchards", orchardBody(farmerB.id(), variety.id(), "impose"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.farmerId").value(farmerA.id()));
        track("orchards", json(created, "$.code"));
    }
}
