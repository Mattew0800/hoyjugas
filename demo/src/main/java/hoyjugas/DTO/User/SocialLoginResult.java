package hoyjugas.DTO.User;

/**
 * Resultado del login social: o viene el login completo, o viene un signupToken
 * porque el proveedor no devolvio email y hay que pedirselo a la persona.
 */
public record SocialLoginResult(LoginResponseDTO login, String signupToken) {}
