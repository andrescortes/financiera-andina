package co.com.andina.jpa.cuenta;

import co.com.andina.jpa.PostgresIntegrationTest;
import co.com.andina.model.cuenta.gateways.CuentaRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CuentaRepositoryAdapterIT extends PostgresIntegrationTest {

    @Autowired
    CuentaRepository cuentas;
    @Autowired
    JdbcClient jdbc;

    @Test
    void buscarPorNumero_cuentaSembrada_devuelveSaldosMaterializados() {
        var cuenta = cuentas.buscarPorNumero("4401-0003").orElseThrow();

        assertEquals(42_000_000L, cuenta.getSaldoContable());
        assertEquals(12_000_000L, cuenta.getSaldoDisponible());
    }

    @Test
    void buscarPorNumero_cuentaInexistente_devuelveVacio() {
        assertTrue(cuentas.buscarPorNumero("9999-0000").isEmpty());
    }

    @Test
    void saldoMaterializado_coincideConSumaDeMovimientos_enTodasLasCuentas() {
        var diferencias = jdbc.sql("""
                select c.numero from cuenta c
                 where c.saldo_contable <> (
                       select coalesce(sum(case when m.tipo = 'CREDITO' then m.valor else -m.valor end), 0)
                         from movimiento m where m.cuenta = c.numero and m.estado in ('APLICADO', 'EN_CANJE'))
                """).query(String.class).list();

        assertTrue(diferencias.isEmpty(), "Cuentas con saldo desalineado: " + diferencias);
    }

    @Test
    void debitarSiHayFondos_conDisponibleSuficiente_descuentaContableYDisponible() {
        assertTrue(cuentas.debitarSiHayFondos("4401-0001", 1_000_000L));

        var cuenta = cuentas.buscarPorNumero("4401-0001").orElseThrow();
        assertEquals(6_100_000L, cuenta.getSaldoContable());
        assertEquals(6_100_000L, cuenta.getSaldoDisponible());
    }

    @Test
    void debitarSiHayFondos_superandoDisponible_noModificaLaCuenta() {
        // El contable (42M) alcanzaria, pero el disponible (12M) no: el cheque esta en canje.
        assertFalse(cuentas.debitarSiHayFondos("4401-0003", 15_000_000L));

        assertEquals(12_000_000L, cuentas.buscarPorNumero("4401-0003").orElseThrow().getSaldoDisponible());
    }

    @Test
    void debitarSiHayFondos_cuentaBloqueada_noDebita() {
        assertFalse(cuentas.debitarSiHayFondos("4401-0005", 1_000L));

        assertEquals(3_200_000L, cuentas.buscarPorNumero("4401-0005").orElseThrow().getSaldoDisponible());
    }

    @Test
    void acreditar_trasDebito_restauraElSaldo() {
        cuentas.debitarSiHayFondos("4401-0001", 500_000L);

        cuentas.acreditar("4401-0001", 500_000L);

        assertEquals(7_100_000L, cuentas.buscarPorNumero("4401-0001").orElseThrow().getSaldoDisponible());
    }
}
