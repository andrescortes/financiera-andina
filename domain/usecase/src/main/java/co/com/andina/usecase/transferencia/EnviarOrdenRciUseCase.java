package co.com.andina.usecase.transferencia;

import co.com.andina.model.common.TransferenciaYaFinalizadaException;
import co.com.andina.model.common.UnidadDeTrabajo;
import co.com.andina.model.cuenta.gateways.CuentaRepository;
import co.com.andina.model.movimiento.EstadoMovimiento;
import co.com.andina.model.movimiento.gateways.MovimientoRepository;
import co.com.andina.model.rci.OrdenRci;
import co.com.andina.model.rci.ResultadoRci;
import co.com.andina.model.rci.gateways.RciGateway;
import co.com.andina.model.common.MotivoRechazo;
import co.com.andina.model.transferencia.EstadoTransferencia;
import co.com.andina.model.transferencia.Transferencia;
import co.com.andina.model.transferencia.gateways.TransferenciaRepository;

/**
 * Lleva una transferencia PENDIENTE a un estado final coherente con la RCI. La llamada a la RCI nunca
 * ocurre dentro de una transaccion; solo el cierre (estado + reverso de fondos) es atomico.
 */
public class EnviarOrdenRciUseCase {

    static final String ACTOR_ENVIO = "RCI_ENVIO";
    static final String ACTOR_CONCILIACION = "RCI_CONCILIACION";

    private final RciGateway rci;
    private final CuentaRepository cuentas;
    private final MovimientoRepository movimientos;
    private final TransferenciaRepository transferencias;
    private final UnidadDeTrabajo unidadDeTrabajo;

    public EnviarOrdenRciUseCase(RciGateway rci, CuentaRepository cuentas, MovimientoRepository movimientos,
                                 TransferenciaRepository transferencias, UnidadDeTrabajo unidadDeTrabajo) {
        this.rci = rci;
        this.cuentas = cuentas;
        this.movimientos = movimientos;
        this.transferencias = transferencias;
        this.unidadDeTrabajo = unidadDeTrabajo;
    }

    /** Primer envio, justo despues de registrar la transferencia. */
    public Transferencia ejecutar(Transferencia transferencia) {
        if (transferencia.getEstado() != EstadoTransferencia.PENDIENTE) {
            return transferencia;
        }
        return cerrar(transferencia, rci.enviar(orden(transferencia)), ACTOR_ENVIO);
    }

    /**
     * Reintento de una pendiente: primero se pregunta a la RCI (el reenvio a ciegas podria duplicar el
     * efecto si el original quedo en proceso). Solo si la RCI nunca la recibio se reenvia, con la misma
     * referencia.
     */
    public Transferencia conciliar(Transferencia transferencia) {
        if (transferencia.getEstado() != EstadoTransferencia.PENDIENTE) {
            return transferencia;
        }
        ResultadoRci consulta = rci.consultar(transferencia.getReferenciaRci());
        if (consulta.tipo() == ResultadoRci.Tipo.NO_REGISTRADA) {
            consulta = rci.enviar(orden(transferencia));
        }
        return cerrar(transferencia, consulta, ACTOR_CONCILIACION);
    }

    private Transferencia cerrar(Transferencia t, ResultadoRci resultado, String actor) {
        try {
            return switch (resultado.tipo()) {
                case ACEPTADA -> unidadDeTrabajo.ejecutar(() -> transferencias.actualizar(t.exitosa(), actor));
                case RECHAZADA -> revertir(t, resultado.motivo(), actor);
                case NO_DISPONIBLE -> revertir(t, MotivoRechazo.RCI_NO_DISPONIBLE, actor);
                case EN_PROCESO, SIN_RESPUESTA, NO_REGISTRADA -> t;
            };
        } catch (TransferenciaYaFinalizadaException concurrente) {
            return transferencias.buscarPorId(t.getId()).orElse(t);
        }
    }

    private Transferencia revertir(Transferencia t, MotivoRechazo motivo, String actor) {
        return unidadDeTrabajo.ejecutar(() -> {
            // El cambio de estado va primero: bloquea la fila y evita un doble reverso concurrente.
            Transferencia rechazada = transferencias.actualizar(t.rechazada(motivo), actor);
            cuentas.acreditar(t.getCuentaOrigen(), t.getValor() + t.getGmf());
            movimientos.actualizarEstadoPorTransferencia(t.getId(), EstadoMovimiento.REVERSADO);
            return rechazada;
        });
    }

    private static OrdenRci orden(Transferencia t) {
        return new OrdenRci(t.getReferenciaRci(), t.getEntidadDestino(), t.getCuentaDestino(),
                t.getTipoCuentaDestino(), t.getDocumentoBeneficiario(), t.getNombreBeneficiario(), t.getValor());
    }
}
