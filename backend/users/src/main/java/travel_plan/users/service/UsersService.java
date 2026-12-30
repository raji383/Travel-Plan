package travel_plan.users.service;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import travel_plan.users.dto.request.CreateUserRequest;
import travel_plan.users.dto.request.UpdateUserRequest;
import travel_plan.users.dto.response.PaypalEmailResponse;
import travel_plan.users.dto.response.UserResponse;
import travel_plan.users.client.TravelAccountCleanupClient;
import travel_plan.users.exception.ApiException;
import travel_plan.users.model.Role;
import travel_plan.users.model.User;
import travel_plan.users.repository.UserRepository;

@Service
public class UsersService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthStateService authStateService;
    private final TravelAccountCleanupClient travelAccountCleanupClient;

    public UsersService(UserRepository userRepository, PasswordEncoder passwordEncoder,
            AuthStateService authStateService, TravelAccountCleanupClient travelAccountCleanupClient) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authStateService = authStateService;
        this.travelAccountCleanupClient = travelAccountCleanupClient;
    }

    public List<UserResponse> getAllUsers() {
        return userRepository.findAll().stream()
                .map(UserResponse::from)
                .toList();
    }

    public UserResponse getUser(UUID id) {
        return UserResponse.from(findUser(id));
    }

    public UserResponse createUser(CreateUserRequest request) {
        if (!request.getPassword().equals(request.getConfirmPassword())) {
            throw ApiException.badRequest("Passwords do not match");
        }
        if (request.getRole() != null && request.getRole() != Role.TRAVELER) {
            throw ApiException.badRequest("New users must have the TRAVELER role");
        }

        String email = normalizeEmail(request.getEmail());
        ensureEmailAvailable(email);

        User user = new User();
        user.setFirstName(request.getUsername().trim());
        user.setLastName(request.getLastName());
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setPhone(request.getPhone());
        user.setRole(Role.TRAVELER);

        return saveUser(user);
    }

    @Transactional
    public UserResponse updateUser(UUID id, UpdateUserRequest request) {
        User user = findUser(id);
        String email = normalizeEmail(request.getEmail());
        ensureEmailAvailableForUser(email, id);
        boolean passwordChanged = updatePasswordIfProvided(user, request);

        Role previousRole = user.getRole();
        user.setFirstName(request.getUsername().trim());
        user.setLastName(request.getLastName());
        user.setEmail(email);
        user.setPhone(request.getPhone());
        if (request.getRole() != null) {
            if (request.getRole() == Role.ADMIN && user.getRole() != Role.ADMIN) {
                throw ApiException.badRequest("User role cannot be changed to ADMIN");
            }
            user.setRole(request.getRole());
        }
        boolean roleChanged = !Objects.equals(previousRole, user.getRole());
        if (roleChanged || passwordChanged) {
            user.setTokenVersion(user.getTokenVersion() + 1);
        }
        userRepository.save(user);
        if (roleChanged || passwordChanged) {
            UUID userId = user.getId();
            String newRole = user.getRole().name();
            int newVer = user.getTokenVersion();
            authStateService.afterCommit(() -> {
                if (passwordChanged) {
                    authStateService.revokeAllSessions(userId);
                }
                authStateService.syncActiveUser(userId, newRole, newVer);
            });
        }

        return saveUser(user);
    }

    @Transactional
    public void deleteUser(UUID id) {
        User user = findUser(id);
        if (user.getRole() == Role.ADMIN) {
            List<User> activeAdmins = userRepository.findByRoleAndEnabledTrueOrderById(Role.ADMIN);
            if (activeAdmins.size() <= 1) {
                throw ApiException.conflict("Cannot delete the last active admin account");
            }
        }
        travelAccountCleanupClient.cleanupManagerTravels(id);
        user.setFirstName("Deleted user");
        user.setLastName(null);
        user.setEmail("deleted+" + id + "@deleted.invalid");
        user.setPhone(null);
        user.setPassword(passwordEncoder.encode(UUID.randomUUID().toString()));
        user.setEnabled(false);
        user.setTokenVersion(user.getTokenVersion() + 1);
        userRepository.save(user);
        authStateService.afterCommit(() -> authStateService.markUserDeleted(id));
    }

    // @Transactional
    // public void deactivateUser(UUID id, UUID authenticatedUserId) {
    // List<User> activeAdmins =
    // userRepository.findByRoleAndEnabledTrueOrderById(Role.ADMIN);
    // User user = findUser(id);
    // if (!user.isEnabled()) {
    // throw ApiException.conflict("User account is already deactivated");
    // }
    // if (user.getRole() == Role.ADMIN && activeAdmins.size() <= 1) {
    // if (id.equals(authenticatedUserId)) {
    // throw ApiException.conflict("Cannot deactivate your last active admin
    // account");
    // }
    // throw ApiException.conflict("Cannot deactivate the last active admin
    // account");
    // }

    // user.setEnabled(false);
    // saveUser(user);
    // }

    // public void reactivateUser(UUID id) {
    // User user = findUser(id);
    // if (user.isEnabled()) {
    // throw ApiException.conflict("User account is already active");
    // }

    // user.setEnabled(true);
    // saveUser(user);
    // }

    private User findUser(UUID id) {
        return userRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("User not found"));
    }

    private void ensureEmailAvailable(String email) {
        if (userRepository.existsByEmail(email)) {
            throw ApiException.conflict("Email is already registered");
        }
    }

    private void ensureEmailAvailableForUser(String email, UUID id) {
        userRepository.findByEmail(email)
                .filter(existingUser -> !id.equals(existingUser.getId()))
                .ifPresent(existingUser -> {
                    throw ApiException.conflict("Email is already registered");
                });
    }

    private boolean updatePasswordIfProvided(User user, UpdateUserRequest request) {
        String password = request.getPassword();
        String confirmation = request.getConfirmPassword();
        boolean passwordProvided = password != null && !password.isBlank();
        boolean confirmationProvided = confirmation != null && !confirmation.isBlank();

        if (!passwordProvided && !confirmationProvided) {
            return false;
        }
        if (!passwordProvided || !confirmationProvided || password == null
                || confirmation == null || !password.equals(confirmation)) {
            throw ApiException.badRequest("Passwords do not match");
        }
        if (password.length() < 8 || password.length() > 72) {
            throw ApiException.badRequest("Password must be between 8 and 72 characters");
        }

        user.setPassword(passwordEncoder.encode(password));
        return true;
    }

    private UserResponse saveUser(User user) {
        try {
            return UserResponse.from(userRepository.save(user));
        } catch (DataIntegrityViolationException exception) {
            throw ApiException.conflict("Email is already registered");
        }
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    public PaypalEmailResponse getPaypalEmail(UUID id) {
        User user = findUser(id);
        return new PaypalEmailResponse(user.getId(), user.getPaypalEmail());
    }

    public PaypalEmailResponse updatePaypalEmail(UUID id, String paypalEmail) {
        User user = findUser(id);
        user.setPaypalEmail(normalizeEmail(paypalEmail));
        userRepository.save(user);
        return new PaypalEmailResponse(user.getId(), user.getPaypalEmail());
    }
}
