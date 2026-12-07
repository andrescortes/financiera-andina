package co.com.andina.rci;

import co.com.andina.model.rci.gateways.RciGateway;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import java.io.IOException;
import java.io.InputStream;
import java.net.http.HttpClient;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyStore;

@Configuration
class RciClientConfig {

    @Bean
    RciGateway rciGateway(RciProperties props) {
        var builder = HttpClient.newBuilder()
                .connectTimeout(props.timeoutConexion())
                .version(HttpClient.Version.HTTP_1_1);
        if (props.usaMtls()) {
            builder.sslContext(sslContext(props));
        }
        return new RciHttpClient(builder.build(), props, JsonMapper.builder().build());
    }

    private static SSLContext sslContext(RciProperties props) {
        try {
            var keyManagers = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
            keyManagers.init(cargar(props.keystorePath(), props.keystorePassword()),
                    props.keystorePassword().toCharArray());
            TrustManagerFactory trust = null;
            if (props.truststorePath() != null && !props.truststorePath().isBlank()) {
                trust = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
                trust.init(cargar(props.truststorePath(), props.truststorePassword()));
            }
            var contexto = SSLContext.getInstance("TLSv1.3");
            contexto.init(keyManagers.getKeyManagers(), trust == null ? null : trust.getTrustManagers(), null);
            return contexto;
        } catch (GeneralSecurityException | IOException e) {
            throw new IllegalStateException("No fue posible configurar mTLS hacia la RCI", e);
        }
    }

    private static KeyStore cargar(String ruta, String clave) throws GeneralSecurityException, IOException {
        var almacen = KeyStore.getInstance("PKCS12");
        try (InputStream in = Files.newInputStream(Path.of(ruta))) {
            almacen.load(in, clave == null ? null : clave.toCharArray());
        }
        return almacen;
    }
}
