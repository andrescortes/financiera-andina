package co.com.andina.model.transferencia;

import co.com.andina.model.common.MotivoRechazo;
import lombok.Builder;
import lombok.Getter;

import java.time.Instant;
import java.util.UUID;

@Getter
@Builder(toBuilder = true)
public class Transferencia {
    private final UUID id;
    private final UUID idempotencyKey;
    /** Hash del cuerpo para distinguir un reintento legitimo de una llave reutilizada con otro cuerpo. */
    private final String hashSolicitud;
    private final String cuentaOrigen;
    private final String entidadDestino;
    private final String cuentaDestino;
    private final String tipoCuentaDestino;
    private final String documentoBeneficiario;
    private final String nombreBeneficiario;
    private final long valor;
    private final long gmf;
    private final EstadoTransferencia estado;
    private final MotivoRechazo motivoRechazo;
    /** Se asigna una sola vez; es la misma en todo reintento hacia la RCI. */
    private final String referenciaRci;
    private final Instant fechaCreacion;
    private final Instant fechaActualizacion;

    public Transferencia exitosa() {
        exigirPendiente();
        return toBuilder().estado(EstadoTransferencia.EXITOSA).build();
    }

    public Transferencia rechazada(MotivoRechazo motivo) {
        exigirPendiente();
        return toBuilder().estado(EstadoTransferencia.RECHAZADA).motivoRechazo(motivo).build();
    }

    private void exigirPendiente() {
        if (estado != EstadoTransferencia.PENDIENTE) {
            throw new IllegalStateException("La transferencia ya esta en estado final: " + estado);
        }
    }
}
