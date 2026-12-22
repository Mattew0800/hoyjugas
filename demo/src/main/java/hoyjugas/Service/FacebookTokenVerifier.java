package hoyjugas.Service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import hoyjugas.DTO.User.SocialProfile;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@Slf4j
@Component
public class FacebookTokenVerifier {

    private static final String GRAPH_URL = "https://graph.facebook.com";

    @Value("${facebook.app.id:}")
    private String appId;

    @Value("${facebook.app.secret:}")
    private String appSecret;

    private final RestClient restClient = RestClient.create();
    private final ObjectMapper objectMapper = new ObjectMapper();

    public SocialProfile verify(String accessToken) {
        if (appId.isBlank() || appSecret.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "El ingreso con Facebook no está disponible por el momento");
        }
        try {
            Map<String, Object> debug = get(
                    GRAPH_URL + "/debug_token?input_token={token}&access_token={appToken}",
                    accessToken, appId + "|" + appSecret);
            Map<String, Object> data = asMap(debug.get("data"));
            boolean valid = Boolean.TRUE.equals(data.get("is_valid"));
            if (!valid || !appId.equals(String.valueOf(data.get("app_id")))) {
                throw invalidToken();
            }
            String userId = String.valueOf(data.get("user_id"));

            Map<String, Object> me = get(
                    GRAPH_URL + "/me?fields=id,name,email&access_token={token}", accessToken);
            if (!userId.equals(String.valueOf(me.get("id")))) {
                throw invalidToken();
            }
            return new SocialProfile(
                    userId,
                    me.get("email") instanceof String e ? e : null,
                    me.get("name") instanceof String n ? n : null,
                    false
            );
        } catch (RestClientResponseException e) {
            log.warn("Facebook rechazó la consulta ({}): {}", e.getStatusCode(), e.getResponseBodyAsString());
            // 5xx o 429: el problema es de Facebook, no del token de la persona
            if (e.getStatusCode().is5xxServerError() || e.getStatusCode().value() == 429) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                        "No pudimos comunicarnos con Facebook, intentá de nuevo");
            }
            throw invalidToken();
        } catch (RestClientException e) {
            log.error("Error comunicándose con Facebook", e);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "No pudimos comunicarnos con Facebook, intentá de nuevo");
        }
    }

    private Map<String, Object> get(String uriTemplate, Object... vars) {
        // Graph API responde JSON con Content-Type text/javascript, que RestClient no convierte solo:
        // se lee como texto y se parsea a mano.
        String raw = restClient.get()
                .uri(uriTemplate, vars)
                .retrieve()
                .body(String.class);
        if (raw == null || raw.isBlank()) {
            throw invalidToken();
        }
        try {
            return objectMapper.readValue(raw, new TypeReference<Map<String, Object>>() {});
        } catch (JsonProcessingException e) {
            log.error("Respuesta de Facebook con formato inesperado", e);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "No pudimos comunicarnos con Facebook, intentá de nuevo");
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> asMap(Object value) {
        if (value instanceof Map<?, ?> m) {
            return (Map<String, Object>) m;
        }
        throw invalidToken();
    }

    private ResponseStatusException invalidToken() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Token de Facebook inválido o vencido");
    }
}
