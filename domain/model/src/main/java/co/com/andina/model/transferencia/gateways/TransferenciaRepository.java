package co.com.andina.model.transferencia.gateways;

import co.com.andina.model.transferencia.Transferencia;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TransferenciaRepository {

    /** Falla si la idempotency key ya existe (restriccion unica en BD). */
    Transferencia guardar(Transferencia transferencia);

    /**
     * Persiste el cambio de estado y deja traza en la auditoria. Bloquea la fila y lanza
     * TransferenciaYaFinalizadaException si otra transaccion ya la llevo a un estado final.
     */
    Transferencia actualizar(Transferencia transferencia, String actor);

    Optional<Transferencia> buscarPorId(UUID id);

    Optional<Transferencia> buscarPorIdempotencyKey(UUID idempotencyKey);

    /** Pendientes creadas antes del limite, las mas antiguas primero. */
    List<Transferencia> buscarPendientesCreadasAntesDe(Instant limite, int maximo);
}
