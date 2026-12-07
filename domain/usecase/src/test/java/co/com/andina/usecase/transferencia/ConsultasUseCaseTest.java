package co.com.andina.usecase.transferencia;

import co.com.andina.model.common.RecursoNoEncontradoException;
import co.com.andina.model.cuenta.EstadoCuenta;
import co.com.andina.model.transferencia.EstadoTransferencia;
import co.com.andina.model.transferencia.Transferencia;
import co.com.andina.usecase.Fakes;
import co.com.andina.usecase.cuenta.ConsultarSaldoUseCase;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static co.com.andina.usecase.Fakes.cuenta;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ConsultasUseCaseTest {

    private final Fakes.Cuentas cuentas = new Fakes.Cuentas()
            .con(cuenta("4401-0002", "CC 1", false, EstadoCuenta.ACTIVA, 1_000_810, 900_000));

    @Test
    void consultarSaldo_delTitular_devuelveSaldosMaterializadosYFechaDelReloj() {
        var saldo = new ConsultarSaldoUseCase(cuentas, Fakes.RELOJ).ejecutar("4401-0002", "CC 1");

        assertEquals(1_000_810, saldo.saldoContable());
        assertEquals(900_000, saldo.saldoDisponible());
        assertEquals(Fakes.RELOJ.instant(), saldo.fechaConsulta());
    }

    @Test
    void consultarSaldo_deOtroCliente_lanzaNoEncontrado() {
        var useCase = new ConsultarSaldoUseCase(cuentas, Fakes.RELOJ);

        assertThrows(RecursoNoEncontradoException.class, () -> useCase.ejecutar("4401-0002", "CC 2"));
    }

    @Test
    void consultarTransferencia_delTitular_laDevuelve() {
        var transferencias = new Fakes.Transferencias();
        var t = transferencia();
        transferencias.guardar(t);

        assertSame(t, new ConsultarTransferenciaUseCase(transferencias, cuentas).ejecutar(t.getId(), "CC 1"));
    }

    @Test
    void consultarTransferencia_deOtroClienteOInexistente_lanzaNoEncontrado() {
        var transferencias = new Fakes.Transferencias();
        var t = transferencia();
        transferencias.guardar(t);
        var useCase = new ConsultarTransferenciaUseCase(transferencias, cuentas);

        assertThrows(RecursoNoEncontradoException.class, () -> useCase.ejecutar(t.getId(), "CC 2"));
        assertThrows(RecursoNoEncontradoException.class, () -> useCase.ejecutar(UUID.randomUUID(), "CC 1"));
    }

    private static Transferencia transferencia() {
        return Transferencia.builder().id(UUID.randomUUID()).idempotencyKey(UUID.randomUUID())
                .cuentaOrigen("4401-0002").estado(EstadoTransferencia.PENDIENTE).valor(1L).build();
    }
}
