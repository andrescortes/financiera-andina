package co.com.andina.model.transferencia;

import co.com.andina.model.common.MotivoRechazo;
import co.com.andina.model.common.ReglaNegocioException;
import co.com.andina.model.cuenta.Cuenta;
import co.com.andina.model.cuenta.EstadoCuenta;
import co.com.andina.model.cuenta.TipoCuenta;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReglasTransferenciaTest {

    private static Cuenta cuenta(EstadoCuenta estado, long disponible) {
        return Cuenta.builder()
                .numero("4401-0002")
                .documento("CC 1017224590")
                .tipo(TipoCuenta.AHORROS)
                .estado(estado)
                .saldoContable(disponible)
                .saldoDisponible(disponible)
                .build();
    }

    @Test
    void shouldAcceptDebitWhenAccountIsActiveAndFundsCoverValueAndGmf() {
        var cuenta = cuenta(EstadoCuenta.ACTIVA, 1_000_000L);

        assertThatCode(() -> ReglasTransferencia.validarDebito(cuenta, 995_000L, 3_980L))
                .doesNotThrowAnyException();
    }

    @Test
    void shouldRejectWhenAccountIsBlocked() {
        var cuenta = cuenta(EstadoCuenta.BLOQUEADA, 1_000_000L);

        assertThatThrownBy(() -> ReglasTransferencia.validarDebito(cuenta, 1_000L, 4L))
                .isInstanceOfSatisfying(ReglaNegocioException.class,
                        e -> assertThat(e.getMotivo()).isEqualTo(MotivoRechazo.CUENTA_NO_ACTIVA));
    }

    @Test
    void shouldRejectWhenValueExceedsOperationCap() {
        var cuenta = cuenta(EstadoCuenta.ACTIVA, 100_000_000L);

        assertThatThrownBy(() -> ReglasTransferencia.validarDebito(cuenta, 20_000_001L, 80_000L))
                .isInstanceOfSatisfying(ReglaNegocioException.class,
                        e -> assertThat(e.getMotivo()).isEqualTo(MotivoRechazo.TOPE_EXCEDIDO));
    }

    @Test
    void shouldAcceptValueEqualToOperationCap() {
        var cuenta = cuenta(EstadoCuenta.ACTIVA, 100_000_000L);

        assertThatCode(() -> ReglasTransferencia.validarDebito(cuenta, 20_000_000L, 80_000L))
                .doesNotThrowAnyException();
    }

    @Test
    void shouldRejectWhenAvailableBalanceDoesNotCoverValuePlusGmf() {
        var cuenta = cuenta(EstadoCuenta.ACTIVA, 1_000_000L);

        assertThatThrownBy(() -> ReglasTransferencia.validarDebito(cuenta, 999_000L, 3_996L))
                .isInstanceOfSatisfying(ReglaNegocioException.class,
                        e -> assertThat(e.getMotivo()).isEqualTo(MotivoRechazo.FONDOS_INSUFICIENTES));
    }

    @Test
    void shouldRejectWhenValueIsZeroOrNegative() {
        var cuenta = cuenta(EstadoCuenta.ACTIVA, 1_000_000L);

        assertThatThrownBy(() -> ReglasTransferencia.validarDebito(cuenta, 0L, 0L))
                .isInstanceOfSatisfying(ReglaNegocioException.class,
                        e -> assertThat(e.getMotivo()).isEqualTo(MotivoRechazo.VALOR_INVALIDO));
    }
}
