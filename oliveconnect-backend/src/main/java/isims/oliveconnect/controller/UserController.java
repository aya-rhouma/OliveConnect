package isims.oliveconnect.controller;

import isims.oliveconnect.dto.UserCreateDto;
import isims.oliveconnect.dto.UserDto;
import isims.oliveconnect.dto.UserUpdateDto;
import isims.oliveconnect.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Administration des comptes (T56) : tout est réservé à l'administrateur. {ref} = code (USER-…) ou _id. */
@RestController
@RequestMapping("/api/users")
@PreAuthorize("hasRole('ADMIN')")
public class UserController {

    private final UserService service;

    public UserController(UserService service) {
        this.service = service;
    }

    @GetMapping
    public List<UserDto> list() {
        return service.list();
    }

    @GetMapping("/{ref}")
    public UserDto get(@PathVariable String ref) {
        return service.get(ref);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserDto create(@Valid @RequestBody UserCreateDto request) {
        return service.create(request);
    }

    /** Modification partielle : nom, rôle, agriculteur associé, activation, nouveau mot de passe. */
    @PatchMapping("/{ref}")
    public UserDto update(@PathVariable String ref, @Valid @RequestBody UserUpdateDto request) {
        return service.update(ref, request);
    }
}
