package isims.oliveconnect.lot3Test;

import isims.oliveconnect.entity.Orchard;
import isims.oliveconnect.entity.Press;
import isims.oliveconnect.entity.enums.ImportStatus;
import isims.oliveconnect.repository.ImportJobRepository;
import isims.oliveconnect.repository.OrchardRepository;
import isims.oliveconnect.repository.PressRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Tests MockMvc des imports opérationnels quotidiens T32b et T32c. */
@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(username = "lot3-operational-import@test.tn", roles = {"ADMIN"})
class OperationalImportMockMvcTests {
    @Autowired MockMvc mvc;
    @Autowired OrchardRepository orchards;
    @Autowired PressRepository presses;
    @Autowired ImportJobRepository jobs;

    @BeforeEach
    void clean() {
        orchards.deleteAll();
        presses.deleteAll();
        jobs.deleteAll();
        Orchard orchard = new Orchard();
        orchard.setCode("ORCH-101");
        orchard.setName("Verger de test");
        orchards.save(orchard);
        Press press = new Press();
        press.setCode("PRESS-101");
        press.setName("Pressoir de test");
        press.setCapacityKg(20000);
        press.setAvailableCapacityKg(10000);
        presses.save(press);
    }

    @Test
    void importeLaMaturiteEtRejetteLesNiveauxHorsPlage() throws Exception {
        var csv = csv("orchardCode,maturityLevel\nORCH-101,6\nORCH-101,8\n");

        mvc.perform(multipart("/api/imports/orchard-maturity").file(csv))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.source").value("ORCHARD_MATURITY"))
                .andExpect(jsonPath("$.status").value("PARTIAL"))
                .andExpect(jsonPath("$.readCount").value(2))
                .andExpect(jsonPath("$.updatedCount").value(1))
                .andExpect(jsonPath("$.rejectedCount").value(1))
                .andExpect(jsonPath("$.errors[0]").value(org.hamcrest.Matchers.containsString("0 et 7")));

        assertThat(orchards.findByCode("ORCH-101").orElseThrow().getMaturityLevel()).isEqualTo(6);
        assertThat(jobs.findBySourceOrderByStartedAtDesc("ORCHARD_MATURITY")).hasSize(1);
    }

    @Test
    void importeLaCapaciteDuPressoirEtRejetteUneCapaciteSuperieureAuMaximum() throws Exception {
        var csv = csv("pressCode,availableCapacityKg\nPRESS-101,12500\nPRESS-101,25000\n");

        mvc.perform(multipart("/api/imports/press-capacity").file(csv))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.source").value("PRESS_CAPACITY"))
                .andExpect(jsonPath("$.status").value("PARTIAL"))
                .andExpect(jsonPath("$.readCount").value(2))
                .andExpect(jsonPath("$.updatedCount").value(1))
                .andExpect(jsonPath("$.rejectedCount").value(1))
                .andExpect(jsonPath("$.errors.length()").value(1));

        assertThat(presses.findByCode("PRESS-101").orElseThrow().getAvailableCapacityKg()).isEqualTo(12500);
        assertThat(jobs.findBySourceOrderByStartedAtDesc("PRESS_CAPACITY")).extracting(job -> job.getStatus())
                .containsExactly(ImportStatus.PARTIAL);
    }

    private static MockMultipartFile csv(String content) {
        return new MockMultipartFile("file", "operational.csv", "text/csv", content.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
}
