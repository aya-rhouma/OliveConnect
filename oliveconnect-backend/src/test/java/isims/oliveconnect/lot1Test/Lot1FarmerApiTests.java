package isims.oliveconnect.lot1Test;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** T59 : agriculteurs (T24). */
@SpringBootTest
@AutoConfigureMockMvc
class Lot1FarmerApiTests extends Lot1ApiTestSupport {

    private Ref farmer;
    private String farmerToken;

    @BeforeAll
    void createFarmerAccount() throws Exception {
        farmer = createFarmer("compte");
        farmerToken = login(createUser("FARMER", farmer.id(), "farmer"), PASSWORD);
    }

    @Test
    void nominal_lAdministrateurCreeUnAgriculteurPuisLeConsulte() throws Exception {
        ResultActions created = postAs(adminToken, "/api/farmers", farmerBody("nominal"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.address.delegation").value("Sfax Ville"));
        String code = json(created, "$.code");
        track("farmers", code);
        assertThat(code).matches("FARM-\\d+");

        getAs(adminToken, "/api/farmers/" + code)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastName").value("nominal-" + run));
    }

    @Test
    void alternatif_unAgriculteurNePeutPasCreerUnAgriculteur() throws Exception {
        postAs(farmerToken, "/api/farmers", farmerBody("interdit")).andExpect(status().isForbidden());
    }

    @Test
    void alternatif_unAgriculteurNeVoitQueSaPropreFiche() throws Exception {
        getAs(farmerToken, "/api/farmers")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].code").value(farmer.code()));
    }
}
