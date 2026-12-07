package co.com.andina.usecase.transferencia;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CrearTransferenciaCommandTest {

    @Test
    void toString_noExponeDatosDeTerceros() {
        var comando = new CrearTransferenciaCommand("k", "CC 1017224590", "4401-0002", "0051", "5502318841",
                "AHORROS", "CC 1020445871", "Camila Duarte", 350_000L);

        var texto = comando.toString();

        assertTrue(texto.contains("****8841"));
        assertFalse(texto.contains("5502318841"));
        assertFalse(texto.contains("1020445871"));
        assertFalse(texto.contains("Camila"));
    }
}