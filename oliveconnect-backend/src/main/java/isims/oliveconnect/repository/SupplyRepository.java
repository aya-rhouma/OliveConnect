package isims.oliveconnect.repository;

import isims.oliveconnect.entity.Supply;
import isims.oliveconnect.entity.enums.SupplyItem;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.util.List;
import java.util.Optional;

public interface SupplyRepository extends MongoRepository<Supply, String> {

    Optional<Supply> findByCode(String code);

    boolean existsByCode(String code);

    List<Supply> findByItemOrderByCodeAsc(SupplyItem item);

    /** Stocks passés sous leur seuil minimal (comparaison entre deux champs du document). */
    @Query("{ $expr: { $lt: ['$quantityInStock', '$minimumStock'] } }")
    List<Supply> findBelowMinimumStock();
}
