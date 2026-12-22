package hoyjugas.Repository;

import hoyjugas.Enum.AuthProvider;
import hoyjugas.Model.UserIdentity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserIdentityRepository extends JpaRepository<UserIdentity, Long> {
    Optional<UserIdentity> findByProviderAndProviderUserId(AuthProvider provider, String providerUserId);
    List<UserIdentity> findByUserId(Long userId);
    boolean existsByUserIdAndProvider(Long userId, AuthProvider provider);
}
