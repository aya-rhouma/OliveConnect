package isims.oliveconnect.service;

import isims.oliveconnect.dto.NotificationRequest;
import isims.oliveconnect.dto.SupplyCreateDto;
import isims.oliveconnect.dto.SupplyDto;
import isims.oliveconnect.dto.SupplyMovementDto;
import isims.oliveconnect.dto.SupplyUpdateDto;
import isims.oliveconnect.entity.OperationHistory;
import isims.oliveconnect.entity.Supply;
import isims.oliveconnect.entity.Tour;
import isims.oliveconnect.entity.enums.DataOrigin;
import isims.oliveconnect.entity.enums.MovementType;
import isims.oliveconnect.entity.enums.NotificationType;
import isims.oliveconnect.exception.BusinessRuleException;
import isims.oliveconnect.exception.SupplyNotFoundException;
import isims.oliveconnect.repository.OperationHistoryRepository;
import isims.oliveconnect.repository.SupplyRepository;
import isims.oliveconnect.repository.TourRepository;
import isims.oliveconnect.security.AppUser;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Approvisionnements (T31) : stocks de filets et de vibreurs.
 *
 * <p>La quantité en stock ne change que par des mouvements : IN (approvisionnement, avec fournisseur)
 * ou OUT (sortie pour une tournée). Chaque mouvement est gardé dans le document (100 derniers) et
 * dans operationHistory. Passer sous le seuil minimal prévient le responsable logistique.
 */
@Service
public class SupplyService {

    private static final int MAX_MOVEMENTS = 100; // borne du schéma init-lot2.js
    private static final int MAX_ATTEMPTS = 5;
    private static final String PREFIX = "SUP-";

    private final SupplyRepository supplies;
    private final TourRepository tours;
    private final OperationHistoryRepository history;
    private final ReferenceDirectory references;
    private final NotificationService notifications;

    public SupplyService(SupplyRepository supplies, TourRepository tours, OperationHistoryRepository history,
                         ReferenceDirectory references, NotificationService notifications) {
        this.supplies = supplies;
        this.tours = tours;
        this.history = history;
        this.references = references;
        this.notifications = notifications;
    }

    // ---------------------------------------------------------------- lecture

    public List<SupplyDto> list(AppUser actor) {
        requireStaff(actor);
        return toDtos(supplies.findAll().stream()
                .sorted((a, b) -> a.getCode().compareTo(b.getCode())).toList());
    }

    public List<SupplyDto> belowMinimum(AppUser actor) {
        requireStaff(actor);
        return toDtos(supplies.findBelowMinimumStock());
    }

    public SupplyDto get(String code, AppUser actor) {
        requireStaff(actor);
        return toDtos(List.of(find(code))).getFirst();
    }

    // ------------------------------------------------------------- écriture

    public SupplyDto create(SupplyCreateDto dto, AppUser actor) {
        requireLogistics(actor);
        Instant now = now();
        for (int attempt = 0; ; attempt++) {
            var s = new Supply();
            s.setCode(nextCode());
            s.setItem(dto.item());
            s.setLabel(dto.label().trim());
            s.setUnit(dto.unit().trim());
            s.setQuantityInStock(dto.initialQuantity());
            s.setMinimumStock(dto.minimumStock());
            if (dto.initialQuantity() > 0) {
                s.getMovements().add(movement(MovementType.IN, dto.initialQuantity(), now, "Stock initial", null, actor));
            }
            s.setUpdatedAt(now);
            s.setDataOrigin(DataOrigin.USER_ENTRY);
            try {
                Supply saved = supplies.save(s);
                record(actor, "SUPPLY_CREATED", saved, Map.of("quantity", dto.initialQuantity()));
                return toDtos(List.of(saved)).getFirst();
            } catch (DuplicateKeyException e) {
                if (attempt >= 2) throw e;
            }
        }
    }

    /** Libellé, unité et seuil ; refusé avec 409 si la version lue n'est plus la bonne. */
    public SupplyDto update(String code, SupplyUpdateDto dto, AppUser actor) {
        requireLogistics(actor);
        Supply s = find(code);
        if (!dto.version().equals(s.getVersion())) {
            throw new OptimisticLockingFailureException("La fourniture " + code + " a été modifiée entre-temps");
        }
        boolean wasBelow = s.getQuantityInStock() < s.getMinimumStock();
        s.setLabel(dto.label().trim());
        s.setUnit(dto.unit().trim());
        s.setMinimumStock(dto.minimumStock());
        s.setUpdatedAt(now());
        Supply saved = supplies.save(s);
        alertIfNewlyBelow(saved, wasBelow);
        return toDtos(List.of(saved)).getFirst();
    }

    /**
     * Enregistre un mouvement. IN : approvisionnement (fournisseur facultatif). OUT : sortie pour une
     * tournée (tourCode obligatoire), refusée si le stock est insuffisant. La date est celle du serveur.
     */
    public SupplyDto addMovement(String code, SupplyMovementDto dto, AppUser actor) {
        if (dto.type() == MovementType.IN) requireLogistics(actor);
        else if (!actor.hasAnyRole(AppUser.LOGISTICS_MANAGER, AppUser.TEAM_LEADER, AppUser.ADMIN)) {
            throw new AccessDeniedException("Sortie de stock réservée à la logistique et aux chefs d'équipe");
        }
        String tourId = null;
        if (dto.type() == MovementType.OUT) {
            if (dto.tourCode() == null) throw new IllegalArgumentException("tourCode est obligatoire pour une sortie");
            tourId = tours.findByCode(dto.tourCode()).map(Tour::getId)
                    .orElseThrow(() -> new IllegalArgumentException("Tournée inconnue : " + dto.tourCode()));
        }

        // Un mouvement est un ajout ou un retrait, pas l'écrasement d'une saisie : en cas de
        // modification concurrente, on le rejoue sur le stock à jour au lieu de renvoyer 409.
        for (int attempt = 1; ; attempt++) {
            Supply s = find(code);
            boolean wasBelow = s.getQuantityInStock() < s.getMinimumStock();
            int newQuantity = s.getQuantityInStock() + (dto.type() == MovementType.IN ? dto.quantity() : -dto.quantity());
            if (newQuantity < 0) {
                throw new BusinessRuleException("Stock insuffisant pour " + code + " : " + s.getQuantityInStock()
                        + " " + s.getUnit() + " disponible(s), " + dto.quantity() + " demandé(s)");
            }
            Instant now = now();
            s.setQuantityInStock(newQuantity);
            List<Supply.Movement> movements = new ArrayList<>(s.getMovements());
            movements.add(movement(dto.type(), dto.quantity(), now, blankToNull(dto.supplier()), tourId, actor));
            if (movements.size() > MAX_MOVEMENTS) movements = movements.subList(movements.size() - MAX_MOVEMENTS, movements.size());
            s.setMovements(new ArrayList<>(movements));
            s.setUpdatedAt(now);
            try {
                Supply saved = supplies.save(s);
                record(actor, dto.type() == MovementType.IN ? "SUPPLY_RESTOCKED" : "SUPPLY_ISSUED", saved,
                        Map.of("quantity", dto.quantity(), "quantityInStock", newQuantity,
                                "tourCode", Objects.toString(dto.tourCode(), "")));
                alertIfNewlyBelow(saved, wasBelow);
                return toDtos(List.of(saved)).getFirst();
            } catch (OptimisticLockingFailureException e) {
                if (attempt >= MAX_ATTEMPTS) throw e;
            }
        }
    }

    // ---------------------------------------------------------------- interne

    /** Prévient la logistique une seule fois, au moment où le stock passe sous le seuil. */
    private void alertIfNewlyBelow(Supply s, boolean wasBelow) {
        if (wasBelow || s.getQuantityInStock() >= s.getMinimumStock()) return;
        notifications.notifyRole(AppUser.LOGISTICS_MANAGER, new NotificationRequest(NotificationType.SUPPLY_LOW,
                "Stock bas : " + s.getLabel(),
                "%s : %d %s en stock, seuil %d. Prévoir un approvisionnement.".formatted(
                        s.getCode(), s.getQuantityInStock(), s.getUnit(), s.getMinimumStock()),
                "supplies", s.getId(), s.getCode()));
    }

    private static void requireStaff(AppUser actor) {
        if (AppUser.FARMER.equals(actor.role())) throw new AccessDeniedException("Réservé au personnel de la coopérative");
    }

    private static void requireLogistics(AppUser actor) {
        if (!actor.hasAnyRole(AppUser.LOGISTICS_MANAGER, AppUser.ADMIN)) {
            throw new AccessDeniedException("Réservé au responsable logistique");
        }
    }

    private Supply find(String code) {
        return supplies.findByCode(code).orElseThrow(() -> new SupplyNotFoundException(code));
    }

    private static Supply.Movement movement(MovementType type, int quantity, Instant at, String supplier,
                                            String tourId, AppUser actor) {
        var m = new Supply.Movement();
        m.setType(type);
        m.setQuantity(quantity);
        m.setAt(at);
        m.setSupplier(supplier);
        m.setTourId(tourId);
        m.setBy(actor.id());
        return m;
    }

    private void record(AppUser actor, String action, Supply s, Map<String, Object> details) {
        Map<String, Object> d = new HashMap<>(details);
        d.put("code", s.getCode());
        history.save(new OperationHistory(null, actor.id(), action, "supplies", s.getId(), now(), d, DataOrigin.USER_ENTRY));
    }

    private String nextCode() {
        int max = supplies.findAll().stream().map(Supply::getCode)
                .filter(c -> c != null && c.matches("SUP-\\d{3,6}"))
                .mapToInt(c -> Integer.parseInt(c.substring(PREFIX.length())))
                .max().orElse(0);
        return String.format("%s%03d", PREFIX, max + 1);
    }

    private List<SupplyDto> toDtos(List<Supply> list) {
        Map<String, String> tourCodes = references.codesByIds("tours", list.stream()
                .flatMap(s -> s.getMovements().stream()).map(Supply.Movement::getTourId).filter(Objects::nonNull).toList());
        return list.stream().map(s -> new SupplyDto(s.getCode(), s.getItem(), s.getLabel(), s.getUnit(),
                s.getQuantityInStock(), s.getMinimumStock(),
                s.getMovements().stream().map(m -> new SupplyMovementDto(m.getType(), m.getQuantity(), m.getAt(),
                        m.getSupplier(), m.getTourId() == null ? null : tourCodes.get(m.getTourId()))).toList(),
                s.getUpdatedAt(), s.getVersion(), s.getDataOrigin())).toList();
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MILLIS);
    }
}
