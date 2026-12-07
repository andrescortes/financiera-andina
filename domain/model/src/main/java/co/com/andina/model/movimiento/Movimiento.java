package co.com.andina.model.movimiento;

import lombok.Builder;
import lombok.Getter;

import java.time.Instant;
import java.util.UUID;

@Getter
@Builder(toBuilder = true)
public class Movimiento {
    private final UUID id;
    private final String cuenta;
    private final Instant fecha;
    private final ConceptoMovimiento concepto;
    private final TipoMovimiento tipo;
    private final long valor;
    private final EstadoMovimiento estado;
    /** Transferencia que origino el movimiento; nulo para movimientos migrados u otros canales. */
    private final UUID transferenciaId;
}
