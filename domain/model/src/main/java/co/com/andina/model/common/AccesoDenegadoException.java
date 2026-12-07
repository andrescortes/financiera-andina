package co.com.andina.model.common;

/** La cuenta no pertenece al cliente autenticado; HTTP 403. No distingue "no existe" para evitar enumeracion. */
public class AccesoDenegadoException extends RuntimeException {

    public AccesoDenegadoException() {
        super("La cuenta de origen no pertenece al cliente");
    }
}
