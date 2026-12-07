package co.com.andina.model.movimiento.gateways;

import co.com.andina.model.movimiento.EstadoMovimiento;
import co.com.andina.model.movimiento.Movimiento;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface MovimientoRepository {

    Movimiento guardar(Movimiento movimiento);

    /** Suma de debitos TRANSFERENCIA/RETIRO APLICADOS en [desde, hasta); base de la exencion del GMF. */
    long acumuladoDebitosGravables(String cuenta, Instant desde, Instant hasta);

    List<Movimiento> buscarPorTransferencia(UUID transferenciaId);

    void actualizarEstadoPorTransferencia(UUID transferenciaId, EstadoMovimiento nuevoEstado);
}
