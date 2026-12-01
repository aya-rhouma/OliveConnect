package isims.oliveconnect.lot1Test;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** T59 : variétés (T30). */
@SpringBootTest
@AutoConfigureMockMvc
class Lot1VarietyApiTests extends Lot1ApiTestSupport {

    private Ref farmer;
    private String farmerToken;

    @BeforeAll
    void createFarmerAccount() throws Exception {
        farmer = createFarmer("variete");
        farmerToken = login(createUser("FARMER", farmer.id(), "farmer"), PASSWORD);
    }

    @Test
    void nominal_lAdministrateurCreeUneVarieteVisibleDansLaListe() throws Exception {
        ResultActions created = postAs(adminToken, "/api/varieties", Map.of(
                        "name", "TestVar-nominal-" + run, "usage", "OIL",
                        "oilContentPercent", Map.of("min", 18.0, "max", 24.0),
                        "harvestPeriod", Map.of("startMonth", 10, "endMonth", 12),
                        "description", "Variété de test"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.usage").value("OIL"))
                .andExpect(jsonPath("$.oilContentPercent.max").value(24.0));
        String code = json(created, "$.code");
        track("varieties", code);
        assertThat(code).matches("VAR-\\d+");

        getAs(farmerToken, "/api/varieties") // lecture ouverte à tous les comptes
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.code == '%s')]", code).exists());
    }

    @Test
    void alternatif_uneVarieteUtiliseeParUneParcelleNePeutPasEtreSupprimee() throws Exception {
        Ref variety = createVariety("utilisee");
        createOrchard(farmer.id(), variety.id(), "variete");

        deleteAs(adminToken, "/api/varieties/" + variety.code())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void alternatif_uneVarieteInutiliseeEstSupprimeeEtDevientIntrouvable() throws Exception {
        Ref variety = createVariety("inutilisee");

        deleteAs(adminToken, "/api/varieties/" + variety.code()).andExpect(status().isNoContent());
        getAs(adminToken, "/api/varieties/" + variety.code()).andExpect(status().isNotFound());
    }

    @Test
    void alternatif_unAgriculteurNePeutPasCreerUneVariete() throws Exception {
        postAs(farmerToken, "/api/varieties", varietyBody("interdite")).andExpect(status().isForbidden());
    }
}
