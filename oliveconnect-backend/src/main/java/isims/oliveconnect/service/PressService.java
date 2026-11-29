package isims.oliveconnect.service;

import isims.oliveconnect.dto.PressCapacityUpdateDto;
import isims.oliveconnect.dto.PressCreateDto;
import isims.oliveconnect.dto.PressDto;
import isims.oliveconnect.dto.PressUpdateDto;
import isims.oliveconnect.entity.Press;
import isims.oliveconnect.entity.enums.DataOrigin;
import isims.oliveconnect.entity.enums.PressStatus;
import isims.oliveconnect.exception.BusinessRuleException;
import isims.oliveconnect.exception.PressNotFoundException;
import isims.oliveconnect.repository.PressRepository;
import isims.oliveconnect.repository.TourRepository;
import isims.oliveconnect.repository.WeighingRepository;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

@Service
public class PressService {
    private final PressRepository presses;
    private final TourRepository tours;
    private final WeighingRepository weighings;

    public PressService(PressRepository presses, TourRepository tours, WeighingRepository weighings) {
        this.presses = presses;
        this.tours = tours;
        this.weighings = weighings;
    }

    public List<PressDto> list(PressStatus status) {
        return (status == null ? presses.findAll() : presses.findByStatus(status))
                .stream().map(PressService::toDto).toList();
    }

    public PressDto get(String code) {
        return toDto(find(code));
    }

    public PressDto create(PressCreateDto dto) {
        validateCapacity(dto.capacityKg(), dto.availableCapacityKg());
        validateLocation(dto.location());
        if (presses.existsByCode(dto.code())) {
            throw new BusinessRuleException("Un pressoir avec le code " + dto.code() + " existe déjà.");
        }
        Press press = new Press();
        press.setCode(dto.code());
        apply(press, dto.name(), dto.location(), dto.capacityKg(), dto.availableCapacityKg(),
                dto.status(), dto.openingHours());
        press.setDataOrigin(DataOrigin.USER_ENTRY);
        try {
            return toDto(presses.save(press));
        } catch (DuplicateKeyException e) {
            throw new BusinessRuleException("Un pressoir avec le code " + dto.code() + " existe déjà.");
        }
    }

    public PressDto update(String code, PressUpdateDto dto) {
        validateCapacity(dto.capacityKg(), dto.availableCapacityKg());
        validateLocation(dto.location());
        Press press = find(code);
        apply(press, dto.name(), dto.location(), dto.capacityKg(), dto.availableCapacityKg(),
                dto.status(), dto.openingHours());
        return toDto(presses.save(press));
    }

    public PressDto updateAvailableCapacity(String code, PressCapacityUpdateDto dto) {
        Press press = find(code);
        validateCapacity(press.getCapacityKg(), dto.availableCapacityKg());
        press.setAvailableCapacityKg(dto.availableCapacityKg());
        press.setUpdatedAt(Instant.now());
        return toDto(presses.save(press));
    }

    public void delete(String code) {
        Press press = find(code);
        if (tours.existsByPressId(press.getId()) || weighings.existsByPressId(press.getId())) {
            throw new BusinessRuleException("Le pressoir " + code
                    + " est référencé par des tournées ou des pesées et ne peut pas être supprimé.");
        }
        presses.delete(press);
    }

    private Press find(String code) {
        return presses.findByCode(code).orElseThrow(() -> new PressNotFoundException(code));
    }

    private static void validateCapacity(double capacity, double available) {
        if (available > capacity) {
            throw new IllegalArgumentException("availableCapacityKg ne peut pas dépasser capacityKg.");
        }
    }

    private static void validateLocation(PressDto.LocationDto location) {
        double longitude = location.coordinates().get(0);
        double latitude = location.coordinates().get(1);
        if (longitude < -180 || longitude > 180 || latitude < -90 || latitude > 90) {
            throw new IllegalArgumentException("Les coordonnées doivent respecter l'ordre [longitude, latitude].");
        }
    }

    private static void apply(Press press, String name, PressDto.LocationDto location,
                              double capacity, double available, PressStatus status,
                              PressDto.OpeningHoursDto openingHours) {
        press.setName(name.trim());
        press.setLocation(new Press.Location(location.type(), location.coordinates()));
        press.setCapacityKg(capacity);
        press.setAvailableCapacityKg(available);
        press.setStatus(status);
        press.setOpeningHours(new Press.OpeningHours(openingHours.openAt(), openingHours.closeAt()));
        press.setUpdatedAt(Instant.now());
    }

    private static PressDto toDto(Press press) {
        Press.Location location = press.getLocation();
        Press.OpeningHours hours = press.getOpeningHours();
        return new PressDto(press.getCode(), press.getName(),
                new PressDto.LocationDto(location.getType(), location.getCoordinates()),
                press.getCapacityKg(), press.getAvailableCapacityKg(), press.getStatus(),
                hours == null ? null : new PressDto.OpeningHoursDto(hours.getOpenAt(), hours.getCloseAt()),
                press.getUpdatedAt(), press.getDataOrigin());
    }
}
