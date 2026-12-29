package hoyjugas.Enum;

public enum AuthProvider {
    GOOGLE("Google"),
    FACEBOOK("Facebook");

    private final String displayName;

    AuthProvider(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
