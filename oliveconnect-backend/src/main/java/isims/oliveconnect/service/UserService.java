package isims.oliveconnect.service;

import isims.oliveconnect.dto.RegistrationRequestDto;
import isims.oliveconnect.dto.UserCreateDto;
import isims.oliveconnect.dto.UserDto;
import isims.oliveconnect.dto.UserUpdateDto;
import isims.oliveconnect.entity.Farmer;
import isims.oliveconnect.entity.User;
import isims.oliveconnect.entity.enums.FarmerStatus;
import isims.oliveconnect.entity.enums.DataOrigin;
import isims.oliveconnect.entity.enums.Role;
import isims.oliveconnect.exception.BadRequestException;
import isims.oliveconnect.exception.BusinessRuleException;
import isims.oliveconnect.exception.DuplicateResourceException;
import isims.oliveconnect.exception.ResourceNotFoundException;
import isims.oliveconnect.repository.FarmerRepository;
import isims.oliveconnect.repository.UserRepository;
import isims.oliveconnect.security.FarmerAccess;
import org.bson.types.ObjectId;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Administration des comptes (T56) : réservée à l'administrateur (voir UserController).
 * Un compte n'est jamais supprimé : on le désactive (enabled = false), ce qui bloque la connexion.
 * Les références acceptent le code métier (USER-123456) ou l'_id hexadécimal.
 */
@Service
public class UserService {

    private final UserRepository users;
    private final FarmerRepository farmers;
    private final PasswordEncoder encoder;
    private final FarmerAccess access;

    public UserService(UserRepository users, FarmerRepository farmers, PasswordEncoder encoder, FarmerAccess access) {
        this.users = users;
        this.farmers = farmers;
        this.encoder = encoder;
        this.access = access;
    }

    public List<UserDto> list() {
        return users.findAll(Sort.by("code")).stream().map(UserDto::from).toList();
    }

    public UserDto get(String ref) {
        return UserDto.from(find(ref));
    }

    public UserDto create(UserCreateDto request) {
        String email = normalizeEmail(request.email());
        if (users.existsByEmail(email)) {
            throw new DuplicateResourceException("Un compte existe déjà avec l'adresse " + email);
        }
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(encoder.encode(request.password()));
        user.setFullName(request.fullName().trim());
        user.setRole(request.role());
        user.setFarmerId(resolveFarmer(request.role(), request.farmerId()));
        user.setEnabled(true);
        user.setDataOrigin(DataOrigin.USER_ENTRY);
        Instant now = Lot1Support.now();
        user.setCreatedAt(now);
        user.setUpdatedAt(now);
        return UserDto.from(insert(user));
    }

    /** Crée un compte public parmi les rôles autorisés et associe les informations d'agriculteur. */
    public User register(RegistrationRequestDto request) {
        EnumSet<Role> selfServiceRoles = EnumSet.of(
                Role.FARMER, Role.COLLECTION_MANAGER, Role.TEAM_LEADER, Role.LOGISTICS_MANAGER);
        if (!selfServiceRoles.contains(request.role())) {
            throw new BadRequestException("Ce rôle n'est pas disponible lors de l'inscription");
        }
        String email = normalizeEmail(request.email());
        if (users.existsByEmail(email)) {
            throw new DuplicateResourceException("Un compte existe déjà avec l'adresse " + email);
        }
        ObjectId farmerId = request.role() == Role.FARMER ? createFarmerForRegistration(request) : null;
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(encoder.encode(request.password()));
        user.setFullName(request.fullName().trim());
        user.setRole(request.role());
        user.setFarmerId(farmerId);
        user.setEnabled(true);
        user.setDataOrigin(DataOrigin.USER_ENTRY);
        Instant now = Lot1Support.now();
        user.setCreatedAt(now);
        user.setUpdatedAt(now);
        return insert(user);
    }

    private ObjectId createFarmerForRegistration(RegistrationRequestDto request) {
        if (request.phone() == null || request.phone().isBlank()
                || request.governorate() == null || request.governorate().isBlank()
                || request.delegation() == null || request.delegation().isBlank()) {
            throw new BadRequestException("Téléphone, gouvernorat et délégation sont obligatoires pour un agriculteur");
        }
        String[] names = request.fullName().trim().split("\\s+", 2);
        if (names.length < 2) {
            throw new BadRequestException("Pour un compte agriculteur, indiquez le prénom et le nom");
        }
        Farmer farmer = new Farmer();
        farmer.setFirstName(names[0]);
        farmer.setLastName(names[1]);
        farmer.setPhone(request.phone().trim());
        Farmer.Address address = new Farmer.Address();
        address.setGovernorate(request.governorate().trim());
        address.setDelegation(request.delegation().trim());
        farmer.setAddress(address);
        farmer.setStatus(FarmerStatus.ACTIVE);
        farmer.setDataOrigin(DataOrigin.USER_ENTRY);
        Instant now = Lot1Support.now();
        farmer.setCreatedAt(now);
        farmer.setUpdatedAt(now);
        for (int attempt = 0; attempt < Lot1Support.CODE_ATTEMPTS; attempt++) {
            farmer.setCode(Lot1Support.newCode(isims.oliveconnect.config.CodeConvention.FARMER));
            try {
                return farmers.insert(farmer).getId();
            } catch (DuplicateKeyException e) {
                // Retente si le code métier généré entre en collision.
            }
        }
        throw new DuplicateResourceException("Impossible de créer la fiche agriculteur, réessayez");
    }

    /** Seuls les champs renseignés sont modifiés ; l'adresse e-mail ne change pas. */
    public UserDto update(String ref, UserUpdateDto request) {
        User user = find(ref);
        Role role = request.role() != null ? request.role() : user.getRole();

        boolean self = user.getId().equals(access.currentUser().id());
        boolean disabling = request.enabled() != null && !request.enabled();
        if (self && (disabling || role != Role.ADMIN)) {
            throw new BusinessRuleException(
                    "Vous ne pouvez pas désactiver votre propre compte ni retirer votre rôle d'administrateur");
        }

        String farmerRef = request.farmerId();
        if (farmerRef == null && role == Role.FARMER && user.getFarmerId() != null) {
            farmerRef = user.getFarmerId().toHexString(); // on garde l'agriculteur associé
        }
        user.setFarmerId(resolveFarmer(role, farmerRef));
        user.setRole(role);

        if (request.fullName() != null) {
            if (request.fullName().isBlank()) {
                throw new BadRequestException("Le nom complet ne peut pas être vide");
            }
            user.setFullName(request.fullName().trim());
        }
        if (request.enabled() != null) {
            user.setEnabled(request.enabled());
        }
        if (request.password() != null && !request.password().isBlank()) {
            user.setPasswordHash(encoder.encode(request.password()));
        }
        user.setUpdatedAt(Lot1Support.now());
        return UserDto.from(users.save(user));
    }

    /** farmerId obligatoire et existant pour FARMER, interdit pour les autres rôles. */
    private ObjectId resolveFarmer(Role role, String farmerRef) {
        boolean given = farmerRef != null && !farmerRef.isBlank();
        if (role != Role.FARMER) {
            if (given) {
                throw new BadRequestException("farmerId n'est permis que pour un compte FARMER");
            }
            return null;
        }
        if (!given) {
            throw new BadRequestException("farmerId est obligatoire pour un compte FARMER");
        }
        ObjectId farmerId = Lot1Support.toObjectId(farmerRef, "farmerId");
        if (!farmers.existsById(farmerId)) {
            throw new BadRequestException("Agriculteur introuvable : " + farmerRef);
        }
        return farmerId;
    }

    private User find(String ref) {
        Optional<User> found = Lot1Support.isId(ref)
                ? users.findById(new ObjectId(ref))
                : users.findByCode(ref);
        return found.orElseThrow(() -> new ResourceNotFoundException(ref));
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private User insert(User user) {
        for (int attempt = 0; attempt < Lot1Support.CODE_ATTEMPTS; attempt++) {
            user.setCode(Lot1Support.newCode(Lot1Support.USER));
            try {
                return users.insert(user);
            } catch (DuplicateKeyException e) {
                if (users.existsByEmail(user.getEmail())) {
                    throw new DuplicateResourceException("Un compte existe déjà avec l'adresse " + user.getEmail());
                }
                // sinon collision de code : on retente avec un nouveau code
            }
        }
        throw new DuplicateResourceException("Impossible de générer un code de compte unique, réessayez");
    }
}
