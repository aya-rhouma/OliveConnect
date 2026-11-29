package isims.oliveconnect.lot3Test;

import isims.oliveconnect.entity.Alert;
import isims.oliveconnect.entity.HarvestRequest;
import isims.oliveconnect.entity.Tour;
import isims.oliveconnect.entity.Weighing;
import isims.oliveconnect.entity.enums.AlertStatus;
import isims.oliveconnect.entity.enums.HarvestRequestStatus;
import isims.oliveconnect.entity.enums.TourStatus;
import isims.oliveconnect.repository.AlertRepository;
import isims.oliveconnect.repository.HarvestRequestRepository;
import isims.oliveconnect.repository.TourRepository;
import isims.oliveconnect.repository.WeighingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Tests MockMvc des indicateurs du tableau de bord calculés par agrégation MongoDB. */
@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(username = "dashboard@test.tn", roles = {"ADMIN"})
class DashboardMockMvcTests {
    @Autowired MockMvc mvc;
    @Autowired HarvestRequestRepository harvestRequests;
    @Autowired TourRepository tours;
    @Autowired WeighingRepository weighings;
    @Autowired AlertRepository alerts;

    @BeforeEach
    void prepareData() {
        harvestRequests.deleteAll();
        tours.deleteAll();
        weighings.deleteAll();
        alerts.deleteAll();

        HarvestRequest pending = new HarvestRequest();
        pending.setCode("HR-DASH-1");
        pending.setStatus(HarvestRequestStatus.VALIDATED);
        pending.setEstimatedQuantityKg(1200);
        harvestRequests.save(pending);
        HarvestRequest completed = new HarvestRequest();
        completed.setCode("HR-DASH-2");
        completed.setStatus(HarvestRequestStatus.COMPLETED);
        completed.setEstimatedQuantityKg(500);
        harvestRequests.save(completed);

        Tour active = new Tour();
        active.setCode("TOUR-DASH-1");
        active.setStatus(TourStatus.IN_PROGRESS);
        tours.save(active);
        Tour completedTour = new Tour();
        completedTour.setCode("TOUR-DASH-2");
        completedTour.setStatus(TourStatus.COMPLETED);
        tours.save(completedTour);

        weighings.save(new Weighing(null, "WEIGH-DASH-1", null, null, null, null,
                900, 100, 800, null, null, null, null));

        Alert open = new Alert();
        open.setCode("ALERT-DASH-1");
        open.setStatus(AlertStatus.OPEN);
        alerts.save(open);
        Alert resolved = new Alert();
        resolved.setCode("ALERT-DASH-2");
        resolved.setStatus(AlertStatus.RESOLVED);
        alerts.save(resolved);
    }

    @Test
    void retourneLesIndicateursCalculesParLesPipelinesAgreges() throws Exception {
        mvc.perform(get("/api/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.harvestRequestCount").value(2))
                .andExpect(jsonPath("$.pendingHarvestRequestCount").value(1))
                .andExpect(jsonPath("$.completedHarvestRequestCount").value(1))
                .andExpect(jsonPath("$.estimatedHarvestKg").value(1700))
                .andExpect(jsonPath("$.tourCount").value(2))
                .andExpect(jsonPath("$.activeTourCount").value(1))
                .andExpect(jsonPath("$.completedTourCount").value(1))
                .andExpect(jsonPath("$.weighingCount").value(1))
                .andExpect(jsonPath("$.netWeightKg").value(800))
                .andExpect(jsonPath("$.openAlertCount").value(1));
    }
}
