package isims.oliveconnect;

import isims.oliveconnect.entity.Resource;
import isims.oliveconnect.entity.Tour;
import isims.oliveconnect.entity.enums.DataOrigin;
import isims.oliveconnect.entity.enums.ResourceStatus;
import isims.oliveconnect.entity.enums.ResourceType;
import isims.oliveconnect.entity.enums.StopStatus;
import isims.oliveconnect.entity.enums.TourStatus;
import isims.oliveconnect.repository.ResourceRepository;
import isims.oliveconnect.repository.TourRepository;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** API des ressources (T25) sur MongoDB local (base oliveconnect_test, cf. src/test/resources). */
@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(username = "logistique@test.tn")
class ResourceApiTests {

    @Autowired MockMvc mvc;
    @Autowired ResourceRepository resources;
    @Autowired TourRepository tours;

    private static final LocalDate IN_3_DAYS = LocalDate.now(ZoneId.of("Africa/Tunis")).plusDays(3);

    @BeforeEach
    void clean() {
        tours.deleteAll();
        resources.deleteAll();
    }

    private Resource resource(String code, ResourceType type, ResourceStatus status) {
        var r = new Resource();
        r.setCode(code);
        r.setType(type);
        r.setName("Ressource " + code);
        r.setStatus(status);
        r.setCapacityKg(type == ResourceType.TRAILER ? 2000.0 : null);
        r.setDataOrigin(DataOrigin.SYNTHETIC);
        return resources.save(r);
    }

    private void tour(String code, LocalDate date, TourStatus status, Resource... used) {
        var stop = new Tour.Stop();
        stop.setOrder(1);
        stop.setHarvestRequestId(new ObjectId().toHexString());
        stop.setOrchardId(new ObjectId().toHexString());
        stop.setStatus(StopStatus.PENDING);
        var t = new Tour();
        t.setCode(code);
        t.setDate(date);
        t.setStatus(status);
        t.setResourceIds(List.of(used).stream().map(Resource::getId).toList());
        t.setStops(List.of(stop));
        t.setDataOrigin(DataOrigin.SYNTHETIC);
        tours.save(t);
    }

    @Test
    void creationAttribueUnCodeSequentiel() throws Exception {
        resource("RES-009", ResourceType.WORKER, ResourceStatus.AVAILABLE);

        mvc.perform(post("/api/resources").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"TRAILER\",\"name\":\"Benne B-04\",\"capacityKg\":2500}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/resources/RES-010"))
                .andExpect(jsonPath("$.code").value("RES-010"))
                .andExpect(jsonPath("$.status").value("AVAILABLE"))
                .andExpect(jsonPath("$.version").value(0))
                .andExpect(jsonPath("$.dataOrigin").value("USER_ENTRY"));
    }

    @Test
    void benneSansCapaciteRefusee() throws Exception {
        mvc.perform(post("/api/resources").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"TRAILER\",\"name\":\"Benne sans capacité\"}"))
                .andExpect(status().isBadRequest());
        assertEquals(0, resources.count());
    }

    @Test
    void modificationAvecVersionPerimeeRefusee() throws Exception {
        resource("RES-001", ResourceType.WORKER, ResourceStatus.AVAILABLE);
        String body = "{\"name\":\"Ouvrier 01\",\"status\":\"AVAILABLE\",\"phone\":\"+216 20 000 001\",\"version\":%d}";

        // 1er écran : lit la version 0 et enregistre -> version 1
        mvc.perform(put("/api/resources/RES-001").contentType(MediaType.APPLICATION_JSON).content(body.formatted(0)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(1));
        // 2e écran : avait lu la version 0 lui aussi -> refusé au lieu d'écraser
        mvc.perform(put("/api/resources/RES-001").contentType(MediaType.APPLICATION_JSON)
                        .content(body.formatted(0).replace("Ouvrier 01", "Écrasement")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Conflit de version"));

        assertEquals("Ouvrier 01", resources.findByCode("RES-001").orElseThrow().getName());
    }

    @Test
    void disponibiliteExclutLesRessourcesDejaPrisesCeJourLa() throws Exception {
        var prise = resource("RES-001", ResourceType.WORKER, ResourceStatus.AVAILABLE);
        resource("RES-002", ResourceType.WORKER, ResourceStatus.AVAILABLE);
        resource("RES-003", ResourceType.WORKER, ResourceStatus.MAINTENANCE);
        var annulee = resource("RES-004", ResourceType.WORKER, ResourceStatus.AVAILABLE);
        resource("RES-005", ResourceType.TRAILER, ResourceStatus.AVAILABLE);
        tour("TOUR-010", IN_3_DAYS, TourStatus.PLANNED, prise);
        tour("TOUR-011", IN_3_DAYS, TourStatus.CANCELLED, annulee);

        mvc.perform(get("/api/resources/available").param("date", IN_3_DAYS.toString()).param("type", "WORKER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].code").value("RES-002"))
                .andExpect(jsonPath("$[1].code").value("RES-004"));
        // le lendemain, RES-001 est de nouveau libre
        mvc.perform(get("/api/resources/available").param("date", IN_3_DAYS.plusDays(1).toString()).param("type", "WORKER"))
                .andExpect(jsonPath("$.length()").value(3));
    }

    @Test
    void ressourcePrevueDansUneTourneeNePeutPasPasserEnMaintenance() throws Exception {
        var benne = resource("RES-007", ResourceType.TRAILER, ResourceStatus.AVAILABLE);
        tour("TOUR-012", IN_3_DAYS, TourStatus.PLANNED, benne);

        mvc.perform(put("/api/resources/RES-007").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Benne B-01\",\"status\":\"MAINTENANCE\",\"capacityKg\":2000,\"version\":0}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail", containsString("TOUR-012")));
    }

    @Test
    void suppression() throws Exception {
        var utilisee = resource("RES-001", ResourceType.TRACTOR, ResourceStatus.AVAILABLE);
        resource("RES-002", ResourceType.TRACTOR, ResourceStatus.AVAILABLE);
        tour("TOUR-001", IN_3_DAYS.minusDays(30), TourStatus.COMPLETED, utilisee);

        mvc.perform(delete("/api/resources/RES-001")).andExpect(status().isConflict()); // historique conservé
        mvc.perform(delete("/api/resources/RES-002")).andExpect(status().isNoContent());
        mvc.perform(get("/api/resources/RES-002")).andExpect(status().isNotFound());
        assertTrue(resources.findByCode("RES-001").isPresent());
    }

    @Test
    void listeFiltreeParTypeEtStatut() throws Exception {
        resource("RES-002", ResourceType.WORKER, ResourceStatus.AVAILABLE);
        resource("RES-001", ResourceType.WORKER, ResourceStatus.UNAVAILABLE);
        resource("RES-003", ResourceType.TRACTOR, ResourceStatus.AVAILABLE);

        mvc.perform(get("/api/resources").param("type", "WORKER"))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].code").value("RES-001"));
        mvc.perform(get("/api/resources").param("type", "WORKER").param("status", "AVAILABLE"))
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void calendrierDesRessourcesSurUnePeriode() throws Exception {
        var ouvrier = resource("RES-001", ResourceType.WORKER, ResourceStatus.AVAILABLE);
        resource("RES-002", ResourceType.WORKER, ResourceStatus.MAINTENANCE);
        var benne = resource("RES-003", ResourceType.TRAILER, ResourceStatus.AVAILABLE);
        tour("TOUR-010", IN_3_DAYS, TourStatus.PLANNED, ouvrier, benne);
        tour("TOUR-011", IN_3_DAYS.plusDays(5), TourStatus.CANCELLED, ouvrier);   // annulée : absente
        tour("TOUR-012", IN_3_DAYS.plusDays(10), TourStatus.COMPLETED, ouvrier);
        tour("TOUR-013", IN_3_DAYS.plusDays(11), TourStatus.PLANNED, ouvrier);    // hors période

        // bornes incluses : TOUR-010 (from) et TOUR-012 (to) apparaissent
        mvc.perform(get("/api/resources/calendar").param("from", IN_3_DAYS.toString())
                        .param("to", IN_3_DAYS.plusDays(10).toString()).param("type", "WORKER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].code").value("RES-001"))
                .andExpect(jsonPath("$[0].bookings.length()").value(2))
                .andExpect(jsonPath("$[0].bookings[0].tourCode").value("TOUR-010"))
                .andExpect(jsonPath("$[0].bookings[0].date").value(IN_3_DAYS.toString()))
                .andExpect(jsonPath("$[0].bookings[0].stopCount").value(1))
                .andExpect(jsonPath("$[0].bookings[1].tourCode").value("TOUR-012"))
                .andExpect(jsonPath("$[0].bookings[1].tourStatus").value("COMPLETED"))
                .andExpect(jsonPath("$[1].code").value("RES-002"))
                .andExpect(jsonPath("$[1].status").value("MAINTENANCE"))
                .andExpect(jsonPath("$[1].bookings.length()").value(0));
    }

    @Test
    void calendrierDUneRessourceEtPeriodeInvalide() throws Exception {
        var benne = resource("RES-007", ResourceType.TRAILER, ResourceStatus.AVAILABLE);
        tour("TOUR-020", IN_3_DAYS, TourStatus.IN_PROGRESS, benne);

        mvc.perform(get("/api/resources/RES-007/calendar").param("from", IN_3_DAYS.minusDays(1).toString())
                        .param("to", IN_3_DAYS.plusDays(1).toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookings[0].tourCode").value("TOUR-020"));
        mvc.perform(get("/api/resources/RES-007/calendar").param("from", IN_3_DAYS.toString())
                        .param("to", IN_3_DAYS.minusDays(1).toString()))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/resources/calendar").param("from", IN_3_DAYS.toString())
                        .param("to", IN_3_DAYS.plusDays(200).toString()))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/resources/RES-999/calendar").param("from", IN_3_DAYS.toString())
                        .param("to", IN_3_DAYS.toString()))
                .andExpect(status().isNotFound());
    }
}
