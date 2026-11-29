package isims.oliveconnect.dto;

import isims.oliveconnect.entity.enums.DataOrigin;
import java.time.Instant;
import java.util.List;

public record OrchardDto(
        String id,
        String code,
        String farmerId,
        String name,
        String delegation,
        GeoPointDto location,
        double totalAreaHa,
        int treeCount,
        List<ParcelDto> parcels,
        Integer maturityLevel,
        DataOrigin dataOrigin,
        Instant createdAt,
        Instant updatedAt
) {
}
