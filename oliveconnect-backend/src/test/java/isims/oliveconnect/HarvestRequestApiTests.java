package isims.oliveconnect;

import isims.oliveconnect.repository.HarvestRequestRepository;
import isims.oliveconnect.repository.NotificationRepository;
import isims.oliveconnect.repository.OperationHistoryRepository;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.LocalDate;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Workflow des demandes de récolte (T28) de bout en bout, sur la base oliveconnect_test. */
@SpringBootTest
@AutoConfigureMockMvc
class HarvestRequestApiTests {

    @Autowired MockMvc mvc;
    @Autowired MongoTemplate mongo;
    @Autowired HarvestRequestRepository requests;
    @Autowired NotificationRepository notifications;
    @Autowired OperationHistoryRepository history;

    private static final RequestPostProcessor AGRI_A = user("agri.a@test.tn");
    private static final RequestPostProcessor AGRI_B = user("agri.b@test.tn");
    private static final RequestPostProcessor RESPONSABLE = user("resp@test.tn");
    private static final String IN_5_DAYS = LocalDate.now().plusDays(5).toString();

    private String agriAUserId;
    private String responsableId;

    private ObjectId insert(String collection, Document doc) {
        mongo.getCollection(collection).insertOne(doc);
        return doc.getObjectId("_id");
    }

    /**
     * Nettoyage après chaque test : les vergers et pressoirs minimaux insérés ici (sans position)
     * ne doivent pas rester dans la base de test partagée, où ils feraient échouer les tests du lot 1 (carte GeoJSON).
     */
    @AfterEach
    void cleanSharedCollections() {
        for (String c : new String[]{"users", "farmers", "orchards"}) mongo.getCollection(c).deleteMany(new Document());
    }

    @BeforeEach
    void setUp() {
        for (String c : new String[]{"users", "farmers", "orchards"}) mongo.getCollection(c).deleteMany(new Document());
        requests.deleteAll();
        notifications.deleteAll();
        history.deleteAll();

        ObjectId farmerA = insert("farmers", new Document("code", "FARM-001"));
        ObjectId farmerB = insert("farmers", new Document("code", "FARM-002"));
        insert("orchards", new Document("code", "ORCH-001").append("name", "Verger A").append("farmerId", farmerA));
        insert("orchards", new Document("code", "ORCH-002").append("name", "Verger B").append("farmerId", farmerB));
        agriAUserId = insert("users", new Document("email", "agri.a@test.tn").append("role", "FARMER")
                .append("farmerId", farmerA).append("enabled", true)).toHexString();
        insert("users", new Document("email", "agri.b@test.tn").append("role", "FARMER")
                .append("farmerId", farmerB).append("enabled", true));
        responsableId = insert("users", new Document("email", "resp@test.tn").append("role", "COLLECTION_MANAGER")
                .append("enabled", true)).toHexString();
    }

    private String declaration(String orchard, String type, String priority, String date) {
        return """
                {"orchardCode":"%s","type":"%s","priority":"%s","desiredDate":"%s","estimatedQuantityKg":1500}
                """.formatted(orchard, type, priority, date);
    }

    private ResultActions declare(RequestPostProcessor who, String orchard, String type, String priority, String date) throws Exception {
        return mvc.perform(post("/api/harvest-requests").with(who).contentType(MediaType.APPLICATION_JSON)
                        .content(declaration(orchard, type, priority, date)))
                .andExpect(status().isCreated());
    }

    private String statusChange(String target, long version) {
        return "{\"targetStatus\":\"%s\",\"version\":%d}".formatted(target, version);
    }

    @Test
    void declarationParLAgriculteurPrevientLeResponsable() throws Exception {
        declare(AGRI_A, "ORCH-001", "URGENT", "HIGH", IN_5_DAYS)
                .andExpect(jsonPath("$.code").value("REQ-001"))
                .andExpect(jsonPath("$.status").value("DECLARED"))
                .andExpect(jsonPath("$.farmerCode").value("FARM-001"))   // farmerId recopié depuis le verger
                .andExpect(jsonPath("$.orchardCode").value("ORCH-001"))
                .andExpect(jsonPath("$.statusHistory[0].byUsername").value("agri.a@test.tn"));
        assertEquals(1, notifications.countByUserIdAndReadFalse(responsableId));
        assertEquals("Demande de récolte URGENTE",
                notifications.findByUserIdAndReadFalseOrderByCreatedAtDesc(responsableId).getFirst().getTitle());
        assertEquals(1, history.count());
    }

    @Test
    void declarationRefuseePourLeVergerDUnAutreOuUnNonAgriculteur() throws Exception {
        mvc.perform(post("/api/harvest-requests").with(AGRI_A).contentType(MediaType.APPLICATION_JSON)
                        .content(declaration("ORCH-002", "PLANNED", "LOW", IN_5_DAYS)))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/harvest-requests").with(RESPONSABLE).contentType(MediaType.APPLICATION_JSON)
                        .content(declaration("ORCH-001", "PLANNED", "LOW", IN_5_DAYS)))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/harvest-requests").with(AGRI_A).contentType(MediaType.APPLICATION_JSON)
                        .content(declaration("ORCH-001", "PLANNED", "LOW", "2020-01-01")))
                .andExpect(status().isBadRequest()); // date passée
        assertEquals(0, requests.count());
    }

    @Test
    void validationParLeResponsable() throws Exception {
        declare(AGRI_A, "ORCH-001", "PLANNED", "MEDIUM", IN_5_DAYS);

        // l'agriculteur ne peut pas valider sa propre demande
        mvc.perform(patch("/api/harvest-requests/REQ-001/status").with(AGRI_A).contentType(MediaType.APPLICATION_JSON)
                        .content(statusChange("VALIDATED", 0)))
                .andExpect(status().isForbidden());
        // saut d'étape interdit : PLANNED est posé par les tournées
        mvc.perform(patch("/api/harvest-requests/REQ-001/status").with(RESPONSABLE).contentType(MediaType.APPLICATION_JSON)
                        .content(statusChange("PLANNED", 0)))
                .andExpect(status().isConflict());

        mvc.perform(patch("/api/harvest-requests/REQ-001/status").with(RESPONSABLE).contentType(MediaType.APPLICATION_JSON)
                        .content(statusChange("VALIDATED", 0)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("VALIDATED"))
                .andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.statusHistory.length()").value(2));
        assertEquals(1, notifications.countByUserIdAndReadFalse(agriAUserId)); // agriculteur prévenu

        // un 2e écran qui avait lu la version 0 est refusé
        mvc.perform(patch("/api/harvest-requests/REQ-001/status").with(RESPONSABLE).contentType(MediaType.APPLICATION_JSON)
                        .content(statusChange("CANCELLED", 0)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Conflit de version"));
        assertEquals(2, history.count());
    }

    @Test
    void annulationParLAgriculteur() throws Exception {
        declare(AGRI_A, "ORCH-001", "PLANNED", "LOW", IN_5_DAYS);

        mvc.perform(patch("/api/harvest-requests/REQ-001/status").with(AGRI_A).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetStatus\":\"CANCELLED\",\"comment\":\"Récolte faite à la main\",\"version\":0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.comment").value("Récolte faite à la main"));
        assertEquals(0, notifications.countByUserIdAndReadFalse(agriAUserId)); // pas notifié de sa propre action

        // statut final : plus aucune transition
        mvc.perform(patch("/api/harvest-requests/REQ-001/status").with(RESPONSABLE).contentType(MediaType.APPLICATION_JSON)
                        .content(statusChange("VALIDATED", 1)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail", containsString("CANCELLED")));
    }

    @Test
    void unAgriculteurNeVoitQueSesDemandes() throws Exception {
        declare(AGRI_A, "ORCH-001", "PLANNED", "LOW", IN_5_DAYS);
        declare(AGRI_B, "ORCH-002", "PLANNED", "LOW", IN_5_DAYS);

        mvc.perform(get("/api/harvest-requests/REQ-002").with(AGRI_A)).andExpect(status().isNotFound());
        mvc.perform(get("/api/harvest-requests/REQ-002").with(RESPONSABLE)).andExpect(status().isOk());
        mvc.perform(get("/api/harvest-requests/mine").with(AGRI_A))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].code").value("REQ-001"));
        mvc.perform(get("/api/harvest-requests/queue").with(AGRI_A)).andExpect(status().isForbidden());
    }

    @Test
    void fileDuResponsableTrieeParPrioriteEtDate() throws Exception {
        declare(AGRI_A, "ORCH-001", "PLANNED", "LOW", LocalDate.now().plusDays(2).toString());
        declare(AGRI_A, "ORCH-001", "URGENT", "HIGH", LocalDate.now().plusDays(9).toString());
        declare(AGRI_B, "ORCH-002", "URGENT", "HIGH", LocalDate.now().plusDays(4).toString());
        declare(AGRI_B, "ORCH-002", "PLANNED", "MEDIUM", LocalDate.now().plusDays(1).toString());

        mvc.perform(get("/api/harvest-requests/queue").with(RESPONSABLE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].code").value("REQ-003"))
                .andExpect(jsonPath("$.content[1].code").value("REQ-002"))
                .andExpect(jsonPath("$.content[2].code").value("REQ-004"))
                .andExpect(jsonPath("$.content[3].code").value("REQ-001"))
                .andExpect(jsonPath("$.totalElements").value(4));
        mvc.perform(get("/api/harvest-requests/queue").param("status", "VALIDATED").with(RESPONSABLE))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void fileDuResponsablePagineeEtCompteurs() throws Exception {
        declare(AGRI_A, "ORCH-001", "PLANNED", "LOW", LocalDate.now().plusDays(2).toString());
        declare(AGRI_A, "ORCH-001", "URGENT", "HIGH", LocalDate.now().plusDays(9).toString());
        declare(AGRI_B, "ORCH-002", "URGENT", "HIGH", LocalDate.now().plusDays(4).toString());
        declare(AGRI_B, "ORCH-002", "PLANNED", "MEDIUM", LocalDate.now().plusDays(1).toString());
        mvc.perform(patch("/api/harvest-requests/REQ-004/status").with(RESPONSABLE).contentType(MediaType.APPLICATION_JSON)
                        .content(statusChange("VALIDATED", 0)))
                .andExpect(status().isOk());

        // page 2 de taille 2 : la suite de l'ordre priorité puis date (REQ-003, REQ-002 | REQ-004, REQ-001)
        mvc.perform(get("/api/harvest-requests/queue").param("page", "1").param("size", "2").with(RESPONSABLE))
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].code").value("REQ-004"))
                .andExpect(jsonPath("$.content[1].code").value("REQ-001"))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.totalPages").value(2));
        // la taille est bornée à 200
        mvc.perform(get("/api/harvest-requests/queue").param("size", "5000").with(RESPONSABLE))
                .andExpect(jsonPath("$.size").value(200));
        mvc.perform(get("/api/harvest-requests/queue/counts").with(RESPONSABLE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.declared").value(3))
                .andExpect(jsonPath("$.validated").value(1))
                .andExpect(jsonPath("$.urgent").value(2));
        mvc.perform(get("/api/harvest-requests/queue/counts").with(AGRI_A)).andExpect(status().isForbidden());
    }
}
