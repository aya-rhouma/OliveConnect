package isims.oliveconnect.controller;

import isims.oliveconnect.dto.OrchardDto;
import isims.oliveconnect.dto.OrchardRequestDto;
import isims.oliveconnect.service.OrchardService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** {ref} = code métier (ORCH-123456) ou _id hexadécimal. */
@RestController
@RequestMapping("/api/orchards")
public class OrchardController {

    private final OrchardService service;

    public OrchardController(OrchardService service) {
        this.service = service;
    }

    /** Personnel : tous les vergers (filtre optionnel farmerId). Agriculteur : ses vergers. */
    @GetMapping
    public List<OrchardDto> list(@RequestParam(name = "farmerId", required = false) String farmerId) {
        return service.list(farmerId);
    }

    /** Vergers à moins de radiusKm (10 par défaut, 100 au maximum) kilomètres du point lat/lng. */
    @GetMapping("/nearby")
    public List<OrchardDto> nearby(@RequestParam("lat") double lat,
                                   @RequestParam("lng") double lng,
                                   @RequestParam(name = "radiusKm", defaultValue = "10") double radiusKm) {
        return service.nearby(lat, lng, radiusKm);
    }

    /** Couche GeoJSON (FeatureCollection) pour la carte interactive. */
    @GetMapping("/geojson")
    public Map<String, Object> geoJson() {
        return service.geoJson();
    }

    @GetMapping("/{ref}")
    public OrchardDto get(@PathVariable String ref) {
        return service.get(ref);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('FARMER','ADMIN','COLLECTION_MANAGER')")
    @ResponseStatus(HttpStatus.CREATED)
    public OrchardDto create(@Valid @RequestBody OrchardRequestDto request) {
        return service.create(request);
    }

    @PutMapping("/{ref}")
    @PreAuthorize("hasAnyRole('FARMER','ADMIN','COLLECTION_MANAGER')")
    public OrchardDto update(@PathVariable String ref, @Valid @RequestBody OrchardRequestDto request) {
        return service.update(ref, request);
    }

    @DeleteMapping("/{ref}")
    @PreAuthorize("hasAnyRole('FARMER','ADMIN','COLLECTION_MANAGER')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String ref) {
        service.delete(ref);
    }
}
