package travel_plan.users.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import travel_plan.users.model.User;

public interface UserRepository extends JpaRepository<User, String> {
    boolean existsByEmail(String email);
    boolean existsByUsername(String username);
    Optional<User> findByEmail(String email);
    Optional<User> findByUsername(String username);
}