package isims.oliveconnect.controller;

import isims.oliveconnect.dto.AlertCreateDto;
import isims.oliveconnect.dto.AlertDto;
import isims.oliveconnect.dto.AlertStatusUpdateDto;
import isims.oliveconnect.dto.PageResponseDto;
import isims.oliveconnect.entity.enums.AlertStatus;
import isims.oliveconnect.service.AlertService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** {ref} = code métier (ALRT-123456) ou _id hexadécimal. */
@RestController
@RequestMapping("/api/alerts")
public class AlertController {

    private final AlertService service;

    public AlertController(AlertService service) {
        this.service = service;
    }

    /** Les plus récentes d'abord. Personnel : toutes les alertes (filtre statut). Agriculteur : les siennes. */
    @GetMapping
    public PageResponseDto<AlertDto> list(@RequestParam(name = "status", required = false) AlertStatus status,
                                          @RequestParam(name = "page", defaultValue = "0") int page,
                                          @RequestParam(name = "size", defaultValue = "20") int size) {
        return service.list(status, page, size);
    }

    @GetMapping("/{ref}")
    public AlertDto get(@PathVariable String ref) {
        return service.get(ref);
    }

    /** Signalement : orchardId (code ou _id), type, gravité, description et position. */
    @PostMapping
    @PreAuthorize("hasAnyRole('FARMER','ADMIN','COLLECTION_MANAGER','TEAM_LEADER')")
    @ResponseStatus(HttpStatus.CREATED)
    public AlertDto create(@Valid @RequestBody AlertCreateDto request) {
        return service.create(request);
    }

    @PatchMapping("/{ref}/status")
    @PreAuthorize("hasAnyRole('ADMIN','COLLECTION_MANAGER','TEAM_LEADER')")
    public AlertDto updateStatus(@PathVariable String ref, @Valid @RequestBody AlertStatusUpdateDto request) {
        return service.updateStatus(ref, request);
    }
}
