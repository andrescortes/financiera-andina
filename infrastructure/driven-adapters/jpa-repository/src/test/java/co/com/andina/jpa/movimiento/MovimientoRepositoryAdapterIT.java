package co.com.andina.jpa.movimiento;

import co.com.andina.jpa.PostgresIntegrationTest;
import co.com.andina.model.movimiento.ConceptoMovimiento;
import co.com.andina.model.movimiento.EstadoMovimiento;
import co.com.andina.model.movimiento.Movimiento;
import co.com.andina.model.movimiento.TipoMovimiento;
import co.com.andina.model.movimiento.gateways.MovimientoRepository;
import co.com.andina.model.transferencia.EstadoTransferencia;
import co.com.andina.model.transferencia.Transferencia;
import co.com.andina.model.transferencia.gateways.TransferenciaRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MovimientoRepositoryAdapterIT extends PostgresIntegrationTest {

    private static final Instant NOVIEMBRE_INICIO = Instant.parse("2026-11-01T05:00:00Z");
    private static final Instant DICIEMBRE_INICIO = Instant.parse("2026-12-01T05:00:00Z");

    @Autowired
    MovimientoRepository movimientos;
    @Autowired
    TransferenciaRepository transferencias;

    private UUID transferenciaPersistida() {
        var llave = UUID.randomUUID();
        var ahora = Instant.parse("2026-11-20T15:00:00Z");
        return transferencias.guardar(Transferencia.builder()
                .id(UUID.randomUUID())
                .idempotencyKey(llave)
                .hashSolicitud("hash-de-prueba")
                .cuentaOrigen("4401-0006")
                .entidadDestino("0007")
                .cuentaDestino("123456789")
                .tipoCuentaDestino("AHORROS")
                .documentoBeneficiario("CC 1")
                .nombreBeneficiario("Beneficiario Prueba")
                .valor(100_000L)
                .gmf(0L)
                .estado(EstadoTransferencia.PENDIENTE)
                .referenciaRci(String.format("T%015x", llave.getMostSignificantBits() & 0xFFFFFFFFFFFFFFFL))
                .fechaCreacion(ahora)
                .fechaActualizacion(ahora)
                .build()).getId();
    }

    @Test
    void acumuladoDebitosGravables_cuentaSembrada_sumaTransferenciasYRetirosAplicados() {
        // 9.500.000 (transferencia) + 8.400.000 (retiro) del seed del enunciado.
        assertEquals(17_900_000L, movimientos.acumuladoDebitosGravables("4401-0001", NOVIEMBRE_INICIO, DICIEMBRE_INICIO));
    }

    @Test
    void acumuladoDebitosGravables_ignoraGmfYMovimientosReversados() {
        var transferenciaId = transferenciaPersistida();
        movimientos.guardar(movimiento("4401-0002", ConceptoMovimiento.TRANSFERENCIA, 100_000L,
                EstadoMovimiento.REVERSADO, transferenciaId));

        // Seed: 397.600 de transferencia; el GMF de 1.590 no cuenta y el reversado tampoco.
        assertEquals(397_600L, movimientos.acumuladoDebitosGravables("4401-0002", NOVIEMBRE_INICIO, DICIEMBRE_INICIO));
    }

    @Test
    void acumuladoDebitosGravables_fueraDelRango_noSuma() {
        assertEquals(0L, movimientos.acumuladoDebitosGravables("4401-0001", DICIEMBRE_INICIO,
                DICIEMBRE_INICIO.plusSeconds(86_400)));
    }

    @Test
    void actualizarEstadoPorTransferencia_marcaTodosLosMovimientosDeLaTransferencia() {
        var transferenciaId = transferenciaPersistida();
        movimientos.guardar(movimiento("4401-0006", ConceptoMovimiento.TRANSFERENCIA, 1_000_000L,
                EstadoMovimiento.APLICADO, transferenciaId));
        movimientos.guardar(movimiento("4401-0006", ConceptoMovimiento.GMF, 4_000L,
                EstadoMovimiento.APLICADO, transferenciaId));

        movimientos.actualizarEstadoPorTransferencia(transferenciaId, EstadoMovimiento.REVERSADO);

        var resultado = movimientos.buscarPorTransferencia(transferenciaId);
        assertEquals(2, resultado.size());
        assertEquals(2, resultado.stream().filter(m -> m.getEstado() == EstadoMovimiento.REVERSADO).count());
    }

    private static Movimiento movimiento(String cuenta, ConceptoMovimiento concepto, long valor,
                                         EstadoMovimiento estado, UUID transferenciaId) {
        return Movimiento.builder()
                .id(UUID.randomUUID())
                .cuenta(cuenta)
                .fecha(Instant.parse("2026-11-20T15:00:00Z"))
                .concepto(concepto)
                .tipo(TipoMovimiento.DEBITO)
                .valor(valor)
                .estado(estado)
                .transferenciaId(transferenciaId)
                .build();
    }
}
