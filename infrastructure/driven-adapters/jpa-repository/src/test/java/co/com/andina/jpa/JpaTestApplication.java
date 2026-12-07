package co.com.andina.jpa;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

import java.time.Clock;

/** Configuracion minima para las pruebas de integracion del adaptador; no forma parte del artefacto. */
@SpringBootApplication
class JpaTestApplication {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
