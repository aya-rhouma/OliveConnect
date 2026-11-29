package isims.oliveconnect.repository;

import isims.oliveconnect.entity.Orchard;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.geo.Distance;
import org.springframework.data.geo.Point;
import java.util.List;
import java.util.Optional;

public interface OrchardRepository extends MongoRepository<Orchard, ObjectId> {

    Optional<Orchard> findByCode(String code);

    boolean existsByCode(String code);

    /** Dernier code attribué (le code est complété sur 3 chiffres : le tri alphabétique suffit). */
    Optional<Orchard> findTopByOrderByCodeDesc();

    List<Orchard> findByFarmerId(ObjectId farmerId);

    boolean existsByFarmerId(ObjectId farmerId);

    /** Vrai si au moins une parcelle utilise cette variété (refus de suppression d'une variété). */
    boolean existsByParcels_VarietyId(ObjectId varietyId);

    /** Recherche de proximité (index 2dsphere), triée du plus proche au plus éloigné. */
    List<Orchard> findByLocationNear(Point point, Distance distance);

    List<Orchard> findByFarmerIdAndLocationNear(ObjectId farmerId, Point point, Distance distance);
}
