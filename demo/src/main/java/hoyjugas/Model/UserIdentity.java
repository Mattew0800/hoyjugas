package hoyjugas.Model;

import hoyjugas.Enum.AuthProvider;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(
        name = "user_identity",
        uniqueConstraints = {
                // la misma cuenta de google/facebook no puede estar vinculada a dos usuarios
                @UniqueConstraint(name = "uk_identity_provider_subject", columnNames = {"provider", "provider_user_id"}),
                // un usuario tiene como maximo una identidad por proveedor
                @UniqueConstraint(name = "uk_identity_user_provider", columnNames = {"user_id", "provider"})
        }
)
public class UserIdentity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(name = "provider", nullable = false, length = 20)
    private AuthProvider provider;

    // "sub" en google, "id" en facebook
    @Column(name = "provider_user_id", nullable = false, length = 100)
    private String providerUserId;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        this.createdAt = LocalDateTime.now();
    }

    public static UserIdentity of(User user, AuthProvider provider, String providerUserId) {
        UserIdentity identity = new UserIdentity();
        identity.setUser(user);
        identity.setProvider(provider);
        identity.setProviderUserId(providerUserId);
        return identity;
    }
}
