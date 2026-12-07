package co.com.andina.model.common;

/** Otro proceso (envio o conciliacion) ya llevo la transferencia a un estado final. */
public class TransferenciaYaFinalizadaException extends RuntimeException {

    public TransferenciaYaFinalizadaException() {
        super("La transferencia ya fue finalizada");
    }
}
