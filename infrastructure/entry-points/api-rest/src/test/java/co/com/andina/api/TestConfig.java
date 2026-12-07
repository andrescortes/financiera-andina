package co.com.andina.api;

import co.com.andina.api.transferencia.ManejadorErrores;
import co.com.andina.api.transferencia.TransferenciaController;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

@Configuration
@EnableAutoConfiguration
@Import({TransferenciaController.class, ManejadorErrores.class})
public class TestConfig {
}