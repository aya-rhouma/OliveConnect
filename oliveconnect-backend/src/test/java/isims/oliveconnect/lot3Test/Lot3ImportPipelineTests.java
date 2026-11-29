package isims.oliveconnect.lot3Test;

import isims.oliveconnect.repository.AgricultureStatisticRepository;
import isims.oliveconnect.repository.ImportJobRepository;
import isims.oliveconnect.repository.WeatherObservationRepository;
import isims.oliveconnect.service.NasaPowerImportService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Import commun T23, mapper Open Data T35, journal NASA POWER T32. */
@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(username = "lot3-import@test.tn", roles = {"ADMIN"})
class Lot3ImportPipelineTests {
    @Autowired MockMvc mvc;
    @Autowired AgricultureStatisticRepository statistics;
    @Autowired ImportJobRepository jobs;
    @Autowired WeatherObservationRepository weather;
    @Autowired NasaPowerImportService nasaPower;

    @BeforeEach
    void cleanImportCollections() {
        statistics.deleteAll();
        jobs.deleteAll();
        weather.deleteAll();
    }

    @Test
    void csvCommunCreeUnImportJobEtUpsertLaMemeStatistique() throws Exception {
        String csv = "territory,territoryLevel,indicator,year,value,unit,source,sourceDataset,dataOrigin\n"
                + "Sfax,GOVERNORATE,OLIVE_OIL_PRODUCTION,2025,82000,tonnes,INS,DEMO-2025,INS\n";

        mvc.perform(multipart("/api/imports/agriculture-statistics")
                        .file(csvFile(csv)).param("triggeredBy", "lot3-test"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.source").value("agriculture-statistics-csv"))
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.insertedCount").value(1))
                .andExpect(jsonPath("$.updatedCount").value(0));

        mvc.perform(multipart("/api/imports/agriculture-statistics")
                        .file(csvFile(csv)).param("triggeredBy", "lot3-test"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.insertedCount").value(0))
                .andExpect(jsonPath("$.updatedCount").value(1));

        assertThat(statistics.count()).isEqualTo(1);
        assertThat(jobs.findBySourceOrderByStartedAtDesc("agriculture-statistics-csv")).hasSize(2);
    }

    @Test
    void csvCommunJournaliseLeRejetEtRenvoieUnImportPartiel() throws Exception {
        String csv = "territory,territoryLevel,indicator,year,value,unit,source,sourceDataset,dataOrigin\n"
                + "Sfax,GOVERNORATE,OLIVE_OIL_PRODUCTION,2025,82000,tonnes,INS,DEMO-2025,INS\n"
                + "Sfax,GOVERNORATE,OLIVE_HARVESTED_AREA,1800,74000,hectares,INS,DEMO-2025,INS\n";

        mvc.perform(multipart("/api/imports/agriculture-statistics")
                        .file(csvFile(csv)).param("triggeredBy", "lot3-test"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PARTIAL"))
                .andExpect(jsonPath("$.readCount").value(2))
                .andExpect(jsonPath("$.insertedCount").value(1))
                .andExpect(jsonPath("$.rejectedCount").value(1))
                .andExpect(jsonPath("$.errors.length()").value(1));

        assertThat(statistics.count()).isEqualTo(1);
        assertThat(jobs.findBySourceOrderByStartedAtDesc("agriculture-statistics-csv").getFirst()
                .getRejectedCount()).isEqualTo(1);
    }

    @Test
    void openDataMappeLesColonnesDuPortailEtForceOrigineOpenData() throws Exception {
        String csv = "Region,Niveau,Indicateur,Annee,Production\n"
                + "Sfax,GOVERNORATE,OLIVE_OIL_PRODUCTION,2025,82000\n";
        var mapping = new MockMultipartFile("mapping", "mapping.json", MediaType.APPLICATION_JSON_VALUE,
                """
                {"dataset":"INS-OLIVE-2025","unit":"tonnes","columns":{
                  "territory":"Region","territoryLevel":"Niveau","indicator":"Indicateur",
                  "year":"Annee","value":"Production"
                }}
                """.getBytes(java.nio.charset.StandardCharsets.UTF_8));

        mvc.perform(multipart("/api/imports/agriculture-statistics/open-data")
                        .file(csvFile(csv)).file(mapping).param("triggeredBy", "lot3-test"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.source").value("OPEN_DATA_TN"))
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.insertedCount").value(1));

        var imported = statistics.findBySourceAndSourceDatasetAndTerritoryAndIndicatorAndYear(
                "OPEN_DATA_TN", "INS-OLIVE-2025", "Sfax", "OLIVE_OIL_PRODUCTION", 2025).orElseThrow();
        assertThat(imported.getUnit()).isEqualTo("tonnes");
        assertThat(imported.getDataOrigin().name()).isEqualTo("OPEN_DATA_TN");
    }

    @Test
    void nasaPowerRejetteUnePeriodeInvalideEtConserveLeJournal() {
        var job = nasaPower.importPeriod(LocalDate.parse("2026-11-10"), LocalDate.parse("2026-11-09"));

        assertThat(job.source()).isEqualTo("NASA_POWER");
        assertThat(job.status().name()).isEqualTo("FAILED");
        assertThat(job.rejectedCount()).isEqualTo(1);
        assertThat(jobs.findBySourceOrderByStartedAtDesc("NASA_POWER")).hasSize(1);
    }

    private static MockMultipartFile csvFile(String content) {
        return new MockMultipartFile("file", "lot3.csv", "text/csv",
                content.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
}
