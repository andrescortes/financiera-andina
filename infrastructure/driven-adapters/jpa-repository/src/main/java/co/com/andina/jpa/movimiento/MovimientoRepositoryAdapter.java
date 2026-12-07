package co.com.andina.jpa.movimiento;

import co.com.andina.model.movimiento.ConceptoMovimiento;
import co.com.andina.model.movimiento.EstadoMovimiento;
import co.com.andina.model.movimiento.Movimiento;
import co.com.andina.model.movimiento.TipoMovimiento;
import co.com.andina.model.movimiento.gateways.MovimientoRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Repository
class MovimientoRepositoryAdapter implements MovimientoRepository {

    private static final List<ConceptoMovimiento> CONCEPTOS_GRAVABLES = List.of(
            ConceptoMovimiento.TRANSFERENCIA, ConceptoMovimiento.RETIRO);

    private final MovimientoJpaRepository repository;

    MovimientoRepositoryAdapter(MovimientoJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public Movimiento guardar(Movimiento movimiento) {
        return repository.save(MovimientoEntity.from(movimiento)).toDomain();
    }

    @Override
    @Transactional(readOnly = true)
    public long acumuladoDebitosGravables(String cuenta, Instant desde, Instant hasta) {
        return repository.sumarDebitos(cuenta, TipoMovimiento.DEBITO, EstadoMovimiento.APLICADO,
                CONCEPTOS_GRAVABLES, desde, hasta);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Movimiento> buscarPorTransferencia(UUID transferenciaId) {
        return repository.findByTransferenciaId(transferenciaId).stream()
                .map(MovimientoEntity::toDomain)
                .toList();
    }

    @Override
    @Transactional
    public void actualizarEstadoPorTransferencia(UUID transferenciaId, EstadoMovimiento nuevoEstado) {
        repository.actualizarEstado(transferenciaId, nuevoEstado);
    }
}
