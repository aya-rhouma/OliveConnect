package isims.oliveconnect.dto;

/** Indicateurs synthétiques agrégés pour le tableau de bord opérationnel. */
public record DashboardIndicatorsDto(
        long harvestRequestCount,
        long pendingHarvestRequestCount,
        long completedHarvestRequestCount,
        double estimatedHarvestKg,
        long tourCount,
        long activeTourCount,
        long completedTourCount,
        long weighingCount,
        double netWeightKg,
        long openAlertCount) {}
