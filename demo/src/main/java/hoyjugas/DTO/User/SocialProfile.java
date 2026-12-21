package hoyjugas.DTO.User;

/**
 * Datos del usuario ya verificados contra el proveedor (Google/Facebook).
 * emailVerified indica si el proveedor garantiza que el mail pertenece a la persona.
 */
public record SocialProfile(
        String providerUserId,
        String email,
        String name,
        boolean emailVerified
) {}
