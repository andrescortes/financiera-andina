package co.com.andina.model.common;

/** La Idempotency-Key ya se uso con un cuerpo distinto; HTTP 409. */
public class IdempotenciaConflictoException extends RuntimeException {

    public IdempotenciaConflictoException() {
        super("La Idempotency-Key ya se uso con una solicitud distinta");
    }
}
