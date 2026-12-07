package co.com.andina.model.rci;

import co.com.andina.model.common.MotivoRechazo;

/** Resultado unificado de enviar o consultar una orden; los fallos de transporte se modelan como resultado. */
public record ResultadoRci(Tipo tipo, MotivoRechazo motivo) {

    public enum Tipo {
        ACEPTADA,
        RECHAZADA,
        /** La RCI informa que sigue procesando la orden. */
        EN_PROCESO,
        /** 503: la RCI garantiza que no registro la orden. */
        NO_DISPONIBLE,
        /** Timeout o corte: la orden pudo quedar registrada; solo se resuelve consultando. */
        SIN_RESPUESTA,
        /** Consulta 404: la RCI nunca recibio la orden. */
        NO_REGISTRADA
    }

    public static ResultadoRci de(Tipo tipo) {
        return new ResultadoRci(tipo, null);
    }

    public static ResultadoRci rechazada(MotivoRechazo motivo) {
        return new ResultadoRci(Tipo.RECHAZADA, motivo);
    }
}
