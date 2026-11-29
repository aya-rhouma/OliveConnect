package isims.oliveconnect.dto;

import isims.oliveconnect.entity.enums.ResourceStatus;
import isims.oliveconnect.entity.enums.ResourceType;
import isims.oliveconnect.entity.enums.TourStatus;

import java.time.LocalDate;
import java.util.List;

/**
 * Une ligne du calendrier des ressources (T37) : la ressource et ses jours de tournée sur la période.
 * Les tournées annulées n'y figurent pas ; un jour absent de {@code bookings} est un jour libre
 * (si la ressource est AVAILABLE).
 */
public record ResourceCalendarDto(
        String code,
        String name,
        ResourceType type,
        ResourceStatus status,
        List<Booking> bookings
) {
    public record Booking(LocalDate date, String tourCode, TourStatus tourStatus, int stopCount) {}
}
