package co.com.andina.api.transferencia;

import co.com.andina.model.common.AccesoDenegadoException;
import co.com.andina.model.common.IdempotenciaConflictoException;
import co.com.andina.model.common.ReglaNegocioException;
import co.com.andina.model.common.RecursoNoEncontradoException;
import co.com.andina.model.common.SolicitudInvalidaException;
import com.fasterxml.jackson.annotation.JsonInclude;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Traduce excepciones del dominio a HTTP sin filtrar datos personales ni detalles internos. */
@RestControllerAdvice
public class ManejadorErrores {

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Error(String codigo, String mensaje) {
    }

    @ExceptionHandler({SolicitudInvalidaException.class, HttpMessageNotReadableException.class,
            HttpMediaTypeNotSupportedException.class})
    public ResponseEntity<Error> solicitudInvalida(Exception e) {
        String mensaje = e instanceof SolicitudInvalidaException ? e.getMessage() : "Cuerpo de la solicitud invalido";
        return respuesta(HttpStatus.BAD_REQUEST, "SOLICITUD_INVALIDA", mensaje);
    }

    @ExceptionHandler(AccesoDenegadoException.class)
    public ResponseEntity<Error> accesoDenegado(AccesoDenegadoException e) {
        return respuesta(HttpStatus.FORBIDDEN, "CUENTA_NO_PERTENECE_AL_CLIENTE", e.getMessage());
    }

    @ExceptionHandler(RecursoNoEncontradoException.class)
    public ResponseEntity<Error> noEncontrado(RecursoNoEncontradoException e) {
        return respuesta(HttpStatus.NOT_FOUND, "NO_ENCONTRADO", e.getMessage());
    }

    @ExceptionHandler(IdempotenciaConflictoException.class)
    public ResponseEntity<Error> conflicto(IdempotenciaConflictoException e) {
        return respuesta(HttpStatus.CONFLICT, "IDEMPOTENCY_KEY_REUTILIZADA", e.getMessage());
    }

    @ExceptionHandler(ReglaNegocioException.class)
    public ResponseEntity<Error> reglaNegocio(ReglaNegocioException e) {
        return respuesta(HttpStatus.UNPROCESSABLE_ENTITY, e.getMotivo().name(), e.getMessage());
    }

    private static ResponseEntity<Error> respuesta(HttpStatus estado, String codigo, String mensaje) {
        return ResponseEntity.status(estado).body(new Error(codigo, mensaje));
    }
}
