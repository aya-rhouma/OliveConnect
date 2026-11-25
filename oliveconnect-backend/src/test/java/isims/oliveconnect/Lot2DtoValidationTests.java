package isims.oliveconnect;

import isims.oliveconnect.dto.HarvestRequestCreateDto;
import isims.oliveconnect.dto.HarvestRequestDto;
import isims.oliveconnect.dto.ResourceDto;
import isims.oliveconnect.dto.SupplyDto;
import isims.oliveconnect.dto.TourCreateDto;
import isims.oliveconnect.dto.TourDto;
import isims.oliveconnect.entity.enums.DataOrigin;
import isims.oliveconnect.entity.enums.HarvestRequestStatus;
import isims.oliveconnect.entity.enums.HarvestRequestType;
import isims.oliveconnect.entity.enums.Priority;
import isims.oliveconnect.entity.enums.ResourceStatus;
import isims.oliveconnect.entity.enums.ResourceType;
import isims.oliveconnect.entity.enums.StopStatus;
import isims.oliveconnect.entity.enums.SupplyItem;
import isims.oliveconnect.entity.enums.TourStatus;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Validation des DTO et règles des enums du lot 2 (collectes et ressources). */
class Lot2DtoValidationTests {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
    private static final Instant T0 = Instant.parse("2026-10-30T08:00:00Z");

    private HarvestRequestDto request(String code, double quantity, List<HarvestRequestDto.StatusChangeDto> history) {
        return new HarvestRequestDto(code, "ORCH-001", "FARM-001", HarvestRequestType.PLANNED, Priority.MEDIUM,
                LocalDate.parse("2026-11-05"), quantity, HarvestRequestStatus.DECLARED, null, null, T0, T0,
                history, 0L, DataOrigin.SYNTHETIC);
    }

    private static final List<HarvestRequestDto.StatusChangeDto> HISTORY =
            List.of(new HarvestRequestDto.StatusChangeDto(HarvestRequestStatus.DECLARED, T0, "agri1"));

    @Test
    void demandeValideNeContientAucuneErreur() {
        assertTrue(validator.validate(request("REQ-001", 1200, HISTORY)).isEmpty());
    }

    @Test
    void demandeAvecCodeOuQuantiteInvalideEstRejetee() {
        assertFalse(validator.validate(request("REQUETE-1", 1200, HISTORY)).isEmpty());
        assertFalse(validator.validate(request("REQ-001", 0, HISTORY)).isEmpty());
        assertFalse(validator.validate(request("REQ-001", 1200, List.of())).isEmpty());
    }

    @Test
    void declarationDansLePasseEstRejetee() {
        var passee = new HarvestRequestCreateDto("ORCH-001", HarvestRequestType.URGENT, Priority.HIGH,
                LocalDate.now().minusDays(1), 500, null);
        var future = new HarvestRequestCreateDto("ORCH-001", HarvestRequestType.URGENT, Priority.HIGH,
                LocalDate.now().plusDays(2), 500, "Risque de pluie");
        assertFalse(validator.validate(passee).isEmpty());
        assertTrue(validator.validate(future).isEmpty());
    }

    @Test
    void benneSansCapaciteEstRejetee() {
        var benne = new ResourceDto("RES-007", ResourceType.TRAILER, "Benne B-01", ResourceStatus.AVAILABLE,
                null, null, null, null, 0L, DataOrigin.SYNTHETIC);
        var ouvrier = new ResourceDto("RES-001", ResourceType.WORKER, "Ouvrier démo 01", ResourceStatus.AVAILABLE,
                null, "+216 20 000 001", null, null, 0L, DataOrigin.SYNTHETIC);
        assertFalse(validator.validate(benne).isEmpty());
        assertTrue(validator.validate(ouvrier).isEmpty());
    }

    @Test
    void tourneeSansArretEstRejetee() {
        var stop = new TourDto.StopDto(1, "REQ-001", "ORCH-001", null, StopStatus.PENDING, null);
        var ok = new TourDto("TOUR-004", LocalDate.parse("2026-11-27"), TourStatus.PLANNED, null, "PRESS-001",
                List.of("RES-001"), List.of(stop), null, null, 0L, DataOrigin.SYNTHETIC);
        var vide = new TourDto("TOUR-004", LocalDate.parse("2026-11-27"), TourStatus.PLANNED, null, null,
                List.of(), List.of(), null, null, 0L, DataOrigin.SYNTHETIC);
        assertTrue(validator.validate(ok).isEmpty());
        assertFalse(validator.validate(vide).isEmpty());
        assertFalse(validator.validate(new TourCreateDto(LocalDate.now(), List.of("REQ-1"), List.of("RES-001"), null, null)).isEmpty());
    }

    @Test
    void stockSousLeSeuilEstDetecte() {
        var vibreurs = new SupplyDto("SUP-002", SupplyItem.VIBRATOR, "Vibreur électrique", "pièce", 3, 4,
                List.of(), null, 0L, DataOrigin.SYNTHETIC);
        assertTrue(validator.validate(vibreurs).isEmpty());
        assertTrue(vibreurs.isBelowMinimum());
    }

    @Test
    void workflowDesStatutsDeDemande() {
        assertTrue(HarvestRequestStatus.DECLARED.canTransitionTo(HarvestRequestStatus.VALIDATED));
        assertTrue(HarvestRequestStatus.PLANNED.canTransitionTo(HarvestRequestStatus.CANCELLED));
        assertFalse(HarvestRequestStatus.DECLARED.canTransitionTo(HarvestRequestStatus.PLANNED)); // pas de saut d'étape
        assertFalse(HarvestRequestStatus.IN_PROGRESS.canTransitionTo(HarvestRequestStatus.CANCELLED));
        assertTrue(HarvestRequestStatus.COMPLETED.isFinal());
        assertFalse(HarvestRequestStatus.VALIDATED.canTransitionTo(null));
    }

    @Test
    void rangDePrioriteCorrespondAuScriptMongo() {
        assertEquals(1, Priority.HIGH.rank());
        assertEquals(Priority.LOW, Priority.fromRank(3));
        assertThrows(IllegalArgumentException.class, () -> Priority.fromRank(9));
    }
}
