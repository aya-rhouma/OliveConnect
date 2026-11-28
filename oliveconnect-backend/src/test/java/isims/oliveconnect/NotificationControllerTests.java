package isims.oliveconnect;

import isims.oliveconnect.dto.NotificationRequest;
import isims.oliveconnect.entity.enums.NotificationType;
import isims.oliveconnect.repository.NotificationRepository;
import isims.oliveconnect.service.NotificationService;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** API REST de la cloche (/api/notifications), sécurité comprise, sur la base oliveconnect_test. */
@SpringBootTest(properties = "spring.mongodb.uri=${OLIVECONNECT_TEST_MONGO_URI:mongodb://localhost:27017/oliveconnect_test}")
@AutoConfigureMockMvc
class NotificationControllerTests {

    @Autowired MockMvc mvc;
    @Autowired NotificationService service;
    @Autowired NotificationRepository repository;
    @Autowired MongoTemplate mongo;

    private String agriId;
    private String otherId;

    private static final NotificationRequest MSG = new NotificationRequest(NotificationType.REQUEST_STATUS_CHANGED,
            "Demande planifiée", "Votre demande REQ-007 est planifiée.", "harvestRequests", null, "REQ-007");

    private String insertUser(String email) {
        var doc = new Document("email", email).append("role", "FARMER").append("enabled", true)
                .append("farmerId", new ObjectId());
        mongo.getCollection("users").insertOne(doc);
        return doc.getObjectId("_id").toHexString();
    }

    @BeforeEach
    void setUp() {
        repository.deleteAll();
        mongo.getCollection("users").deleteMany(new Document());
        agriId = insertUser("agri@test.tn");
        otherId = insertUser("autre@test.tn");
        service.notifyUser(agriId, MSG);
        service.notifyUser(agriId, MSG);
        service.notifyUser(otherId, MSG);
    }

    @Test
    @WithMockUser(username = "agri@test.tn")
    void listeEtCompteurNeMontrentQueSesPropresNotifications() throws Exception {
        mvc.perform(get("/api/notifications"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].entityCode").value("REQ-007"))
                .andExpect(jsonPath("$.totalElements").value(2));
        mvc.perform(get("/api/notifications/unread-count"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unread").value(2));
    }

    @Test
    @WithMockUser(username = "agri@test.tn")
    void marquerCommeLu() throws Exception {
        String mine = repository.findByUserIdAndReadFalseOrderByCreatedAtDesc(agriId).getFirst().getId();
        String notMine = repository.findByUserIdAndReadFalseOrderByCreatedAtDesc(otherId).getFirst().getId();

        mvc.perform(patch("/api/notifications/{id}/read", mine))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.read").value(true));
        mvc.perform(patch("/api/notifications/{id}/read", notMine)).andExpect(status().isNotFound());
        mvc.perform(patch("/api/notifications/read-all"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.updated").value(1));
    }

    @Test
    @WithMockUser(username = "inconnu@test.tn")
    void compteInconnuRefuse() throws Exception {
        mvc.perform(get("/api/notifications")).andExpect(status().isUnauthorized());
    }

    @Test
    void anonymeRefuse() throws Exception {
        mvc.perform(get("/api/notifications/unread-count")).andExpect(status().isUnauthorized());
    }
}
