package isims.oliveconnect.lot1Test;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** T59 : authentification (T21). Scénario nominal et scénarios alternatifs. */
@SpringBootTest
@AutoConfigureMockMvc
class Lot1AuthApiTests extends Lot1ApiTestSupport {

    @Test
    void nominal_connexionValideRenvoieUnJetonPuisLeCompteConnecte() throws Exception {
        rawLogin(adminEmail, PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.user.email").value(adminEmail))
                .andExpect(jsonPath("$.user.role").value("ADMIN"))
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist());

        getAs(adminToken, "/api/auth/me")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(adminEmail))
                .andExpect(jsonPath("$.role").value("ADMIN"));
    }

    @Test
    void alternatif_motDePasseFauxOuCompteInconnuDonnentLaMemeReponse401() throws Exception {
        rawLogin(adminEmail, "mauvais-mot-de-passe")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").value("Identifiants invalides"));

        rawLogin("inconnu-" + run + "@test.tn", PASSWORD)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Identifiants invalides"));
    }

    @Test
    void alternatif_sansJetonOuAvecJetonInvalideLAccesEstRefuse() throws Exception {
        getAs(null, "/api/orchards").andExpect(status().isUnauthorized());
        getAs("jeton.invalide.xyz", "/api/orchards").andExpect(status().isUnauthorized());
    }
}
