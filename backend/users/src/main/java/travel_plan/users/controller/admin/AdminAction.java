package travel_plan.users.controller.admin;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import travel_plan.users.dto.request.CreateUserRequest;
import travel_plan.users.dto.request.UpdateUserRequest;
import travel_plan.users.dto.response.UserResponse;
import travel_plan.users.exception.ApiException;
import travel_plan.users.service.UsersService;

@RestController
@RequestMapping("/api/users")
public class AdminAction {
    private final UsersService usersService;

    public AdminAction(UsersService usersService) {
        this.usersService = usersService;
    }

    @GetMapping
    public List<UserResponse> getUsers(
            @RequestHeader(value = "X-Authenticated-Role", required = false) String role) {
        requireAdmin(role);
        return usersService.getAllUsers();
    }

    @GetMapping("/{id}")
    public UserResponse getUser(
            @PathVariable UUID id,
            @RequestHeader(value = "X-Authenticated-Role", required = false) String role) {
        requireAdmin(role);
        return usersService.getUser(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse createUser(
            @Valid @RequestBody CreateUserRequest request,
            @RequestHeader(value = "X-Authenticated-Role", required = false) String role) {
        requireAdmin(role);
        return usersService.createUser(request);
    }

    @PutMapping("/{id}")
    public UserResponse updateUser(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateUserRequest request,
            @RequestHeader(value = "X-Authenticated-Role", required = false) String role) {
        requireAdmin(role);
        return usersService.updateUser(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deactivateUser(
            @PathVariable UUID id,
            @RequestHeader(value = "X-Authenticated-Role", required = false) String role,
            @RequestHeader("X-Authenticated-User-Id") UUID authenticatedUserId) {
        requireAdmin(role);
        usersService.deactivateUser(id, authenticatedUserId);
    }

    @PatchMapping("/{id}/deactivate")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deactivateUserExplicitly(
            @PathVariable UUID id,
            @RequestHeader(value = "X-Authenticated-Role", required = false) String role,
            @RequestHeader("X-Authenticated-User-Id") UUID authenticatedUserId) {
        requireAdmin(role);
        usersService.deactivateUser(id, authenticatedUserId);
    }

    @PatchMapping("/{id}/reactivate")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reactivateUser(
            @PathVariable UUID id,
            @RequestHeader(value = "X-Authenticated-Role", required = false) String role) {
        requireAdmin(role);
        usersService.reactivateUser(id);
    }

    private static void requireAdmin(String role) {
        if (!"ADMIN".equals(role)) {
            throw ApiException.forbidden("Admin access required");
        }
    }
}