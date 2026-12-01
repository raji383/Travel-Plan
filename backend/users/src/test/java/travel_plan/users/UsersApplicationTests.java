package travel_plan.users;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import travel_plan.users.model.Role;
import travel_plan.users.model.User;
import travel_plan.users.repository.UserRepository;
import travel_plan.users.service.UsersService;

@SpringBootTest
class UsersApplicationTests {

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private UsersService usersService;

	@Test
	void contextLoads() {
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
