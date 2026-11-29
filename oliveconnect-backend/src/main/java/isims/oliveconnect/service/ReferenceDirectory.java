package isims.oliveconnect.service;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Lecture des références d'autres lots qui n'ont pas encore d'entité Java dans main
 * (orchards et farmers du lot 1). Provisoire, comme UserDirectory : à remplacer par les
 * repositories du lot 1 quand ils existeront.
 */
@Component
public class ReferenceDirectory {

    /** Verger vu par le lot 2 : de quoi vérifier le propriétaire et recopier farmerId. */
    public record OrchardRef(String id, String code, String name, String farmerId) {}

    private final MongoTemplate mongo;

    public ReferenceDirectory(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    public Optional<OrchardRef> findOrchardByCode(String code) {
        Query query = Query.query(Criteria.where("code").is(code));
        query.fields().include("_id", "code", "name", "farmerId");
        return Optional.ofNullable(mongo.findOne(query, Document.class, "orchards"))
                .filter(d -> d.getObjectId("farmerId") != null)
                .map(d -> new OrchardRef(d.getObjectId("_id").toHexString(), d.getString("code"),
                        d.getString("name"), d.getObjectId("farmerId").toHexString()));
    }

    public List<OrchardRef> findOrchardsByFarmerId(String farmerId) {
        if (!ObjectId.isValid(farmerId)) return List.of();
        Query query = Query.query(Criteria.where("farmerId").is(new ObjectId(farmerId)));
        query.fields().include("_id", "code", "name", "farmerId");
        return mongo.find(query, Document.class, "orchards").stream()
                .map(d -> new OrchardRef(d.getObjectId("_id").toHexString(), d.getString("code"),
                        d.getString("name"), d.getObjectId("farmerId").toHexString())).toList();
    }

    public String codeById(String collection, String id) {
        if (!ObjectId.isValid(id)) return null;
        Query query = Query.query(Criteria.where("_id").is(new ObjectId(id)));
        query.fields().include("code");
        Document document = mongo.findOne(query, Document.class, collection);
        return document == null ? null : document.getString("code");
    }

    /** Codes métier (ORCH-001, FARM-001...) d'une collection à partir des ids, en une requête. */
    public Map<String, String> codesByIds(String collection, Collection<String> ids) {
        List<ObjectId> objectIds = ids.stream().filter(Objects::nonNull).filter(ObjectId::isValid)
                .distinct().map(ObjectId::new).toList();
        if (objectIds.isEmpty()) return Map.of();
        Query query = Query.query(Criteria.where("_id").in(objectIds));
        query.fields().include("_id", "code");
        return mongo.find(query, Document.class, collection).stream()
                .filter(d -> d.getString("code") != null)
                .collect(Collectors.toMap(d -> d.getObjectId("_id").toHexString(), d -> d.getString("code")));
    }
}
