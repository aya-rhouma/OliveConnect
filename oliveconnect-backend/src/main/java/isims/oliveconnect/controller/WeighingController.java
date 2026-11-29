package isims.oliveconnect.controller;

import isims.oliveconnect.dto.WeighingCreateDto;
import isims.oliveconnect.dto.WeighingDto;
import isims.oliveconnect.dto.WeighingOptionsDto;
import isims.oliveconnect.security.CurrentUserService;
import isims.oliveconnect.service.WeighingService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/weighings")
public class WeighingController {
    private final WeighingService service;
    private final CurrentUserService currentUser;

    public WeighingController(WeighingService service, CurrentUserService currentUser) {
        this.service = service;
        this.currentUser = currentUser;
    }

    @PostMapping
    public ResponseEntity<WeighingDto> create(@Valid @RequestBody WeighingCreateDto dto) {
        WeighingDto created = service.create(dto, currentUser.requireUser());
        return ResponseEntity.created(URI.create("/api/weighings/" + created.code())).body(created);
    }

    @org.springframework.web.bind.annotation.GetMapping("/mine")
    public List<WeighingDto> mine() {
        return service.mine(currentUser.requireUser());
    }

    @org.springframework.web.bind.annotation.GetMapping("/options")
    public WeighingOptionsDto options() {
        return service.options(currentUser.requireUser());
    }
}
