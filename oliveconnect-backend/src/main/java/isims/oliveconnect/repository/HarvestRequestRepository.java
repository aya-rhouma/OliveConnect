package isims.oliveconnect.repository;

import isims.oliveconnect.entity.HarvestRequest;
import isims.oliveconnect.entity.enums.HarvestRequestStatus;
import isims.oliveconnect.entity.enums.HarvestRequestType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface HarvestRequestRepository extends MongoRepository<HarvestRequest, String> {

    Optional<HarvestRequest> findByCode(String code);

    boolean existsByCode(String code);

    List<HarvestRequest> findByCodeIn(Collection<String> codes);

    /** File du responsable de collecte : index {status, priority, desiredDate}. */
    List<HarvestRequest> findByStatusInOrderByPriorityAscDesiredDateAsc(Collection<HarvestRequestStatus> statuses);

    /** File paginée (écran T48) : même index, seule la page demandée est lue (cf. docs/performance). */
    Page<HarvestRequest> findByStatusInOrderByPriorityAscDesiredDateAsc(Collection<HarvestRequestStatus> statuses,
                                                                       Pageable pageable);

    /** Compteurs de la file : servis par l'index {status, ...}. */
    long countByStatus(HarvestRequestStatus status);

    long countByTypeAndStatusIn(HarvestRequestType type, Collection<HarvestRequestStatus> statuses);

    /** « Mes demandes » d'un agriculteur : index {farmerId, declaredAt}. */
    Page<HarvestRequest> findByFarmerIdOrderByDeclaredAtDesc(String farmerId, Pageable pageable);

    List<HarvestRequest> findByTourId(String tourId);
}
