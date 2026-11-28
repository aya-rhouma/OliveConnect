package isims.oliveconnect;

import isims.oliveconnect.dto.SupplyDto;
import isims.oliveconnect.dto.SupplyMovementDto;
import isims.oliveconnect.entity.Tour;
import isims.oliveconnect.entity.enums.DataOrigin;
import isims.oliveconnect.entity.enums.MovementType;
import isims.oliveconnect.entity.enums.StopStatus;
import isims.oliveconnect.entity.enums.TourStatus;
import isims.oliveconnect.repository.NotificationRepository;
import isims.oliveconnect.repository.OperationHistoryRepository;
import isims.oliveconnect.repository.SupplyRepository;
import isims.oliveconnect.repository.TourRepository;
import isims.oliveconnect.security.AppUser;
import isims.oliveconnect.service.SupplyService;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Approvisionnements (T31) de bout en bout, sur la base oliveconnect_test. */
@SpringBootTest
@AutoConfigureMockMvc
class SupplyApiTests {

    @Autowired MockMvc mvc;
    @Autowired MongoTemplate mongo;
    @Autowired SupplyRepository supplies;
    @Autowired TourRepository tours;
    @Autowired NotificationRepository notifications;
    @Autowired OperationHistoryRepository history;
    @Autowired SupplyService service;

    private static final RequestPostProcessor LOGISTIQUE = user("logistique@test.tn");
    private static final RequestPostProcessor CHEF = user("chef@test.tn");
    private static final RequestPostProcessor AGRI = user("agri@test.tn");
    private String logistiqueId;

    private String insertUser(String email, String role) {
        var doc = new Document("email", email).append("role", role).append("enabled", true);
        if ("FARMER".equals(role)) doc.append("farmerId", new ObjectId());
        mongo.getCollection("users").insertOne(doc);
        return doc.getObjectId("_id").toHexString();
    }

    @BeforeEach
    void setUp() {
        mongo.getCollection("users").deleteMany(new Document());
        supplies.deleteAll();
        tours.deleteAll();
        notifications.deleteAll();
        history.deleteAll();
        logistiqueId = insertUser("logistique@test.tn", "LOGISTICS_MANAGER");
        insertUser("chef@test.tn", "TEAM_LEADER");
        insertUser("agri@test.tn", "FARMER");

        var stop = new Tour.Stop();
        stop.setOrder(1);
        stop.setHarvestRequestId(new ObjectId().toHexString());
        stop.setOrchardId(new ObjectId().toHexString());
        stop.setStatus(StopStatus.PENDING);
        var tour = new Tour();
        tour.setCode("TOUR-001");
        tour.setDate(LocalDate.now().plusDays(1));
        tour.setStatus(TourStatus.PLANNED);
        tour.setStops(List.of(stop));
        tour.setDataOrigin(DataOrigin.SYNTHETIC);
        tours.save(tour);
    }

    private void createNets(int quantity, int minimum) throws Exception {
        mvc.perform(post("/api/supplies").with(LOGISTIQUE).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"item\":\"NET\",\"label\":\"Filets 10 x 5 m\",\"unit\":\"pièce\",\"initialQuantity\":%d,\"minimumStock\":%d}"
                                .formatted(quantity, minimum)))
                .andExpect(status().isCreated());
    }

    private String movement(String type, int quantity, String extra) {
        return "{\"type\":\"%s\",\"quantity\":%d%s}".formatted(type, quantity, extra);
    }

    @Test
    void creationAvecStockInitialTrace() throws Exception {
        createNets(40, 20);

        mvc.perform(get("/api/supplies/SUP-001").with(CHEF))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantityInStock").value(40))
                .andExpect(jsonPath("$.movements[0].type").value("IN"))
                .andExpect(jsonPath("$.movements[0].supplier").value("Stock initial"));
        mvc.perform(get("/api/supplies").with(AGRI)).andExpect(status().isForbidden());
        mvc.perform(post("/api/supplies").with(CHEF).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"item\":\"NET\",\"label\":\"Filets\",\"unit\":\"pièce\",\"initialQuantity\":1,\"minimumStock\":0}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void approvisionnementPuisSortiePourUneTournee() throws Exception {
        createNets(10, 5);

        mvc.perform(post("/api/supplies/SUP-001/movements").with(LOGISTIQUE).contentType(MediaType.APPLICATION_JSON)
                        .content(movement("IN", 30, ",\"supplier\":\"Fournisseur A\"")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantityInStock").value(40));
        mvc.perform(post("/api/supplies/SUP-001/movements").with(CHEF).contentType(MediaType.APPLICATION_JSON)
                        .content(movement("OUT", 8, ",\"tourCode\":\"TOUR-001\"")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantityInStock").value(32))
                .andExpect(jsonPath("$.movements.length()").value(3))
                .andExpect(jsonPath("$.movements[2].tourCode").value("TOUR-001"));
        assertEquals(3, history.count()); // création + 2 mouvements
    }

    @Test
    void sortieRefuseeSiStockInsuffisantOuSansTournee() throws Exception {
        createNets(5, 0);

        mvc.perform(post("/api/supplies/SUP-001/movements").with(CHEF).contentType(MediaType.APPLICATION_JSON)
                        .content(movement("OUT", 6, ",\"tourCode\":\"TOUR-001\"")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail", containsString("Stock insuffisant")));
        mvc.perform(post("/api/supplies/SUP-001/movements").with(CHEF).contentType(MediaType.APPLICATION_JSON)
                        .content(movement("OUT", 1, "")))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/supplies/SUP-001/movements").with(CHEF).contentType(MediaType.APPLICATION_JSON)
                        .content(movement("OUT", 1, ",\"tourCode\":\"TOUR-999\"")))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/supplies/SUP-001/movements").with(CHEF).contentType(MediaType.APPLICATION_JSON)
                        .content(movement("IN", 10, "")))
                .andExpect(status().isForbidden()); // approvisionner = logistique
        assertEquals(5, supplies.findByCode("SUP-001").orElseThrow().getQuantityInStock());
    }

    @Test
    void passageSousLeSeuilPrevientLaLogistiqueUneSeuleFois() throws Exception {
        createNets(12, 10);

        for (int i = 0; i < 2; i++) { // 12 -> 9 (passe sous le seuil) -> 6 (déjà sous le seuil)
            mvc.perform(post("/api/supplies/SUP-001/movements").with(CHEF).contentType(MediaType.APPLICATION_JSON)
                            .content(movement("OUT", 3, ",\"tourCode\":\"TOUR-001\"")))
                    .andExpect(status().isOk());
        }
        assertEquals(1, notifications.countByUserIdAndReadFalse(logistiqueId));
        assertEquals("Stock bas : Filets 10 x 5 m",
                notifications.findByUserIdAndReadFalseOrderByCreatedAtDesc(logistiqueId).getFirst().getTitle());
        mvc.perform(get("/api/supplies/low-stock").with(LOGISTIQUE))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].code").value("SUP-001"));
    }

    @Test
    void modificationDuSeuilAvecVersionPerimeeRefusee() throws Exception {
        createNets(10, 5);
        String body = "{\"label\":\"Filets 10 x 5 m\",\"unit\":\"pièce\",\"minimumStock\":%d,\"version\":0}";

        mvc.perform(put("/api/supplies/SUP-001").with(LOGISTIQUE).contentType(MediaType.APPLICATION_JSON)
                        .content(body.formatted(8)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.minimumStock").value(8))
                .andExpect(jsonPath("$.quantityInStock").value(10));
        mvc.perform(put("/api/supplies/SUP-001").with(LOGISTIQUE).contentType(MediaType.APPLICATION_JSON)
                        .content(body.formatted(3)))
                .andExpect(status().isConflict());
    }

    @Test
    void sortiesSimultaneesToutesComptees() throws Exception {
        createNets(20, 0);
        var chef = new AppUser(new ObjectId().toHexString(), "chef@test.tn", AppUser.TEAM_LEADER, null);
        var out = new SupplyMovementDto(MovementType.OUT, 1, null, null, "TOUR-001");

        try (var pool = Executors.newFixedThreadPool(4)) {
            List<Future<SupplyDto>> jobs = java.util.stream.IntStream.range(0, 4)
                    .mapToObj(i -> pool.submit(() -> service.addMovement("SUP-001", out, chef))).toList();
            for (Future<SupplyDto> job : jobs) job.get();
        }
        var stock = supplies.findByCode("SUP-001").orElseThrow();
        assertEquals(16, stock.getQuantityInStock()); // aucune sortie perdue
        assertEquals(5, stock.getMovements().size());  // stock initial + 4 sorties
    }
}
