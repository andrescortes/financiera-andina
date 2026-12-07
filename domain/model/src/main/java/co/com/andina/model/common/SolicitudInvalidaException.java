package co.com.andina.model.common;

/** Datos de entrada invalidos; el entry point la traduce a HTTP 400. */
public class SolicitudInvalidaException extends RuntimeException {

    public SolicitudInvalidaException(String mensaje) {
        super(mensaje);
    }
}
