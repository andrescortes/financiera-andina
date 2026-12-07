package co.com.andina.model.cuenta;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDate;

/**
 * Los saldos se materializan en la cuenta y se actualizan junto con cada movimiento:
 * evita recalcular con SUM sobre el historial (causa raiz del incidente del 30 de octubre).
 */
@Getter
@Builder(toBuilder = true)
public class Cuenta {
    private final String numero;
    private final String titular;
    private final String documento;
    private final TipoCuenta tipo;
    private final EstadoCuenta estado;
    private final boolean exentaGmf;
    private final LocalDate apertura;
    private final long saldoContable;
    private final long saldoDisponible;

    public boolean admiteDebitos() {
        return estado == EstadoCuenta.ACTIVA;
    }

    public boolean perteneceA(String documentoCliente) {
        return documento != null && documento.equals(documentoCliente);
    }
}
