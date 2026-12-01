package isims.oliveconnect.lot1Test;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.Map;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** T59 : alertes (T33) : signalement, suivi des statuts et contrôle d'accès. */
@SpringBootTest
@AutoConfigureMockMvc
class Lot1AlertApiTests extends Lot1ApiTestSupport {

    private Ref farmerA;
    private Ref orchard;
    private String tokenA;
    private String tokenB;
    private String managerToken;

    @BeforeAll
    void createFixtures() throws Exception {
        farmerA = createFarmer("A");
        Ref farmerB = createFarmer("B");
        Ref variety = createVariety("alerte");
        orchard = createOrchard(farmerA.id(), variety.id(), "alerte");
        tokenA = login(createUser("FARMER", farmerA.id(), "farmer-a"), PASSWORD);
        tokenB = login(createUser("FARMER", farmerB.id(), "farmer-b"), PASSWORD);
        managerToken = login(createUser("COLLECTION_MANAGER", null, "manager"), PASSWORD);
    }

    /** Signalement par l'agriculteur A sur son verger ; renvoie le code de l'alerte. */
    private String signal() throws Exception {
        ResultActions created = postAs(tokenA, "/api/alerts", alertBody(orchard.code())).andExpect(status().isCreated());
        String code = json(created, "$.code");
        track("alerts", code);
        return code;
    }

    @Test
    void nominal_unAgriculteurSignaleUneAlertePuisLeResponsableLaPrendEnCompte() throws Exception {
        ResultActions created = postAs(tokenA, "/api/alerts", alertBody(orchard.code()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.farmerId").value(farmerA.id()))
                .andExpect(jsonPath("$.statusHistory.length()").value(1));
        String code = json(created, "$.code");
        track("alerts", code);

        patchAs(managerToken, "/api/alerts/" + code + "/status",
                Map.of("status", "ACKNOWLEDGED", "comment", "Pris en compte"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACKNOWLEDGED"))
                .andExpect(jsonPath("$.statusHistory.length()").value(2))
                .andExpect(jsonPath("$.handledBy").isNotEmpty());

        // l'agriculteur suit l'avancement de son alerte
        getAs(tokenA, "/api/alerts/" + code).andExpect(jsonPath("$.status").value("ACKNOWLEDGED"));
    }

    @Test
    void alternatif_uneTransitionInterditeEstRefuseeAvecUnConflit() throws Exception {
        String code = signal();

        // OPEN ne peut pas passer directement à RESOLVED
        patchAs(managerToken, "/api/alerts/" + code + "/status", Map.of("status", "RESOLVED"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
        getAs(managerToken, "/api/alerts/" + code).andExpect(jsonPath("$.status").value("OPEN"));
    }

    @Test
    void alternatif_unAgriculteurNePeutPasChangerLeStatut() throws Exception {
        String code = signal();

        patchAs(tokenA, "/api/alerts/" + code + "/status", Map.of("status", "ACKNOWLEDGED"))
                .andExpect(status().isForbidden());
    }

    @Test
    void alternatif_unAutreAgriculteurNePeutPasSignalerSurCeVergerNiVoirLAlerte() throws Exception {
        String code = signal();

        postAs(tokenB, "/api/alerts", alertBody(orchard.code())).andExpect(status().isNotFound());
        getAs(tokenB, "/api/alerts/" + code).andExpect(status().isNotFound());
        getAs(tokenB, "/api/alerts").andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
    }
}
