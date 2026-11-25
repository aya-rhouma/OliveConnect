package isims.oliveconnect.repository;

import isims.oliveconnect.entity.Tour;
import isims.oliveconnect.entity.enums.TourStatus;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface TourRepository extends MongoRepository<Tour, String> {

    Optional<Tour> findByCode(String code);

    boolean existsByCode(String code);

    List<Tour> findByDateBetweenOrderByDateAsc(LocalDate from, LocalDate to);

    /** Calendrier d'une ressource : index {resourceIds, date}. */
    List<Tour> findByResourceIdsContainingAndDateBetweenOrderByDateAsc(String resourceId, LocalDate from, LocalDate to);

    /** Tournées actives d'une date qui mobilisent déjà l'une des ressources (contrôle de double réservation). */
    List<Tour> findByDateAndResourceIdsInAndStatusNot(LocalDate date, Collection<String> resourceIds, TourStatus excluded);
}
