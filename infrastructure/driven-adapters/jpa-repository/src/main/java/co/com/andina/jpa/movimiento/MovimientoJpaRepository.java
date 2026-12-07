package co.com.andina.jpa.movimiento;

import co.com.andina.model.movimiento.ConceptoMovimiento;
import co.com.andina.model.movimiento.EstadoMovimiento;
import co.com.andina.model.movimiento.TipoMovimiento;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface MovimientoJpaRepository extends JpaRepository<MovimientoEntity, UUID> {

    @Query("""
            select coalesce(sum(m.valor), 0) from MovimientoEntity m
             where m.cuenta = :cuenta and m.tipo = :tipo and m.estado = :estado
               and m.concepto in :conceptos and m.fecha >= :desde and m.fecha < :hasta
            """)
    long sumarDebitos(@Param("cuenta") String cuenta,
                      @Param("tipo") TipoMovimiento tipo,
                      @Param("estado") EstadoMovimiento estado,
                      @Param("conceptos") Collection<ConceptoMovimiento> conceptos,
                      @Param("desde") Instant desde,
                      @Param("hasta") Instant hasta);

    List<MovimientoEntity> findByTransferenciaId(UUID transferenciaId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update MovimientoEntity m set m.estado = :estado where m.transferenciaId = :transferenciaId")
    int actualizarEstado(@Param("transferenciaId") UUID transferenciaId, @Param("estado") EstadoMovimiento estado);
}
