package isims.oliveconnect.controller;

import isims.oliveconnect.dto.JwtResponseDto;
import isims.oliveconnect.dto.LoginRequestDto;
import isims.oliveconnect.dto.RegistrationRequestDto;
import isims.oliveconnect.dto.UserDto;
import isims.oliveconnect.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    /** Public : retourne le jeton à envoyer ensuite dans "Authorization: Bearer ...". */
    @PostMapping("/login")
    public JwtResponseDto login(@Valid @RequestBody LoginRequestDto request) {
        return authService.login(request);
    }

    /** Enregistre une demande d'accès ; le compte reste inactif jusqu'à validation administrative. */
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public JwtResponseDto register(@Valid @RequestBody RegistrationRequestDto request) {
        return authService.register(request);
    }

    /** Compte de l'utilisateur connecté. */
    @GetMapping("/me")
    public UserDto me() {
        return authService.me();
    }
}
