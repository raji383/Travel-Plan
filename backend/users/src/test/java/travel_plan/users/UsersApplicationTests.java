package travel_plan.users;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import travel_plan.users.model.Role;
import travel_plan.users.model.User;
import travel_plan.users.client.TravelAccountCleanupClient;
import travel_plan.users.repository.UserRepository;
import travel_plan.users.service.AuthStateService;
import travel_plan.users.service.UsersService;

@SpringBootTest
class UsersApplicationTests {

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private UsersService usersService;

	@MockitoBean
	private AuthStateService authStateService;

	@MockitoBean
	private TravelAccountCleanupClient travelAccountCleanupClient;

	@Test
	void contextLoads() {
	}

	@Test
	void deleteAdminUserRunsTheLockedAdminCheckInATransactionAndAnonymizesTheRow() {
		User adminToDelete = adminUser();
		User remainingAdmin = adminUser();
		userRepository.save(adminToDelete);
		userRepository.save(remainingAdmin);

		usersService.deleteUser(adminToDelete.getId());

		assertThat(userRepository.existsById(adminToDelete.getId())).isTrue();
		assertThat(userRepository.findById(adminToDelete.getId()).orElseThrow().getEmail())
				.isEqualTo("deleted+" + adminToDelete.getId() + "@deleted.invalid");
		assertThat(userRepository.existsById(remainingAdmin.getId())).isTrue();
	}

	private User adminUser() {
		User user = new User();
		user.setFirstName("admin");
		user.setEmail("admin-" + UUID.randomUUID() + "@test.com");
		user.setPassword("hashed");
		user.setRole(Role.ADMIN);
		return user;
	}

	// @Test
	// void deactivationPreservesTheUserRow() {
	// 	User user = new User();
	// 	user.setFirstName("historical");
	// 	user.setEmail("historical-" + UUID.randomUUID() + "@test.com");
	// 	user.setPassword("hashed");
	// 	user.setRole(Role.USER);
	// 	User saved = userRepository.save(user);

	// 	 usersService.deactivateUser(saved.getId(), UUID.randomUUID());

	// 	User persisted = userRepository.findById(saved.getId()).orElseThrow();
	// 	assertThat(persisted.isEnabled()).isFalse();
	// 	assertThat(userRepository.existsById(saved.getId())).isTrue();
	// }

}
