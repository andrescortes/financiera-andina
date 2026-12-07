package co.com.andina.jpa.transferencia;

import co.com.andina.model.transferencia.EstadoTransferencia;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TransferenciaJpaRepository extends JpaRepository<TransferenciaEntity, UUID> {

    Optional<TransferenciaEntity> findByIdempotencyKey(UUID idempotencyKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from TransferenciaEntity t where t.id = :id")
    Optional<TransferenciaEntity> buscarConBloqueo(@Param("id") UUID id);

    @Query("select t from TransferenciaEntity t where t.estado = :estado and t.fechaCreacion < :limite "
            + "order by t.fechaCreacion asc")
    List<TransferenciaEntity> buscarPorEstadoAntesDe(@Param("estado") EstadoTransferencia estado,
                                                     @Param("limite") Instant limite, Pageable pagina);
}
