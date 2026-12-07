package co.com.andina.model.common;

/** Dos solicitudes concurrentes con la misma Idempotency-Key; el perdedor relee la transferencia ganadora. */
public class SolicitudDuplicadaException extends RuntimeException {

    public SolicitudDuplicadaException(Throwable causa) {
        super("Idempotency-Key duplicada", causa);
    }
}
