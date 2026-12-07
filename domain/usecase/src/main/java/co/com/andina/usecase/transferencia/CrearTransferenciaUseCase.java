package co.com.andina.usecase.transferencia;

import co.com.andina.model.common.AccesoDenegadoException;
import co.com.andina.model.common.IdempotenciaConflictoException;
import co.com.andina.model.common.MotivoRechazo;
import co.com.andina.model.common.ReglaNegocioException;
import co.com.andina.model.common.SolicitudDuplicadaException;
import co.com.andina.model.common.UnidadDeTrabajo;
import co.com.andina.model.cuenta.Cuenta;
import co.com.andina.model.cuenta.gateways.CuentaRepository;
import co.com.andina.model.movimiento.ConceptoMovimiento;
import co.com.andina.model.movimiento.EstadoMovimiento;
import co.com.andina.model.movimiento.Movimiento;
import co.com.andina.model.movimiento.TipoMovimiento;
import co.com.andina.model.movimiento.gateways.MovimientoRepository;
import co.com.andina.model.transferencia.EstadoTransferencia;
import co.com.andina.model.transferencia.GmfCalculator;
import co.com.andina.model.transferencia.ReglasTransferencia;
import co.com.andina.model.transferencia.Transferencia;
import co.com.andina.model.transferencia.gateways.TransferenciaRepository;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.UUID;

/**
 * Registra la transferencia y sus movimientos en una sola operacion atomica y, ya confirmada, la envia a la RCI.
 */
public class CrearTransferenciaUseCase {

    static final ZoneId ZONA_COLOMBIA = ZoneId.of("America/Bogota");

    private final CuentaRepository cuentas;
    private final MovimientoRepository movimientos;
    private final TransferenciaRepository transferencias;
    private final UnidadDeTrabajo unidadDeTrabajo;
    private final EnviarOrdenRciUseCase envioRci;
    private final Clock clock;

    public CrearTransferenciaUseCase(CuentaRepository cuentas, MovimientoRepository movimientos,
                                     TransferenciaRepository transferencias, UnidadDeTrabajo unidadDeTrabajo,
                                     EnviarOrdenRciUseCase envioRci, Clock clock) {
        this.cuentas = cuentas;
        this.movimientos = movimientos;
        this.transferencias = transferencias;
        this.unidadDeTrabajo = unidadDeTrabajo;
        this.envioRci = envioRci;
        this.clock = clock;
    }

    public Transferencia ejecutar(CrearTransferenciaCommand comando) {
        UUID llave = SolicitudTransferencia.validar(comando);
        String huella = SolicitudTransferencia.huella(comando);

        Cuenta origen = cuentas.buscarPorNumero(comando.cuentaOrigen())
                .filter(c -> c.perteneceA(comando.documentoCliente()))
                .orElseThrow(AccesoDenegadoException::new);

        var existente = transferencias.buscarPorIdempotencyKey(llave);
        if (existente.isPresent()) {
            return reutilizar(existente.get(), huella);
        }
        try {
            var registrada = unidadDeTrabajo.ejecutar(() -> registrar(comando, llave, huella, origen));
            // Fuera de la transaccion: la RCI puede tardar hasta el timeout del cliente.
            return envioRci.ejecutar(registrada);
        } catch (SolicitudDuplicadaException carrera) {
            // Otra peticion con la misma llave gano la carrera: se devuelve su resultado.
            return reutilizar(transferencias.buscarPorIdempotencyKey(llave).orElseThrow(() -> carrera), huella);
        }
    }

    private Transferencia reutilizar(Transferencia existente, String huella) {
        if (!existente.getHashSolicitud().equals(huella)) {
            throw new IdempotenciaConflictoException();
        }
        return existente;
    }

    private Transferencia registrar(CrearTransferenciaCommand comando, UUID llave, String huella, Cuenta origen) {
        Instant ahora = clock.instant();
        long valor = comando.valor();
        long gmf = GmfCalculator.calcular(valor, origen.isExentaGmf(), acumuladoDelMes(origen, ahora));
        ReglasTransferencia.validarDebito(origen, valor, gmf);

        UUID id = UUID.randomUUID();
        Transferencia pendiente = transferencias.guardar(Transferencia.builder()
                .id(id)
                .idempotencyKey(llave)
                .hashSolicitud(huella)
                .cuentaOrigen(origen.getNumero())
                .entidadDestino(comando.entidadDestino())
                .cuentaDestino(comando.cuentaDestino())
                .tipoCuentaDestino(comando.tipoCuentaDestino())
                .documentoBeneficiario(comando.documentoBeneficiario())
                .nombreBeneficiario(comando.nombreBeneficiario())
                .valor(valor)
                .gmf(gmf)
                .estado(EstadoTransferencia.PENDIENTE)
                .referenciaRci(generarReferencia(id))
                .fechaCreacion(ahora)
                .fechaActualizacion(ahora)
                .build());

        if (!cuentas.debitarSiHayFondos(origen.getNumero(), valor + gmf)) {
            throw new ReglaNegocioException(MotivoRechazo.FONDOS_INSUFICIENTES);
        }
        movimientos.guardar(debito(origen, ConceptoMovimiento.TRANSFERENCIA, valor, id, ahora));
        if (gmf > 0) {
            movimientos.guardar(debito(origen, ConceptoMovimiento.GMF, gmf, id, ahora));
        }
        return pendiente;
    }

    private long acumuladoDelMes(Cuenta origen, Instant ahora) {
        if (!origen.isExentaGmf()) {
            return 0L;
        }
        ZonedDateTime inicio = ahora.atZone(ZONA_COLOMBIA).toLocalDate().withDayOfMonth(1)
                .atStartOfDay(ZONA_COLOMBIA);
        return movimientos.acumuladoDebitosGravables(origen.getNumero(), inicio.toInstant(),
                inicio.plusMonths(1).toInstant());
    }

    private static Movimiento debito(Cuenta cuenta, ConceptoMovimiento concepto, long valor, UUID transferenciaId,
                                     Instant fecha) {
        return Movimiento.builder()
                .id(UUID.randomUUID())
                .cuenta(cuenta.getNumero())
                .fecha(fecha)
                .concepto(concepto)
                .tipo(TipoMovimiento.DEBITO)
                .valor(valor)
                .estado(EstadoMovimiento.APLICADO)
                .transferenciaId(transferenciaId)
                .build();
    }

    /** Hasta 16 alfanumericos (contrato RCI); derivada del id para que sea estable en todo reintento. */
    static String generarReferencia(UUID id) {
        return "CFA" + id.toString().replace("-", "").substring(0, 13).toUpperCase();
    }
}

