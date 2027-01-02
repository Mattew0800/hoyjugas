package hoyjugas.DTO.User;

public record SocialProfile(
        String providerUserId,
        String email,
        String name,
        boolean emailVerified
) {}
