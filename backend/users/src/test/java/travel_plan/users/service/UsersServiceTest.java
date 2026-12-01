package travel_plan.users.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;

import travel_plan.users.dto.request.CreateUserRequest;
import travel_plan.users.dto.request.UpdateUserRequest;
import travel_plan.users.exception.ApiException;
import travel_plan.users.model.Role;
import travel_plan.users.model.User;
import travel_plan.users.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class UsersServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UsersService usersService;

    @Test
    void getAllUsers_mapsUsersToSafeResponses() {
        User user = user(UUID.randomUUID(), "reda", "reda@test.com");
        when(userRepository.findAll()).thenReturn(List.of(user));

        var users = usersService.getAllUsers();

        assertThat(users).hasSize(1);
        assertThat(users.get(0).id()).isEqualTo(user.getId());
        assertThat(users.get(0).username()).isEqualTo("reda");
        assertThat(users.get(0).role()).isEqualTo("USER");
    }

    @Test
    void createUser_normalizesEmailAndHashesPassword() {
        when(userRepository.existsByEmail("reda@test.com")).thenReturn(false);
        when(passwordEncoder.encode("Passw0rd!")).thenReturn("hashed-password");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            saved.setId(UUID.randomUUID());
            return saved;
        });

        var response = usersService.createUser(createRequest("reda", " Reda@Test.com "));

        assertThat(response.username()).isEqualTo("reda");
        assertThat(response.email()).isEqualTo("reda@test.com");
        assertThat(response.role()).isEqualTo("USER");
        assertThat(response.enabled()).isTrue();
        assertThat(response.id()).isNotNull();
        verify(userRepository).save(org.mockito.ArgumentMatchers.argThat(saved ->
                saved.getPassword().equals("hashed-password")
                        && saved.getRole() == Role.USER));
    }

    @Test
    void createUser_rejectsMismatchedPasswords() {
        CreateUserRequest request = createRequest("reda", "reda@test.com");
        request.setConfirmPassword("Different1!");

        assertThatThrownBy(() -> usersService.createUser(request))
                .isInstanceOfSatisfying(ApiException.class, exception ->
                        assertThat(exception.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void updateUser_rejectsAnEmailOwnedByAnotherUser() {
        UUID id = UUID.randomUUID();
        User current = user(id, "reda", "reda@test.com");
        User other = user(UUID.randomUUID(), "sam", "sam@test.com");
        when(userRepository.findById(id)).thenReturn(Optional.of(current));
        when(userRepository.findByEmail("sam@test.com")).thenReturn(Optional.of(other));
        UpdateUserRequest request = updateRequest("reda", "sam@test.com");

        assertThatThrownBy(() -> usersService.updateUser(id, request))
                .isInstanceOfSatisfying(ApiException.class, exception ->
                        assertThat(exception.getStatus()).isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    void updateUser_updatesProfileAndHashesProvidedPassword() {
        UUID id = UUID.randomUUID();
        User current = user(id, "reda", "reda@test.com");
        when(userRepository.findById(id)).thenReturn(Optional.of(current));
        when(userRepository.findByEmail("reda@test.com")).thenReturn(Optional.of(current));
        when(passwordEncoder.encode("Newpass1!")).thenReturn("new-hash");
        when(userRepository.save(current)).thenReturn(current);
        UpdateUserRequest request = updateRequest("reda-updated", " Reda@Test.com ");
        request.setLastName("User");
        request.setPhone("555-0100");
        request.setPassword("Newpass1!");
        request.setConfirmPassword("Newpass1!");
        request.setRole(Role.ADMIN);

        var response = usersService.updateUser(id, request);

        assertThat(response.username()).isEqualTo("reda-updated");
        assertThat(response.email()).isEqualTo("reda@test.com");
        assertThat(response.lastName()).isEqualTo("User");
        assertThat(response.phone()).isEqualTo("555-0100");
        assertThat(response.role()).isEqualTo("ADMIN");
        assertThat(current.getPassword()).isEqualTo("new-hash");
    }

    // @Test
    // void deactivateUser_disablesTheExistingUserWithoutDeletingIt() {
    //     UUID id = UUID.randomUUID();
    //     User user = user(id, "reda", "reda@test.com");
    //     when(userRepository.findById(id)).thenReturn(Optional.of(user));
    //     when(userRepository.save(user)).thenReturn(user);

    //     usersService.deactivateUser(id, UUID.randomUUID());

    //     assertThat(user.isEnabled()).isFalse();
    //     verify(userRepository).save(user);
    //     verify(userRepository, never()).delete(any(User.class));
    // }

    // @Test
    // void deactivateUser_preventsLockingOutTheLastActiveAdmin() {
    //     UUID id = UUID.randomUUID();
    //     User admin = user(id, "admin", "admin@test.com");
    //     admin.setRole(Role.ADMIN);
    //     when(userRepository.findById(id)).thenReturn(Optional.of(admin));
    //     when(userRepository.findByRoleAndEnabledTrueOrderById(Role.ADMIN)).thenReturn(List.of(admin));

    //     assertThatThrownBy(() -> usersService.deactivateUser(id, id))
    //             .isInstanceOfSatisfying(ApiException.class, exception ->
    //                     assertThat(exception.getStatus()).isEqualTo(HttpStatus.CONFLICT));

    //     assertThat(admin.isEnabled()).isTrue();
    //     verify(userRepository, never()).save(any(User.class));
    // }

    // @Test
    // void deactivateUser_rejectsAnAlreadyDisabledUser() {
    //     UUID id = UUID.randomUUID();
    //     User user = user(id, "reda", "reda@test.com");
    //     user.setEnabled(false);
    //     when(userRepository.findById(id)).thenReturn(Optional.of(user));

    //     assertThatThrownBy(() -> usersService.deactivateUser(id, UUID.randomUUID()))
    //             .isInstanceOfSatisfying(ApiException.class, exception ->
    //                     assertThat(exception.getStatus()).isEqualTo(HttpStatus.CONFLICT));

    //     verify(userRepository, never()).save(any(User.class));
    // }

    // @Test
    // void reactivateUser_enablesADisabledUserWithoutDeletingIt() {
    //     UUID id = UUID.randomUUID();
    //     User user = user(id, "reda", "reda@test.com");
    //     user.setEnabled(false);
    //     when(userRepository.findById(id)).thenReturn(Optional.of(user));
    //     when(userRepository.save(user)).thenReturn(user);

    //     usersService.reactivateUser(id);

    //     assertThat(user.isEnabled()).isTrue();
    //     verify(userRepository).save(user);
    //     verify(userRepository, never()).delete(any(User.class));
    // }

    // @Test
    // void reactivateUser_rejectsAnAlreadyActiveUser() {
    //     UUID id = UUID.randomUUID();
    //     User user = user(id, "reda", "reda@test.com");
    //     when(userRepository.findById(id)).thenReturn(Optional.of(user));

    //     assertThatThrownBy(() -> usersService.reactivateUser(id))
    //             .isInstanceOfSatisfying(ApiException.class, exception ->
    //                     assertThat(exception.getStatus()).isEqualTo(HttpStatus.CONFLICT));

    //     verify(userRepository, never()).save(any(User.class));
    // }

    @Test
    void getUser_returnsNotFoundForUnknownId() {
        UUID id = UUID.randomUUID();
        when(userRepository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> usersService.getUser(id))
                .isInstanceOfSatisfying(ApiException.class, exception ->
                        assertThat(exception.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    private static CreateUserRequest createRequest(String username, String email) {
        CreateUserRequest request = new CreateUserRequest();
        request.setUsername(username);
        request.setEmail(email);
        request.setPassword("Passw0rd!");
        request.setConfirmPassword("Passw0rd!");
        return request;
    }

    private static UpdateUserRequest updateRequest(String username, String email) {
        UpdateUserRequest request = new UpdateUserRequest();
        request.setUsername(username);
        request.setEmail(email);
        return request;
    }

    private static User user(UUID id, String username, String email) {
        User user = new User();
        user.setId(id);
        user.setFirstName(username);
        user.setEmail(email);
        user.setPassword("hashed");
        user.setRole(Role.USER);
        return user;
    }
}
