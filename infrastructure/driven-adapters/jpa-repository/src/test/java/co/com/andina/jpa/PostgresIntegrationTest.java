package co.com.andina.jpa;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Base de las ITs: PostgreSQL real (no H2) con migraciones y semilla; cada prueba hace rollback. */
@SpringBootTest(classes = JpaTestApplication.class)
@Transactional
public abstract class PostgresIntegrationTest {

    // Contenedor unico por JVM: Spring cachea el contexto y un contenedor por clase dejaria puertos obsoletos.
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16.4-alpine");

    static {
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void propiedades(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.flyway.locations", () -> "classpath:db/migration,classpath:db/seed");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
    }
}
