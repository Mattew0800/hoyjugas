package hoyjugas.DTO;

/** Reglas de contraseña, en un solo lugar. El front las repite en validators/custom-validators.ts */
public final class PasswordRules {

    public static final int MIN = 6;
    public static final int MAX = 15;
    public static final String SIZE_MESSAGE = "La contraseña debe tener entre " + MIN + " y " + MAX + " caracteres";

    public static final String REGEX = "^(?=.*\\p{Ll})(?=.*\\p{Lu})(?=.*\\d).+$";
    public static final String REGEX_MESSAGE = "La contraseña debe tener al menos una mayúscula, una minúscula y un número";

    private PasswordRules() {
    }
}
