package isims.oliveconnect.lot1Test;

import com.jayway.jsonpath.JsonPath;
import isims.oliveconnect.entity.User;
import isims.oliveconnect.entity.enums.DataOrigin;
import isims.oliveconnect.entity.enums.Role;
import isims.oliveconnect.repository.UserRepository;
import isims.oliveconnect.service.Lot1Support;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Socle des tests d'API du lot 1 (T59). Ces tests utilisent de VRAIS jetons JWT (connexion par l'API) :
 * @WithMockUser ne convient pas, car FarmerAccess attend un AuthUser comme principal.
 *
 * Chaque classe crée son propre administrateur et ses propres données (suffixe unique « run »), puis
 * supprime exactement ce qu'elle a créé : aucun deleteAll, les données de démonstration restent intactes.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
abstract class Lot1ApiTestSupport {

    static final String PASSWORD = "Test@2026-lot1";

    @Autowired protected MockMvc mvc;
    @Autowired protected ObjectMapper mapper;
    @Autowired protected UserRepository users;
    @Autowired protected PasswordEncoder encoder;
    @Autowired protected MongoTemplate mongo;

    /** Identifiant propre à cette classe de test : évite tout conflit avec les données existantes. */
    protected final String run = UUID.randomUUID().toString().substring(0, 8);

    protected String adminEmail;
    protected String adminCode;
    protected String adminToken;

    /** collection -> codes créés (les comptes sont suivis par e-mail). */
    private final Map<String, Set<String>> created = new LinkedHashMap<>();

    protected record Ref(String id, String code) {
    }

    // ------------------------------------------------------------------ cycle de vie

    @BeforeAll
    void createAdministrator() throws Exception {
        adminEmail = "lot1-" + run + "-admin@test.tn";
        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        User admin = new User();
        admin.setCode(Lot1Support.newCode(Lot1Support.USER));
        admin.setEmail(adminEmail);
        admin.setPasswordHash(encoder.encode(PASSWORD));
        admin.setFullName("Admin Test " + run);
        admin.setRole(Role.ADMIN);
        admin.setEnabled(true);
        admin.setDataOrigin(DataOrigin.USER_ENTRY);
        admin.setCreatedAt(now);
        admin.setUpdatedAt(now);
        users.insert(admin);
        adminCode = admin.getCode();
        trackUser(adminEmail);
        adminToken = login(adminEmail, PASSWORD);
    }

    @AfterAll
    void removeCreatedData() {
        for (Map.Entry<String, Set<String>> entry : created.entrySet()) {
            String field = "users".equals(entry.getKey()) ? "email" : "code";
            remove(entry.getKey(), field, entry.getValue());
        }
        // notifications ALERT_CREATED générées par les alertes de test
        remove("notifications", "entityCode", created.getOrDefault("alerts", Set.of()));
    }

    private void remove(String collection, String field, Set<String> values) {
        if (!values.isEmpty()) {
            mongo.remove(new Query(Criteria.where(field).in(values)), collection);
        }
    }

    // ------------------------------------------------------------------ suivi des données créées

    protected void track(String collection, String code) {
        created.computeIfAbsent(collection, k -> new LinkedHashSet<>()).add(code);
    }

    protected void trackUser(String email) {
        track("users", email);
    }

    // ------------------------------------------------------------------ appels HTTP

    private MockHttpServletRequestBuilder withAuth(MockHttpServletRequestBuilder builder, String token) {
        return token == null ? builder : builder.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    protected ResultActions getAs(String token, String url) throws Exception {
        return mvc.perform(withAuth(MockMvcRequestBuilders.get(url), token));
    }

    protected ResultActions deleteAs(String token, String url) throws Exception {
        return mvc.perform(withAuth(MockMvcRequestBuilders.delete(url), token));
    }

    protected ResultActions postAs(String token, String url, Object body) throws Exception {
        return mvc.perform(withAuth(MockMvcRequestBuilders.post(url), token)
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(body)));
    }

    protected ResultActions patchAs(String token, String url, Object body) throws Exception {
        return mvc.perform(withAuth(MockMvcRequestBuilders.patch(url), token)
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(body)));
    }

    protected <T> T json(ResultActions result, String path) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), path);
    }

    // ------------------------------------------------------------------ authentification

    protected ResultActions rawLogin(String email, String password) throws Exception {
        return postAs(null, "/api/auth/login", Map.of("email", email, "password", password));
    }

    protected String login(String email, String password) throws Exception {
        return json(rawLogin(email, password).andExpect(status().isOk()), "$.token");
    }

    // ------------------------------------------------------------------ jeux de données (créés par l'administrateur)

    protected Map<String, Object> farmerBody(String label) {
        return Map.of("firstName", "Test", "lastName", label + "-" + run, "phone", "+21620009999",
                "address", Map.of("governorate", "Sfax", "delegation", "Sfax Ville"));
    }

    protected Ref createFarmer(String label) throws Exception {
        ResultActions r = postAs(adminToken, "/api/farmers", farmerBody(label)).andExpect(status().isCreated());
        Ref ref = new Ref(json(r, "$.id"), json(r, "$.code"));
        track("farmers", ref.code());
        return ref;
    }

    /** Compte de test (mot de passe PASSWORD) ; farmerId obligatoire seulement pour le rôle FARMER. */
    protected String createUser(String role, String farmerId, String label) throws Exception {
        String email = "lot1-" + run + "-" + label + "@test.tn";
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("email", email);
        body.put("password", PASSWORD);
        body.put("fullName", "Compte " + label);
        body.put("role", role);
        if (farmerId != null) {
            body.put("farmerId", farmerId);
        }
        postAs(adminToken, "/api/users", body).andExpect(status().isCreated());
        trackUser(email);
        return email;
    }

    protected Map<String, Object> varietyBody(String label) {
        return Map.of("name", "TestVar-" + label + "-" + run, "usage", "OIL");
    }

    protected Ref createVariety(String label) throws Exception {
        ResultActions r = postAs(adminToken, "/api/varieties", varietyBody(label)).andExpect(status().isCreated());
        Ref ref = new Ref(json(r, "$.id"), json(r, "$.code"));
        track("varieties", ref.code());
        return ref;
    }

    /** Verger de 2 parcelles : 2,5 + 1,5 ha = 4 ha ; 100 + 50 = 150 arbres ; position au centre de Sfax. */
    protected Map<String, Object> orchardBody(String farmerId, String varietyId, String label) {
        return Map.of(
                "farmerId", farmerId,
                "name", "Verger " + label + " " + run,
                "delegation", "Sfax Ville",
                "location", Map.of("longitude", 10.7603, "latitude", 34.7406),
                "parcels", List.of(parcel("P1", 2.5, 100, varietyId), parcel("P2", 1.5, 50, varietyId)),
                "maturityLevel", 3);
    }

    protected Map<String, Object> parcel(String code, double areaHa, int trees, String varietyId) {
        return Map.of("parcelCode", code, "areaHa", areaHa, "treeCount", trees, "varietyId", varietyId,
                "plantationYear", 2015, "irrigation", "RAINFED");
    }

    protected Ref createOrchard(String farmerId, String varietyId, String label) throws Exception {
        ResultActions r = postAs(adminToken, "/api/orchards", orchardBody(farmerId, varietyId, label))
                .andExpect(status().isCreated());
        Ref ref = new Ref(json(r, "$.id"), json(r, "$.code"));
        track("orchards", ref.code());
        return ref;
    }

    protected Map<String, Object> alertBody(String orchardRef) {
        return Map.of("orchardId", orchardRef, "type", "PEST_DISEASE", "severity", "HIGH",
                "description", "Mouche de l'olive constatée (test " + run + ")",
                "location", Map.of("longitude", 10.7603, "latitude", 34.7406));
    }
}
