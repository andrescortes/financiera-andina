package co.com.andina.rci;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Los secretos (clave del keystore) llegan solo por variables de entorno. Si no se define keystore se usa
 * HTTP/TLS sin certificado de cliente, util unicamente contra el simulador local.
 */
@ConfigurationProperties(prefix = "rci")
public record RciProperties(String baseUrl, String entidadOrigen, Duration timeoutConexion, Duration timeoutRespuesta,
                            String keystorePath, String keystorePassword,
                            String truststorePath, String truststorePassword) {

    public RciProperties {
        entidadOrigen = entidadOrigen == null ? "0012" : entidadOrigen;
        timeoutConexion = timeoutConexion == null ? Duration.ofMillis(500) : timeoutConexion;
        // Debajo del corte de 3 s de la aplicacion para poder responder con un estado coherente.
        timeoutRespuesta = timeoutRespuesta == null ? Duration.ofMillis(2000) : timeoutRespuesta;
    }

    boolean usaMtls() {
        return keystorePath != null && !keystorePath.isBlank();
    }
}
