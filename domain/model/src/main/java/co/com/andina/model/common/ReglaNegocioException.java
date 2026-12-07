package co.com.andina.model.common;

import lombok.Getter;

/** Violacion de una regla de negocio; el entry point la traduce a HTTP 422. */
@Getter
public class ReglaNegocioException extends RuntimeException {

    private final transient MotivoRechazo motivo;

    public ReglaNegocioException(MotivoRechazo motivo) {
        super(motivo.getDescripcion());
        this.motivo = motivo;
    }
}
