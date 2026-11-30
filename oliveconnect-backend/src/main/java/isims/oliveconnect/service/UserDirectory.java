package isims.oliveconnect.service;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

import isims.oliveconnect.security.AppUser;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Lecture minimale de la collection users (lot 1) pour trouver les destinataires des notifications.
 * Provisoire : quand l'entité User et son repository du lot 1 seront dans main, seul ce composant
 * sera à adapter ; NotificationService et le contrôleur n'en dépendent qu'à travers lui.
 */
@Component
public class UserDirectory {

    private static final String USERS = "users";
    private final MongoTemplate mongo;

    public UserDirectory(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    /** Compte actif associé à un agriculteur (users.farmerId, index unique du lot 1). */
    public Optional<String> findUserIdByFarmerId(String farmerId) {
        if (!isObjectId(farmerId)) return Optional.empty();
        return findIds(Criteria.where("farmerId").is(new ObjectId(farmerId))).stream().findFirst();
    }

    /** Comptes actifs ayant un rôle (ex. COLLECTION_MANAGER pour les alertes). */
    public List<String> findUserIdsByRole(String role) {
        return findIds(Criteria.where("role").is(role));
    }

    /** Email et nom complet des comptes actifs d'un rôle (ex. choix du chef d'équipe d'une tournée). */
    public List<Map.Entry<String, String>> findActiveContactsByRole(String role) {
        Query query = Query.query(Criteria.where("role").is(role).and("enabled").is(true))
                .with(org.springframework.data.domain.Sort.by("fullName"));
        query.fields().include("email", "fullName");
        return mongo.find(query, Document.class, USERS).stream()
                .map(d -> Map.entry(d.getString("email"), d.getString("fullName") == null ? d.getString("email") : d.getString("fullName")))
                .toList();
    }

    /** Compte actif correspondant à l'identifiant de connexion (email). */
    public Optional<String> findUserIdByEmail(String email) {
        if (email == null || email.isBlank()) return Optional.empty();
        return findIds(Criteria.where("email").is(email)).stream().findFirst();
    }

    /** Compte actif complet (id, rôle, farmerId) correspondant à l'email de connexion. */
    public Optional<AppUser> findActiveUserByEmail(String email) {
        if (email == null || email.isBlank()) return Optional.empty();
        Query query = Query.query(Criteria.where("email").is(email).and("enabled").is(true));
        query.fields().include("_id", "email", "role", "farmerId");
        return Optional.ofNullable(mongo.findOne(query, Document.class, USERS)).map(d -> new AppUser(
                d.getObjectId("_id").toHexString(), d.getString("email"), d.getString("role"),
                d.getObjectId("farmerId") == null ? null : d.getObjectId("farmerId").toHexString()));
    }

    /** Emails des comptes à partir de leurs ids (historique des statuts). */
    public Map<String, String> emailsByIds(Collection<String> userIds) {
        List<ObjectId> ids = userIds.stream().filter(UserDirectory::isObjectId).distinct().map(ObjectId::new).toList();
        if (ids.isEmpty()) return Map.of();
        Query query = Query.query(Criteria.where("_id").in(ids));
        query.fields().include("_id", "email");
        return mongo.find(query, Document.class, USERS).stream().collect(Collectors.toMap(
                d -> d.getObjectId("_id").toHexString(), d -> d.getString("email")));
    }

    public boolean isActiveUser(String userId) {
        return isObjectId(userId) && !findIds(Criteria.where("_id").is(new ObjectId(userId))).isEmpty();
    }

    private static boolean isObjectId(String value) {
        return value != null && ObjectId.isValid(value);
    }

    private List<String> findIds(Criteria criteria) {
        Query query = Query.query(criteria.and("enabled").is(true));
        query.fields().include("_id");
        return mongo.find(query, Document.class, USERS).stream()
                .map(d -> d.getObjectId("_id").toHexString())
                .toList();
    }
}
