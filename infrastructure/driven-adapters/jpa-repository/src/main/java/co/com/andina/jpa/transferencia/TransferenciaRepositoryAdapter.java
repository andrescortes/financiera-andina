package co.com.andina.jpa.transferencia;

import co.com.andina.model.common.SolicitudDuplicadaException;
import co.com.andina.model.common.TransferenciaYaFinalizadaException;
import co.com.andina.model.transferencia.EstadoTransferencia;
import co.com.andina.model.transferencia.Transferencia;
import co.com.andina.model.transferencia.gateways.TransferenciaRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.data.domain.PageRequest;


import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
class TransferenciaRepositoryAdapter implements TransferenciaRepository {

    private static final String ACTOR_CREACION = "SERVICIO_TRANSFERENCIAS";

    private final TransferenciaJpaRepository repository;
    private final TransferenciaAuditoriaJpaRepository auditoria;
    private final Clock clock;

    TransferenciaRepositoryAdapter(TransferenciaJpaRepository repository,
                                   TransferenciaAuditoriaJpaRepository auditoria,
                                   Clock clock) {
        this.repository = repository;
        this.auditoria = auditoria;
        this.clock = clock;
    }

    @Override
    @Transactional
    public Transferencia guardar(Transferencia transferencia) {
        // saveAndFlush: la violacion de la llave unica de idempotencia debe aflorar aqui, no al commit.
        var guardada = guardarSolicitud(transferencia);
        auditoria.save(TransferenciaAuditoriaEntity.of(guardada.getId(), null, guardada.getEstado(),
                null, ACTOR_CREACION, clock.instant()));
        return guardada.toDomain();
    }

    private TransferenciaEntity guardarSolicitud(Transferencia transferencia) {
        try {
            return repository.saveAndFlush(TransferenciaEntity.from(transferencia));
        } catch (DataIntegrityViolationException e) {
            throw new SolicitudDuplicadaException(e);
        }
    }

    @Override
    @Transactional
    public Transferencia actualizar(Transferencia transferencia, String actor) {
        var entity = repository.buscarConBloqueo(transferencia.getId())
                .orElseThrow(() -> new IllegalStateException("Transferencia inexistente: " + transferencia.getId()));
        var estadoAnterior = entity.getEstado();
        if (estadoAnterior != EstadoTransferencia.PENDIENTE) {
            throw new TransferenciaYaFinalizadaException();
        }
        var ahora = clock.instant();
        entity.aplicarEstado(transferencia.getEstado(), transferencia.getMotivoRechazo(), ahora);
        var motivo = transferencia.getMotivoRechazo() == null ? null : transferencia.getMotivoRechazo().name();
        auditoria.save(TransferenciaAuditoriaEntity.of(entity.getId(), estadoAnterior, entity.getEstado(),
                motivo, actor, ahora));
        return repository.saveAndFlush(entity).toDomain();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Transferencia> buscarPorId(UUID id) {
        return repository.findById(id).map(TransferenciaEntity::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Transferencia> buscarPorIdempotencyKey(UUID idempotencyKey) {
        return repository.findByIdempotencyKey(idempotencyKey).map(TransferenciaEntity::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Transferencia> buscarPendientesCreadasAntesDe(Instant limite, int maximo) {
        return repository.buscarPorEstadoAntesDe(EstadoTransferencia.PENDIENTE, limite, PageRequest.of(0, maximo))
                .stream().map(TransferenciaEntity::toDomain).toList();
    }
}

