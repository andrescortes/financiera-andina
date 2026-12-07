package co.com.andina.model.transferencia;

import co.com.andina.model.common.MotivoRechazo;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TransferenciaTest {

    private static Transferencia pendiente() {
        return Transferencia.builder()
                .id(UUID.randomUUID())
                .idempotencyKey(UUID.randomUUID())
                .cuentaOrigen("4401-0002")
                .valor(350_000L)
                .gmf(1_400L)
                .estado(EstadoTransferencia.PENDIENTE)
                .fechaCreacion(Instant.parse("2026-11-19T14:12:00Z"))
                .build();
    }

    @Test
    void shouldBecomeSuccessfulWhenPending() {
        var transferencia = pendiente();

        var resultado = transferencia.exitosa();

        assertThat(resultado.getEstado()).isEqualTo(EstadoTransferencia.EXITOSA);
        assertThat(transferencia.getEstado()).isEqualTo(EstadoTransferencia.PENDIENTE);
    }

    @Test
    void shouldBecomeRejectedWithReasonWhenPending() {
        var resultado = pendiente().rechazada(MotivoRechazo.RCI_CUENTA_CERRADA);

        assertThat(resultado.getEstado()).isEqualTo(EstadoTransferencia.RECHAZADA);
        assertThat(resultado.getMotivoRechazo()).isEqualTo(MotivoRechazo.RCI_CUENTA_CERRADA);
    }

    @Test
    void shouldNotAllowTransitionFromFinalState() {
        var exitosa = pendiente().exitosa();

        assertThatThrownBy(() -> exitosa.rechazada(MotivoRechazo.RCI_CUENTA_CERRADA))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(exitosa::exitosa).isInstanceOf(IllegalStateException.class);
    }
}
