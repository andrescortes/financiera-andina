package co.com.andina.config;

import co.com.andina.usecase.transferencia.ConciliarTransferenciasUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/** Dispara la conciliacion de transferencias pendientes con la RCI. */
@Configuration
@EnableScheduling
public class ConciliacionScheduler {

    private static final Logger LOG = LoggerFactory.getLogger(ConciliacionScheduler.class);

    private final ConciliarTransferenciasUseCase conciliacion;

    public ConciliacionScheduler(ConciliarTransferenciasUseCase conciliacion) {
        this.conciliacion = conciliacion;
    }

    @Scheduled(fixedDelayString = "${rci.conciliacion.intervalo-ms:30000}",
            initialDelayString = "${rci.conciliacion.intervalo-ms:30000}")
    void conciliar() {
        try {
            int resueltas = conciliacion.ejecutar();
            if (resueltas > 0) {
                LOG.info("Conciliacion RCI: {} transferencias resueltas", resueltas);
            }
        } catch (RuntimeException e) {
            LOG.error("Conciliacion RCI fallida", e);
        }
    }
}
