package isims.oliveconnect.lot1Test;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** T59 : administration des comptes (T56). */
@SpringBootTest
@AutoConfigureMockMvc
class Lot1UserApiTests extends Lot1ApiTestSupport {

    private Map<String, Object> userBody(String label, String role) {
        return Map.of("email", "lot1-" + run + "-" + label + "@test.tn", "password", PASSWORD,
                "fullName", "Compte " + label, "role", role);
    }

    @Test
    void nominal_unCompteCreeSeConnectePuisUneFoisDesactiveNePeutPlusSeConnecter() throws Exception {
        Map<String, Object> body = userBody("nominal", "COLLECTION_MANAGER");
        String email = (String) body.get("email");
        ResultActions created = postAs(adminToken, "/api/users", body)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.enabled").value(true))
                .andExpect(jsonPath("$.role").value("COLLECTION_MANAGER"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
        trackUser(email);
        String code = json(created, "$.code");
        assertThat(code).matches("USER-\\d+");

        login(email, PASSWORD); // la connexion fonctionne

        patchAs(adminToken, "/api/users/" + code, Map.of("enabled", false))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false));
        rawLogin(email, PASSWORD).andExpect(status().isUnauthorized()); // compte désactivé : connexion refusée
    }

    @Test
    void alternatif_unAdministrateurNePeutPasDesactiverSonPropreCompte() throws Exception {
        patchAs(adminToken, "/api/users/" + adminCode, Map.of("enabled", false))
                .andExpect(status().isConflict());
        patchAs(adminToken, "/api/users/" + adminCode, Map.of("role", "FARMER"))
                .andExpect(status().isConflict());
        getAs(adminToken, "/api/auth/me").andExpect(status().isOk()); // toujours connecté
    }

    @Test
    void alternatif_unCompteAgriculteurSansAgriculteurAssocieEstRefuse() throws Exception {
        postAs(adminToken, "/api/users", userBody("sans-agriculteur", "FARMER"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void alternatif_uneAdresseDejaUtiliseeEstRefuseeAvecUnConflit() throws Exception {
        Map<String, Object> body = userBody("doublon", "TEAM_LEADER");
        postAs(adminToken, "/api/users", body).andExpect(status().isCreated());
        trackUser((String) body.get("email"));

        postAs(adminToken, "/api/users", body).andExpect(status().isConflict());
    }

    @Test
    void alternatif_seulLAdministrateurAccedeALAdministrationDesComptes() throws Exception {
        String managerToken = login(createUser("COLLECTION_MANAGER", null, "manager"), PASSWORD);

        getAs(managerToken, "/api/users").andExpect(status().isForbidden());
        postAs(managerToken, "/api/users", userBody("interdit", "TEAM_LEADER")).andExpect(status().isForbidden());
        getAs(adminToken, "/api/users").andExpect(status().isOk());
    }
}
