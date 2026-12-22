package hoyjugas.Config;

import jakarta.servlet.http.HttpServletRequest;

public final class ClientIp {

    private ClientIp() {
    }

    // Detras de un proxy propio, server.forward-headers-strategy=native hace que Tomcat
    // resuelva la IP real aca. Nunca leer X-Forwarded-For a mano: cualquiera lo puede falsificar.
    public static String of(HttpServletRequest request) {
        return request.getRemoteAddr();
    }
}
