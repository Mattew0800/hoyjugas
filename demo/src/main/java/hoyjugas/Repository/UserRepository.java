package hoyjugas.Repository;

import hoyjugas.Enum.Role;
import hoyjugas.Model.User;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);
    Optional<User> findById(Long id);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM User u WHERE u.id = :id")
    Optional<User> findByIdForUpdate(@Param("id") Long id);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM User u WHERE u.email = :email")
    Optional<User> findByEmailForUpdate(@Param("email") String email);
    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);
    Optional<User> findByPin(String pin);
    List<User> findByRole(Role role);
    boolean existsByPhone(String phone);
    boolean existsByDni(String dni);
    boolean existsByEmail(String dni);
    @Query("SELECT u.pin FROM User u WHERE u.pin IS NOT NULL")
    List<String> findAllPinHashes();
    List<User>findAllByPinIsNotNull();
    List<User> findByRoleIn(List<Role> roles);
    List<User> findByRoleInAndEnabledTrue(List<Role> roles);
    boolean existsByPhoneAndIdNot(String phone, Long id);
    boolean existsByDniAndIdNot(String dni, Long id);
    boolean existsByEmailAndIdNot(String email, Long id);
    List<User> findByRoleAndEnabled(Role role, Boolean enabled);
}
