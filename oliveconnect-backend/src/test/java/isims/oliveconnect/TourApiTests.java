package isims.oliveconnect;

import isims.oliveconnect.entity.HarvestRequest;
import isims.oliveconnect.entity.Resource;
import isims.oliveconnect.entity.enums.DataOrigin;
import isims.oliveconnect.entity.enums.HarvestRequestStatus;
import isims.oliveconnect.entity.enums.HarvestRequestType;
import isims.oliveconnect.entity.enums.Priority;
import isims.oliveconnect.entity.enums.ResourceStatus;
import isims.oliveconnect.entity.enums.ResourceType;
import isims.oliveconnect.repository.HarvestRequestRepository;
import isims.oliveconnect.repository.NotificationRepository;
import isims.oliveconnect.repository.OperationHistoryRepository;
import isims.oliveconnect.repository.ResourceRepository;
import isims.oliveconnect.repository.TourRepository;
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

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Tournées (T34) de bout en bout : planification, refus, terrain, annulation (base oliveconnect_test). */
@SpringBootTest
@AutoConfigureMockMvc
class TourApiTests {

    @Autowired MockMvc mvc;
    @Autowired MongoTemplate mongo;
    @Autowired HarvestRequestRepository requests;
    @Autowired ResourceRepository resources;
    @Autowired TourRepository tours;
    @Autowired NotificationRepository notifications;
    @Autowired OperationHistoryRepository history;

    private static final RequestPostProcessor RESPONSABLE = user("resp@test.tn");
    private static final RequestPostProcessor CHEF = user("chef@test.tn");
    private static final RequestPostProcessor AUTRE_CHEF = user("chef2@test.tn");
    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Africa/Tunis"));

    private ObjectId farmerId;
    private ObjectId orchardId;
    private String agriUserId;
    private String chefId;

    private ObjectId insert(String collection, Document doc) {
        mongo.getCollection(collection).insertOne(doc);
        return doc.getObjectId("_id");
    }

    private void request(String code, HarvestRequestStatus status) {
        var r = new HarvestRequest();
        r.setCode(code);
        r.setOrchardId(orchardId.toHexString());
        r.setFarmerId(farmerId.toHexString());
        r.setType(HarvestRequestType.PLANNED);
        r.setPriority(Priority.MEDIUM);
        r.setDesiredDate(TODAY);
        r.setEstimatedQuantityKg(1500);
        r.setStatus(status);
        r.setDeclaredAt(Instant.now());
        r.getStatusHistory().add(new HarvestRequest.StatusChange(status, Instant.now(), null));
        r.setDataOrigin(DataOrigin.SYNTHETIC);
        requests.save(r);
    }

    private void resource(String code, ResourceType type, ResourceStatus status) {
        var r = new Resource();
        r.setCode(code);
        r.setType(type);
        r.setName("Ressource " + code);
        r.setStatus(status);
        r.setCapacityKg(type == ResourceType.TRAILER ? 3000.0 : null);
        r.setDataOrigin(DataOrigin.SYNTHETIC);
        resources.save(r);
    }

    /**
     * Nettoyage après chaque test : les vergers et pressoirs minimaux insérés ici (sans position)
     * ne doivent pas rester dans la base de test partagée, où ils feraient échouer les tests du lot 1 (carte GeoJSON).
     */
    @AfterEach
    void cleanSharedCollections() {
        for (String c : new String[]{"users", "farmers", "orchards", "presses"}) mongo.getCollection(c).deleteMany(new Document());
    }

    @BeforeEach
    void setUp() {
        for (String c : new String[]{"users", "farmers", "orchards", "presses"}) mongo.getCollection(c).deleteMany(new Document());
        tours.deleteAll();
        requests.deleteAll();
        resources.deleteAll();
        notifications.deleteAll();
        history.deleteAll();

        farmerId = insert("farmers", new Document("code", "FARM-001"));
        orchardId = insert("orchards", new Document("code", "ORCH-001").append("name", "Verger").append("farmerId", farmerId));
        insert("presses", new Document("code", "PRESS-001").append("name", "Pressoir"));
        insert("users", new Document("email", "resp@test.tn").append("role", "COLLECTION_MANAGER").append("enabled", true));
        chefId = insert("users", new Document("email", "chef@test.tn").append("role", "TEAM_LEADER").append("enabled", true)).toHexString();
        insert("users", new Document("email", "chef2@test.tn").append("role", "TEAM_LEADER").append("enabled", true));
        agriUserId = insert("users", new Document("email", "agri@test.tn").append("role", "FARMER")
                .append("farmerId", farmerId).append("enabled", true)).toHexString();

        request("REQ-001", HarvestRequestStatus.VALIDATED);
        request("REQ-002", HarvestRequestStatus.VALIDATED);
        request("REQ-003", HarvestRequestStatus.DECLARED);
        resource("RES-001", ResourceType.WORKER, ResourceStatus.AVAILABLE);
        resource("RES-002", ResourceType.WORKER, ResourceStatus.AVAILABLE);
        resource("RES-003", ResourceType.TRAILER, ResourceStatus.AVAILABLE);
        resource("RES-004", ResourceType.TRAILER, ResourceStatus.MAINTENANCE);
        resource("RES-005", ResourceType.TRAILER, ResourceStatus.AVAILABLE);
    }

    private ResultActions plan(RequestPostProcessor who, LocalDate date, String requestCodes, String resourceCodes, String extra) throws Exception {
        return mvc.perform(post("/api/tours").with(who).contentType(MediaType.APPLICATION_JSON).content(
                "{\"date\":\"%s\",\"requestCodes\":[%s],\"resourceCodes\":[%s]%s}".formatted(date, requestCodes, resourceCodes, extra)));
    }

    private String requestStatus(String code) {
        return requests.findByCode(code).orElseThrow().getStatus().name();
    }

    @Test
    void planificationDansLOrdreDePassage() throws Exception {
        plan(RESPONSABLE, TODAY, "\"REQ-002\",\"REQ-001\"", "\"RES-001\",\"RES-003\"",
                ",\"pressCode\":\"PRESS-001\",\"teamLeaderUsername\":\"chef@test.tn\"")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("TOUR-001"))
                .andExpect(jsonPath("$.status").value("PLANNED"))
                .andExpect(jsonPath("$.stops[0].requestCode").value("REQ-002"))
                .andExpect(jsonPath("$.stops[1].requestCode").value("REQ-001"))
                .andExpect(jsonPath("$.stops[0].orchardCode").value("ORCH-001"))
                .andExpect(jsonPath("$.resourceCodes[0]").value("RES-001"))
                .andExpect(jsonPath("$.pressCode").value("PRESS-001"))
                .andExpect(jsonPath("$.teamLeaderUsername").value("chef@test.tn"));

        assertEquals("PLANNED", requestStatus("REQ-001"));
        mvc.perform(get("/api/harvest-requests/REQ-001").with(RESPONSABLE)).andExpect(jsonPath("$.tourCode").value("TOUR-001"));
        assertEquals(2, notifications.countByUserIdAndReadFalse(agriUserId)); // une par demande planifiée
        assertEquals(1, notifications.countByUserIdAndReadFalse(chefId));      // TOUR_ASSIGNED
        assertEquals(1L, resources.findByCode("RES-003").orElseThrow().getVersion()); // ressource « touchée » à la réservation
    }

    @Test
    void planificationsRefusees() throws Exception {
        plan(RESPONSABLE, TODAY, "\"REQ-003\"", "\"RES-001\",\"RES-003\"", "")
                .andExpect(status().isConflict()).andExpect(jsonPath("$.detail", containsString("REQ-003")));
        plan(RESPONSABLE, TODAY, "\"REQ-001\"", "\"RES-001\",\"RES-004\"", "")
                .andExpect(status().isConflict()).andExpect(jsonPath("$.detail", containsString("RES-004 (MAINTENANCE)")));
        plan(RESPONSABLE, TODAY, "\"REQ-001\"", "\"RES-001\",\"RES-002\"", "")
                .andExpect(status().isConflict()).andExpect(jsonPath("$.detail", containsString("benne")));
        plan(RESPONSABLE, TODAY, "\"REQ-001\"", "\"RES-001\",\"RES-003\"", ",\"pressCode\":\"PRESS-999\"")
                .andExpect(status().isBadRequest());
        plan(RESPONSABLE, TODAY.minusDays(1), "\"REQ-001\"", "\"RES-001\",\"RES-003\"", "")
                .andExpect(status().isBadRequest()); // date passée
        plan(CHEF, TODAY, "\"REQ-001\"", "\"RES-001\",\"RES-003\"", "").andExpect(status().isForbidden());
        assertEquals(0, tours.count());
    }

    @Test
    void doubleReservationDUneRessourceLeMemeJour() throws Exception {
        plan(RESPONSABLE, TODAY, "\"REQ-001\"", "\"RES-001\",\"RES-003\"", "").andExpect(status().isCreated());

        plan(RESPONSABLE, TODAY, "\"REQ-002\"", "\"RES-001\",\"RES-005\"", "")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail", containsString("RES-001 dans TOUR-001")));
        // le lendemain, la même ressource est libre
        plan(RESPONSABLE, TODAY.plusDays(1), "\"REQ-002\"", "\"RES-001\",\"RES-005\"", "").andExpect(status().isCreated());
    }

    @Test
    void deroulementSurLeTerrain() throws Exception {
        plan(RESPONSABLE, TODAY, "\"REQ-001\",\"REQ-002\"", "\"RES-001\",\"RES-003\"", ",\"teamLeaderUsername\":\"chef@test.tn\"")
                .andExpect(status().isCreated());

        mvc.perform(post("/api/tours/TOUR-001/start").with(AUTRE_CHEF)).andExpect(status().isForbidden());
        mvc.perform(post("/api/tours/TOUR-001/start").with(CHEF))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("IN_PROGRESS"));
        assertEquals("IN_PROGRESS", requestStatus("REQ-001"));
        mvc.perform(post("/api/tours/TOUR-001/complete").with(CHEF)).andExpect(status().isConflict()); // arrêts en attente

        mvc.perform(patch("/api/tours/TOUR-001/stops/1").with(CHEF).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DONE\",\"collectedQuantityKg\":1420}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stops[0].collectedQuantityKg").value(1420));
        mvc.perform(patch("/api/tours/TOUR-001/stops/2").with(CHEF).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DONE\"}"))
                .andExpect(status().isBadRequest()); // quantité obligatoire pour DONE
        mvc.perform(patch("/api/tours/TOUR-001/stops/2").with(CHEF).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"SKIPPED\"}"))
                .andExpect(status().isOk());
        mvc.perform(patch("/api/tours/TOUR-001/stops/1").with(CHEF).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"SKIPPED\"}"))
                .andExpect(status().isConflict()); // déjà renseigné

        assertEquals("COMPLETED", requestStatus("REQ-001"));
        assertEquals("VALIDATED", requestStatus("REQ-002"));                    // arrêt sauté : à replanifier
        assertNull(requests.findByCode("REQ-002").orElseThrow().getTourId());
        mvc.perform(post("/api/tours/TOUR-001/complete").with(CHEF))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("COMPLETED"));
    }

    @Test
    void annulationLibereDemandesEtRessources() throws Exception {
        plan(RESPONSABLE, TODAY.plusDays(2), "\"REQ-001\"", "\"RES-001\",\"RES-003\"", "").andExpect(status().isCreated());
        mvc.perform(post("/api/tours/TOUR-001/start").with(CHEF)).andExpect(status().isConflict()); // pas avant le jour J

        mvc.perform(post("/api/tours/TOUR-001/cancel").with(RESPONSABLE))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELLED"));
        assertEquals("VALIDATED", requestStatus("REQ-001"));
        mvc.perform(get("/api/resources/available").with(RESPONSABLE).param("date", TODAY.plusDays(2).toString()).param("type", "TRAILER"))
                .andExpect(jsonPath("$.length()").value(2)); // RES-003 de nouveau libre (+ RES-005)
        mvc.perform(get("/api/tours").with(RESPONSABLE).param("from", TODAY.toString()).param("to", TODAY.plusDays(7).toString()))
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void listeDesChefsDEquipePourLaPlanification() throws Exception {
        mvc.perform(get("/api/tours/team-leaders").with(RESPONSABLE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[*].email", org.hamcrest.Matchers.containsInAnyOrder("chef@test.tn", "chef2@test.tn")));
        mvc.perform(get("/api/tours/team-leaders").with(CHEF)).andExpect(status().isForbidden());
    }

    @Test
    void pressoirsActifsPourLaPlanification() throws Exception {
        insert("presses", new Document("code", "PRESS-002").append("name", "Pressoir en maintenance").append("status", "MAINTENANCE"));
        mongo.getCollection("presses").updateOne(new Document("code", "PRESS-001"),
                new Document("$set", new Document("status", "ACTIVE").append("availableCapacityKg", 12000.0)));

        mvc.perform(get("/api/tours/presses").with(RESPONSABLE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].code").value("PRESS-001"))
                .andExpect(jsonPath("$[0].availableCapacityKg").value(12000.0));
        mvc.perform(get("/api/tours/presses").with(CHEF)).andExpect(status().isForbidden());
    }
}
