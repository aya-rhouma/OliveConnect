package isims.oliveconnect;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Date;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Les API du lot 2 avec la vraie connexion du lot 1 (POST /api/auth/login puis jeton Bearer),
 * sans utilisateur simulé : vérifie que CurrentUserService retrouve bien le compte du jeton.
 */
@SpringBootTest
@AutoConfigureMockMvc
class Lot2JwtIntegrationTests {

    @Autowired MockMvc mvc;
    @Autowired MongoTemplate mongo;
    @Autowired PasswordEncoder passwordEncoder;

    @BeforeEach
    void setUp() {
        mongo.getCollection("users").deleteMany(new Document());
        mongo.getCollection("supplies").deleteMany(new Document());
        Date now = new Date();
        mongo.getCollection("users").insertOne(new Document("_id", new ObjectId())
                .append("code", "USER-900").append("email", "logistique@test.tn")
                .append("passwordHash", passwordEncoder.encode("Olive@2026"))
                .append("fullName", "Responsable logistique").append("role", "LOGISTICS_MANAGER")
                .append("enabled", true).append("dataOrigin", "SYNTHETIC")
                .append("createdAt", now).append("updatedAt", now));
    }

    private String login() throws Exception {
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"logistique@test.tn\",\"password\":\"Olive@2026\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        Matcher m = Pattern.compile("\"token\"\\s*:\\s*\"([^\"]+)\"").matcher(body);
        assertTrue(m.find(), "jeton absent de la réponse : " + body);
        return m.group(1);
    }

    @Test
    void lesApiDuLot2AcceptentLeJetonDuLot1() throws Exception {
        String bearer = "Bearer " + login();

        mvc.perform(get("/api/notifications/unread-count").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unread").value(0));
        // écriture réservée au responsable logistique : le rôle vient bien du compte du jeton
        mvc.perform(post("/api/supplies").header(HttpHeaders.AUTHORIZATION, bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"item\":\"NET\",\"label\":\"Filets\",\"unit\":\"pièce\",\"initialQuantity\":5,\"minimumStock\":1}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("SUP-001"));
    }

    @Test
    void sansJetonOuAvecUnFauxJetonRefuse() throws Exception {
        mvc.perform(get("/api/supplies")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/supplies").header(HttpHeaders.AUTHORIZATION, "Bearer faux.jeton.jwt"))
                .andExpect(status().isUnauthorized());
    }
}
