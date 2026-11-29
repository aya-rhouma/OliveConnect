package isims.oliveconnect.lot3Test;

import isims.oliveconnect.repository.PressRepository;
import isims.oliveconnect.repository.TourRepository;
import isims.oliveconnect.repository.WeighingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(username = "press@test.tn", roles = {"PRESS_MANAGER"})
class PressApiTests {

    @Autowired MockMvc mvc;
    @Autowired PressRepository presses;
    @Autowired TourRepository tours;
    @Autowired WeighingRepository weighings;

    @BeforeEach
    void clean() {
        presses.deleteAll();
        tours.deleteAll();
        weighings.deleteAll();
    }

    @Test
    void creeUnPressoir() throws Exception {
        mvc.perform(post("/api/presses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                              "code": "PRESS-101",
                              "name": "Pressoir de test",
                              "location": {
                                "type": "Point",
                                "coordinates": [10.76, 34.74]
                              },
                              "capacityKg": 20000,
                              "availableCapacityKg": 12000,
                              "status": "ACTIVE",
                              "openingHours": {
                                "openAt": "07:00",
                                "closeAt": "18:00"
                              }
                            }
                            """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("PRESS-101"))
                .andExpect(jsonPath("$.availableCapacityKg").value(12000))
                .andExpect(jsonPath("$.dataOrigin").value("USER_ENTRY"));
    }

    @Test
    void consulteModifieEtSupprimeUnPressoir() throws Exception {
        createPress();

        mvc.perform(get("/api/presses/PRESS-101"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Pressoir de test"));
        mvc.perform(get("/api/presses").queryParam("status", "ACTIVE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("PRESS-101"));

        mvc.perform(put("/api/presses/PRESS-101")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"name":"Pressoir mis à jour","location":{"type":"Point","coordinates":[10.76,34.74]},
                             "capacityKg":20000,"availableCapacityKg":11000,"status":"MAINTENANCE",
                             "openingHours":{"openAt":"08:00","closeAt":"17:00"}}
                            """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Pressoir mis à jour"))
                .andExpect(jsonPath("$.status").value("MAINTENANCE"));

        mvc.perform(delete("/api/presses/PRESS-101"))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/presses/PRESS-101"))
                .andExpect(status().isNotFound());
    }

    @Test
    void metAJourLaCapaciteDisponibleEtRefuseUneValeurSuperieureAuMaximum() throws Exception {
        createPress();

        mvc.perform(patch("/api/presses/PRESS-101/available-capacity")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"availableCapacityKg\":15000}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableCapacityKg").value(15000));
        mvc.perform(patch("/api/presses/PRESS-101/available-capacity")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"availableCapacityKg\":25000}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void refuseLaSuppressionDUnPressoirUtiliseParUnePesee() throws Exception {
        createPress();
        var press = presses.findByCode("PRESS-101").orElseThrow();
        weighings.save(new isims.oliveconnect.entity.Weighing(null, "WEIGH-101", null, null, null,
                press.getId(), 100, 10, 90, null, null, null, null));

        mvc.perform(delete("/api/presses/PRESS-101"))
                .andExpect(status().isConflict());
    }

    @Test
    @WithMockUser(username = "farmer@test.tn", roles = {"FARMER"})
    void refuseLAccesAuxPressoirsAuxRolesNonAutorises() throws Exception {
        mvc.perform(get("/api/presses")).andExpect(status().isForbidden());
    }

    private void createPress() throws Exception {
        mvc.perform(post("/api/presses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"code":"PRESS-101","name":"Pressoir de test",
                             "location":{"type":"Point","coordinates":[10.76,34.74]},
                             "capacityKg":20000,"availableCapacityKg":12000,"status":"ACTIVE",
                             "openingHours":{"openAt":"07:00","closeAt":"18:00"}}
                            """))
                .andExpect(status().isCreated());
    }
}
