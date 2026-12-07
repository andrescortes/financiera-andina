package co.com.andina.jpa.cuenta;

import co.com.andina.model.cuenta.EstadoCuenta;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CuentaJpaRepository extends JpaRepository<CuentaEntity, String> {

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update CuentaEntity c
               set c.saldoContable = c.saldoContable - :monto,
                   c.saldoDisponible = c.saldoDisponible - :monto
             where c.numero = :numero and c.estado = :estado and c.saldoDisponible >= :monto
            """)
    int debitarSiHayFondos(@Param("numero") String numero,
                           @Param("monto") long monto,
                           @Param("estado") EstadoCuenta estado);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update CuentaEntity c
               set c.saldoContable = c.saldoContable + :monto,
                   c.saldoDisponible = c.saldoDisponible + :monto
             where c.numero = :numero
            """)
    int acreditar(@Param("numero") String numero, @Param("monto") long monto);
}
