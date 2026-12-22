package hoyjugas.Service;

import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.googleapis.javanet.GoogleNetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import hoyjugas.DTO.User.SocialProfile;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.Collections;

@Slf4j
@Component
public class GoogleTokenVerifier {

    private final GoogleIdTokenVerifier verifier;

    public GoogleTokenVerifier(@Value("${google.client.id}") String clientId)
            throws GeneralSecurityException, IOException {
        this.verifier = new GoogleIdTokenVerifier.Builder(
                GoogleNetHttpTransport.newTrustedTransport(),
                GsonFactory.getDefaultInstance())
                .setAudience(Collections.singletonList(clientId))
                .build();
    }

    public SocialProfile verify(String idTokenString) {
        // Se separa el parseo de la verificacion: los dos lanzan IOException, pero en el parseo es un token
        // mal formado (401) y en la verificacion es que no se pudieron bajar las claves de Google (502).
        GoogleIdToken idToken;
        try {
            idToken = GoogleIdToken.parse(GsonFactory.getDefaultInstance(), idTokenString);
        } catch (IOException | IllegalArgumentException e) {
            throw invalidToken();
        }
        boolean valid;
        try {
            valid = verifier.verify(idToken);
        } catch (IOException e) {
            log.error("Error comunicándose con Google", e);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "No pudimos comunicarnos con Google, intentá de nuevo");
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw invalidToken();
        }
        if (!valid) {
            throw invalidToken();
        }
        GoogleIdToken.Payload payload = idToken.getPayload();
        String name = payload.get("name") instanceof String n ? n : null;
        return new SocialProfile(
                payload.getSubject(),
                payload.getEmail(),
                name,
                Boolean.TRUE.equals(payload.getEmailVerified())
        );
    }

    private ResponseStatusException invalidToken() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Token de Google inválido o vencido");
    }
}
