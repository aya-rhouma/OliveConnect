package isims.oliveconnect;

import isims.oliveconnect.config.MongoConversionsConfig;
import isims.oliveconnect.entity.HarvestRequest;
import isims.oliveconnect.entity.Notification;
import isims.oliveconnect.entity.Resource;
import isims.oliveconnect.entity.Supply;
import isims.oliveconnect.entity.Tour;
import isims.oliveconnect.entity.enums.DataOrigin;
import isims.oliveconnect.entity.enums.HarvestRequestStatus;
import isims.oliveconnect.entity.enums.HarvestRequestType;
import isims.oliveconnect.entity.enums.NotificationType;
import isims.oliveconnect.entity.enums.Priority;
import isims.oliveconnect.entity.enums.ResourceStatus;
import isims.oliveconnect.entity.enums.ResourceType;
import isims.oliveconnect.entity.enums.StopStatus;
import isims.oliveconnect.entity.enums.SupplyItem;
import isims.oliveconnect.entity.enums.TourStatus;
import isims.oliveconnect.repository.HarvestRequestRepository;
import isims.oliveconnect.repository.NotificationRepository;
import isims.oliveconnect.repository.ResourceRepository;
import isims.oliveconnect.repository.SupplyRepository;
import isims.oliveconnect.repository.TourRepository;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * DAO du lot 2 sur un MongoDB local. Base par défaut : oliveconnect_test ; OLIVECONNECT_TEST_MONGO_URI
 * permet de viser une base préparée avec db/init-lot2.js pour vérifier les écritures face au schéma.
 */
@DataMongoTest(properties = "spring.mongodb.uri=${OLIVECONNECT_TEST_MONGO_URI:mongodb://localhost:27017/oliveconnect_test}")
@Import(MongoConversionsConfig.class)
class Lot2RepositoryTests {

    @Autowired HarvestRequestRepository requests;
    @Autowired TourRepository tours;
    @Autowired ResourceRepository resources;
    @Autowired SupplyRepository supplies;
    @Autowired NotificationRepository notifications;
    @Autowired MongoTemplate mongo;

    private static final Instant NOW = Instant.parse("2026-11-25T08:00:00Z");
    private final String orchardId = new ObjectId().toHexString();
    private final String farmerId = new ObjectId().toHexString();

    @BeforeEach
    void clean() {
        // deleteAll conserve les collections et donc leurs validations $jsonSchema éventuelles
        requests.deleteAll();
        tours.deleteAll();
        resources.deleteAll();
        supplies.deleteAll();
        notifications.deleteAll();
    }

    private HarvestRequest request(String code, Priority priority, String desiredDate, HarvestRequestStatus status) {
        var r = new HarvestRequest();
        r.setCode(code);
        r.setOrchardId(orchardId);
        r.setFarmerId(farmerId);
        r.setType(HarvestRequestType.PLANNED);
        r.setPriority(priority);
        r.setDesiredDate(LocalDate.parse(desiredDate));
        r.setEstimatedQuantityKg(1200);
        r.setStatus(status);
        r.setDeclaredAt(NOW);
        r.getStatusHistory().add(new HarvestRequest.StatusChange(HarvestRequestStatus.DECLARED, NOW, null));
        r.setDataOrigin(DataOrigin.USER_ENTRY);
        return requests.save(r);
    }

    private Resource resource(String code, ResourceType type, Double capacityKg) {
        var r = new Resource();
        r.setCode(code);
        r.setType(type);
        r.setName("Ressource " + code);
        r.setStatus(ResourceStatus.AVAILABLE);
        r.setCapacityKg(capacityKg);
        r.setDataOrigin(DataOrigin.SYNTHETIC);
        return resources.save(r);
    }

    @Test
    void demandeStockeeAuFormatDuSchemaMongo() {
        var saved = request("REQ-001", Priority.HIGH, "2026-11-27", HarvestRequestStatus.DECLARED);

        Document raw = mongo.getCollection("harvestRequests").find(new Document("code", "REQ-001")).first();
        assertEquals(1, raw.get("priority"));                                   // rang, pas « HIGH »
        assertInstanceOf(ObjectId.class, raw.get("orchardId"));                 // référence en ObjectId
        assertEquals(Instant.parse("2026-11-27T00:00:00Z"), raw.getDate("desiredDate").toInstant());
        assertEquals(0L, raw.get("version"));

        var reloaded = requests.findByCode("REQ-001").orElseThrow();
        assertEquals(Priority.HIGH, reloaded.getPriority());
        assertEquals(LocalDate.parse("2026-11-27"), reloaded.getDesiredDate());
        assertEquals(saved.getId(), reloaded.getId());
    }

    @Test
    void fileDuResponsableTrieeParPrioriteMetierPuisDate() {
        request("REQ-001", Priority.LOW, "2026-11-26", HarvestRequestStatus.VALIDATED);
        request("REQ-002", Priority.HIGH, "2026-11-30", HarvestRequestStatus.VALIDATED);
        request("REQ-003", Priority.MEDIUM, "2026-11-27", HarvestRequestStatus.DECLARED);
        request("REQ-004", Priority.HIGH, "2026-11-28", HarvestRequestStatus.VALIDATED);
        request("REQ-005", Priority.HIGH, "2026-11-20", HarvestRequestStatus.COMPLETED);

        var queue = requests.findByStatusInOrderByPriorityAscDesiredDateAsc(
                List.of(HarvestRequestStatus.DECLARED, HarvestRequestStatus.VALIDATED));

        assertEquals(List.of("REQ-004", "REQ-002", "REQ-003", "REQ-001"),
                queue.stream().map(HarvestRequest::getCode).toList());
    }

    @Test
    void demandesFiltreesParAgriculteur() {
        request("REQ-001", Priority.LOW, "2026-11-26", HarvestRequestStatus.DECLARED);
        var autre = request("REQ-002", Priority.LOW, "2026-11-26", HarvestRequestStatus.DECLARED);
        autre.setFarmerId(new ObjectId().toHexString());
        requests.save(autre);

        var page = requests.findByFarmerIdOrderByDeclaredAtDesc(farmerId, PageRequest.of(0, 10));
        assertEquals(List.of("REQ-001"), page.getContent().stream().map(HarvestRequest::getCode).toList());
    }

    @Test
    void deuxModificationsConcurrentesDUneRessource() {
        resource("RES-007", ResourceType.TRAILER, 2000.0);
        var vueA = resources.findByCode("RES-007").orElseThrow();
        var vueB = resources.findByCode("RES-007").orElseThrow();

        vueA.setStatus(ResourceStatus.MAINTENANCE);
        resources.save(vueA);
        vueB.setNotes("Réservée pour TOUR-004");

        assertThrows(OptimisticLockingFailureException.class, () -> resources.save(vueB));
    }

    @Test
    void calendrierEtDoubleReservationDUneRessource() {
        var benne = resource("RES-007", ResourceType.TRAILER, 2000.0);
        var ouvrier = resource("RES-001", ResourceType.WORKER, null);
        var demande = request("REQ-001", Priority.MEDIUM, "2026-11-27", HarvestRequestStatus.PLANNED);

        var stop = new Tour.Stop();
        stop.setOrder(1);
        stop.setHarvestRequestId(demande.getId());
        stop.setOrchardId(orchardId);
        stop.setStatus(StopStatus.PENDING);
        var tour = new Tour();
        tour.setCode("TOUR-004");
        tour.setDate(LocalDate.parse("2026-11-27"));
        tour.setStatus(TourStatus.PLANNED);
        tour.setResourceIds(List.of(benne.getId(), ouvrier.getId()));
        tour.setStops(List.of(stop));
        tour.setDataOrigin(DataOrigin.SYNTHETIC);
        tours.save(tour);

        var calendrier = tours.findByResourceIdsContainingAndDateBetweenOrderByDateAsc(
                benne.getId(), LocalDate.parse("2026-11-23"), LocalDate.parse("2026-11-29"));
        assertEquals(List.of("TOUR-004"), calendrier.stream().map(Tour::getCode).toList());

        var conflits = tours.findByDateAndResourceIdsInAndStatusNot(
                LocalDate.parse("2026-11-27"), List.of(benne.getId()), TourStatus.CANCELLED);
        assertEquals(1, conflits.size());
        var autreJour = tours.findByDateAndResourceIdsInAndStatusNot(
                LocalDate.parse("2026-11-28"), List.of(benne.getId()), TourStatus.CANCELLED);
        assertEquals(0, autreJour.size());
    }

    @Test
    void stocksSousLeSeuil() {
        for (var data : List.of(new Object[]{"SUP-001", SupplyItem.NET, 42, 20}, new Object[]{"SUP-002", SupplyItem.VIBRATOR, 3, 4})) {
            var s = new Supply();
            s.setCode((String) data[0]);
            s.setItem((SupplyItem) data[1]);
            s.setLabel("Fourniture " + data[0]);
            s.setUnit("pièce");
            s.setQuantityInStock((int) data[2]);
            s.setMinimumStock((int) data[3]);
            s.setDataOrigin(DataOrigin.SYNTHETIC);
            supplies.save(s);
        }
        assertEquals(List.of("SUP-002"), supplies.findBelowMinimumStock().stream().map(Supply::getCode).toList());
    }

    @Test
    void notificationsNonLuesDUnUtilisateur() {
        String userId = new ObjectId().toHexString();
        for (boolean read : new boolean[]{false, false, true}) {
            var n = new Notification();
            n.setUserId(userId);
            n.setType(NotificationType.REQUEST_STATUS_CHANGED);
            n.setTitle("Demande mise à jour");
            n.setMessage("Votre demande a changé de statut.");
            n.setRead(read);
            n.setCreatedAt(NOW);
            notifications.save(n);
        }
        assertEquals(2, notifications.countByUserIdAndReadFalse(userId));
        assertEquals(3, notifications.findByUserIdOrderByCreatedAtDesc(userId, PageRequest.of(0, 20)).getTotalElements());
    }
}
