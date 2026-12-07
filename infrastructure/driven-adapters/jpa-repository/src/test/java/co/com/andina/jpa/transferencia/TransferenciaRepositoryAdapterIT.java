package co.com.andina.jpa.transferencia;

import co.com.andina.jpa.PostgresIntegrationTest;
import co.com.andina.model.common.MotivoRechazo;
import co.com.andina.model.transferencia.EstadoTransferencia;
import co.com.andina.model.transferencia.Transferencia;
import co.com.andina.model.transferencia.gateways.TransferenciaRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import co.com.andina.model.common.SolicitudDuplicadaException;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TransferenciaRepositoryAdapterIT extends PostgresIntegrationTest {

    @Autowired
    TransferenciaRepository transferencias;
    @Autowired
    JdbcClient jdbc;

    @Test
    void guardar_nuevaTransferencia_sePuedeBuscarPorIdempotencyKeyYDejaAuditoria() {
        var guardada = transferencias.guardar(pendiente(UUID.randomUUID()));

        var encontrada = transferencias.buscarPorIdempotencyKey(guardada.getIdempotencyKey()).orElseThrow();

        assertEquals(guardada.getId(), encontrada.getId());
        assertEquals(EstadoTransferencia.PENDIENTE, encontrada.getEstado());
        assertEquals(1, contarAuditoria(guardada.getId()));
    }

    @Test
    void guardar_idempotencyKeyRepetida_violaLaRestriccionUnica() {
        var llave = UUID.randomUUID();
        transferencias.guardar(pendiente(llave));

        assertThrows(SolicitudDuplicadaException.class, () -> transferencias.guardar(pendiente(llave)));
    }

    @Test
    void actualizar_aRechazada_persisteMotivoYRegistraActorEnAuditoria() {
        var guardada = transferencias.guardar(pendiente(UUID.randomUUID()));

        var rechazada = transferencias.actualizar(guardada.rechazada(MotivoRechazo.FONDOS_INSUFICIENTES), "CASO_USO");

        assertEquals(EstadoTransferencia.RECHAZADA, rechazada.getEstado());
        assertEquals(MotivoRechazo.FONDOS_INSUFICIENTES, rechazada.getMotivoRechazo());
        assertEquals(2, contarAuditoria(guardada.getId()));
        var actor = jdbc.sql("select actor from transferencia_auditoria where transferencia_id = :id and estado_nuevo = 'RECHAZADA'")
                .param("id", guardada.getId()).query(String.class).single();
        assertEquals("CASO_USO", actor);
    }

    @Test
    void actualizar_aExitosa_cambiaElEstado() {
        var guardada = transferencias.guardar(pendiente(UUID.randomUUID()));

        transferencias.actualizar(guardada.exitosa(), "CASO_USO");

        assertEquals(EstadoTransferencia.EXITOSA, transferencias.buscarPorId(guardada.getId()).orElseThrow().getEstado());
    }

    @Test
    void buscarPorId_inexistente_devuelveVacio() {
        assertTrue(transferencias.buscarPorId(UUID.randomUUID()).isEmpty());
    }

    private long contarAuditoria(UUID transferenciaId) {
        return jdbc.sql("select count(*) from transferencia_auditoria where transferencia_id = :id")
                .param("id", transferenciaId).query(Long.class).single();
    }

    private static Transferencia pendiente(UUID idempotencyKey) {
        var ahora = Instant.parse("2026-11-20T15:00:00Z");
        return Transferencia.builder()
                .id(UUID.randomUUID())
                .idempotencyKey(idempotencyKey)
                .hashSolicitud("hash-de-prueba")
                .cuentaOrigen("4401-0001")
                .entidadDestino("0007")
                .cuentaDestino("123456789")
                .tipoCuentaDestino("AHORROS")
                .documentoBeneficiario("CC 1")
                .nombreBeneficiario("Beneficiario Prueba")
                .valor(100_000L)
                .gmf(0L)
                .estado(EstadoTransferencia.PENDIENTE)
                .referenciaRci(String.format("T%015x", idempotencyKey.getMostSignificantBits() & 0xFFFFFFFFFFFFFFFL))
                .fechaCreacion(ahora)
                .fechaActualizacion(ahora)
                .build();
    }
}
