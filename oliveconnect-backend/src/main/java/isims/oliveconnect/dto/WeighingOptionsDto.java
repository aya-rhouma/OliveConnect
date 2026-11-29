package isims.oliveconnect.dto;

import isims.oliveconnect.entity.enums.TourStatus;

import java.time.LocalDate;
import java.util.List;

/** Choix limités aux vergers de l'agriculteur et aux tournées correspondantes. */
public record WeighingOptionsDto(List<OrchardOption> orchards, List<TourOption> tours, List<PressOption> presses) {
    public record OrchardOption(String code, String name) {}
    public record TourOption(String code, LocalDate date, TourStatus status, String pressCode, List<String> orchardCodes) {}
    public record PressOption(String code, String name) {}
}
