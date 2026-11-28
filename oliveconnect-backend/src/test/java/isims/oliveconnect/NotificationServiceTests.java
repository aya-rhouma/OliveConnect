package isims.oliveconnect;

import isims.oliveconnect.config.MongoConversionsConfig;
import isims.oliveconnect.dto.NotificationDto;
import isims.oliveconnect.dto.NotificationRequest;
import isims.oliveconnect.entity.enums.NotificationType;
import isims.oliveconnect.exception.NotificationNotFoundException;
import isims.oliveconnect.repository.NotificationRepository;
import isims.oliveconnect.service.NotificationService;
import isims.oliveconnect.service.UserDirectory;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Service de notifications (T22) sur un MongoDB local, base oliveconnect_test. */
@DataMongoTest(properties = "spring.mongodb.uri=${OLIVECONNECT_TEST_MONGO_URI:mongodb://localhost:27017/oliveconnect_test}")
@Import({NotificationService.class, UserDirectory.class, MongoConversionsConfig.class,
        NotificationServiceTests.ValidationConfig.class})
class NotificationServiceTests {

    @TestConfiguration
    static class ValidationConfig {
        @Bean
        LocalValidatorFactoryBean validator() {
            return new LocalValidatorFactoryBean();
        }
    }

    @Autowired NotificationService service;
    @Autowired NotificationRepository repository;
    @Autowired MongoTemplate mongo;

    private final ObjectId farmerId = new ObjectId();
    private String farmerUser;
    private String manager1;
    private String manager2;

    private static final NotificationRequest STATUS_CHANGED = new NotificationRequest(
            NotificationType.REQUEST_STATUS_CHANGED, "Demande validée",
            "Votre demande REQ-008 a été validée.", "harvestRequests", new ObjectId().toHexString(), "REQ-008");

    private String insertUser(String email, String role, ObjectId farmer, boolean enabled) {
        var doc = new Document("email", email).append("role", role).append("enabled", enabled);
        if (farmer != null) doc.append("farmerId", farmer);
        mongo.getCollection("users").insertOne(doc);
        return doc.getObjectId("_id").toHexString();
    }

    @BeforeEach
    void setUp() {
        repository.deleteAll();
        mongo.getCollection("users").deleteMany(new Document());
        farmerUser = insertUser("agri@test.tn", "FARMER", farmerId, true);
        manager1 = insertUser("resp1@test.tn", "COLLECTION_MANAGER", null, true);
        manager2 = insertUser("resp2@test.tn", "COLLECTION_MANAGER", null, true);
        insertUser("ancien@test.tn", "COLLECTION_MANAGER", null, false);
    }

    @Test
    void notifieLeCompteDeLAgriculteur() {
        List<NotificationDto> sent = service.notifyFarmer(farmerId.toHexString(), STATUS_CHANGED);

        assertEquals(1, sent.size());
        assertEquals("REQ-008", sent.getFirst().entityCode());
        assertEquals(1, service.countUnread(farmerUser));
    }

    @Test
    void agriculteurSansCompteNeBloquePasLAppelant() {
        assertTrue(service.notifyFarmer(new ObjectId().toHexString(), STATUS_CHANGED).isEmpty());
        assertTrue(service.notifyFarmer("pas-un-id", STATUS_CHANGED).isEmpty());
        assertEquals(0, repository.count());
    }

    @Test
    void notifieTousLesComptesActifsDUnRole() {
        var alert = new NotificationRequest(NotificationType.ALERT_CREATED, "Nouvelle alerte",
                "Chute d'olives signalée sur ORCH-002", "alerts", null, "ALERT-001");

        assertEquals(2, service.notifyRole("COLLECTION_MANAGER", alert).size()); // le compte désactivé est ignoré
        assertEquals(1, service.countUnread(manager1));
        assertEquals(1, service.countUnread(manager2));
        assertTrue(service.notifyRole("ROLE_INEXISTANT", alert).isEmpty());
    }

    @Test
    void notificationInvalideEstRefusee() {
        var vide = new NotificationRequest(NotificationType.SUPPLY_LOW, " ", "", null, null, null);
        var ex = assertThrows(IllegalArgumentException.class, () -> service.notifyUser(manager1, vide));
        assertTrue(ex.getMessage().contains("title"));
        assertThrows(IllegalArgumentException.class, () -> service.notifyUser(manager1, null));
    }

    @Test
    void unUtilisateurNePeutPasLireLaNotificationDUnAutre() {
        String id = service.notifyFarmer(farmerId.toHexString(), STATUS_CHANGED).getFirst().id();

        assertThrows(NotificationNotFoundException.class, () -> service.markAsRead(manager1, id));
        assertThrows(NotificationNotFoundException.class, () -> service.markAsRead(farmerUser, new ObjectId().toHexString()));

        var read = service.markAsRead(farmerUser, id);
        assertTrue(read.read());
        assertNotNull(read.readAt());
        assertEquals(read.readAt(), service.markAsRead(farmerUser, id).readAt()); // 2e appel sans effet
    }

    @Test
    void toutMarquerCommeLuNeTouchePasLesAutresUtilisateurs() {
        service.notifyUser(manager1, STATUS_CHANGED);
        service.notifyUser(manager1, STATUS_CHANGED);
        service.notifyUser(manager2, STATUS_CHANGED);

        assertEquals(2, service.markAllAsRead(manager1));
        assertEquals(0, service.countUnread(manager1));
        assertEquals(1, service.countUnread(manager2));
    }

    @Test
    void tailleDePageLimitee() {
        for (int i = 0; i < 3; i++) service.notifyUser(manager1, STATUS_CHANGED);

        var page = service.listForUser(manager1, 0, 1000);
        assertEquals(50, page.getSize());
        assertEquals(3, page.getTotalElements());
    }
}
