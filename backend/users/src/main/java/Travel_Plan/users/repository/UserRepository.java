package Travel_Plan.users.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import Travel_Plan.users.model.User;

public interface UserRepository extends JpaRepository<User, Long> {
    boolean existsByEmail(String email);
    User findByEmail(String email);
}