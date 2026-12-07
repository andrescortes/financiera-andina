package co.com.andina.model.transferencia;

import co.com.andina.model.common.MotivoRechazo;
import co.com.andina.model.common.ReglaNegocioException;
import co.com.andina.model.cuenta.Cuenta;

public final class ReglasTransferencia {

    public static final long TOPE_POR_OPERACION = 20_000_000L;

    private ReglasTransferencia() {
    }

    /** El disponible debe cubrir el valor y su GMF; el orden de las reglas define el motivo reportado. */
    public static void validarDebito(Cuenta cuenta, long valor, long gmf) {
        if (valor <= 0) {
            throw new ReglaNegocioException(MotivoRechazo.VALOR_INVALIDO);
        }
        if (!cuenta.admiteDebitos()) {
            throw new ReglaNegocioException(MotivoRechazo.CUENTA_NO_ACTIVA);
        }
        if (valor > TOPE_POR_OPERACION) {
            throw new ReglaNegocioException(MotivoRechazo.TOPE_EXCEDIDO);
        }
        if (valor + gmf > cuenta.getSaldoDisponible()) {
            throw new ReglaNegocioException(MotivoRechazo.FONDOS_INSUFICIENTES);
        }
    }
}
