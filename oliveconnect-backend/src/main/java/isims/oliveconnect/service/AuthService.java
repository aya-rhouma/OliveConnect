package isims.oliveconnect.service;

import isims.oliveconnect.dto.JwtResponseDto;
import isims.oliveconnect.dto.LoginRequestDto;
import isims.oliveconnect.dto.RegistrationRequestDto;
import isims.oliveconnect.dto.UserDto;
import isims.oliveconnect.entity.User;
import isims.oliveconnect.exception.ResourceNotFoundException;
import isims.oliveconnect.repository.UserRepository;
import isims.oliveconnect.security.FarmerAccess;
import isims.oliveconnect.security.JwtService;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Locale;

@Service
public class AuthService {

    private static final String INVALID_CREDENTIALS = "Identifiants invalides";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final FarmerAccess farmerAccess;
    private final UserService userService;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder,
                       JwtService jwtService, FarmerAccess farmerAccess, UserService userService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.farmerAccess = farmerAccess;
        this.userService = userService;
    }

    /** Même message pour email inconnu, compte désactivé ou mot de passe faux (pas d'énumération de comptes). */
    public JwtResponseDto login(LoginRequestDto request) {
        User user = userRepository.findByEmail(request.email().trim().toLowerCase(Locale.ROOT))
                .filter(User::isEnabled)
                .filter(u -> passwordEncoder.matches(request.password(), u.getPasswordHash()))
                .orElseThrow(() -> new BadCredentialsException(INVALID_CREDENTIALS));
        return tokenResponse(user);
    }

    public JwtResponseDto register(RegistrationRequestDto request) {
        return tokenResponse(userService.register(request));
    }

    private JwtResponseDto tokenResponse(User user) {
        return new JwtResponseDto(jwtService.generateToken(user), "Bearer",
                jwtService.getExpirationMs(), UserDto.from(user));
    }

    public UserDto me() {
        return userRepository.findById(farmerAccess.currentUser().id())
                .map(UserDto::from)
                .orElseThrow(() -> new ResourceNotFoundException(farmerAccess.currentUser().code()));
    }
}
