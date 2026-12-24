package mehedi.stockwatch.repository;

import jakarta.persistence.LockModeType;
import mehedi.stockwatch.entity.User;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserRepository
        extends JpaRepository<User, Long> {

    Optional<User> findByEmailIgnoreCase(String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<User> findForUpdateByEmail(String email);

    boolean existsByEmailIgnoreCase(String email);
}