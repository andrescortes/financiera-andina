package co.com.andina.model.common;

/** El recurso no existe o no es del cliente; HTTP 404. */
public class RecursoNoEncontradoException extends RuntimeException {

    public RecursoNoEncontradoException() {
        super("Recurso no encontrado");
    }
}
