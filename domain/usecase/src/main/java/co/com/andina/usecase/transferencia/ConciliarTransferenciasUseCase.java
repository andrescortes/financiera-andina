package co.com.andina.usecase.transferencia;

import co.com.andina.model.transferencia.EstadoTransferencia;
import co.com.andina.model.transferencia.Transferencia;
import co.com.andina.model.transferencia.gateways.TransferenciaRepository;

import java.time.Clock;
import java.time.Duration;

/** Resuelve las pendientes que quedaron sin respuesta de la RCI (timeouts, caidas, EN_PROCESO). */
public class ConciliarTransferenciasUseCase {

    static final Duration ANTIGUEDAD_MINIMA = Duration.ofSeconds(30);
    static final int LOTE_MAXIMO = 100;

    private final TransferenciaRepository transferencias;
    private final EnviarOrdenRciUseCase envio;
    private final Clock clock;

    public ConciliarTransferenciasUseCase(TransferenciaRepository transferencias, EnviarOrdenRciUseCase envio,
                                          Clock clock) {
        this.transferencias = transferencias;
        this.envio = envio;
        this.clock = clock;
    }

    /** @return cantidad de transferencias que llegaron a un estado final en esta pasada */
    public int ejecutar() {
        var limite = clock.instant().minus(ANTIGUEDAD_MINIMA);
        int resueltas = 0;
        for (var pendiente : transferencias.buscarPendientesCreadasAntesDe(limite, LOTE_MAXIMO)) {
            if (conciliarAislada(pendiente)) {
                resueltas++;
            }
        }
        return resueltas;
    }

    /** Una pendiente problematica no debe impedir que se concilie el resto del lote. */
    private boolean conciliarAislada(Transferencia pendiente) {
        try {
            return envio.conciliar(pendiente).getEstado() != EstadoTransferencia.PENDIENTE;
        } catch (RuntimeException e) {
            return false;
        }
    }
}
