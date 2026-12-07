package co.com.andina.api.transferencia;

import co.com.andina.model.transferencia.Transferencia;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record TransferenciaResponse(
        UUID id,
        String estado,
        long valor,
        long gmf,
        @JsonProperty("fecha_creacion") OffsetDateTime fechaCreacion,
        @JsonProperty("motivo_rechazo") String motivoRechazo) {

    private static final ZoneOffset BOGOTA = ZoneOffset.ofHours(-5);

    public static TransferenciaResponse desde(Transferencia t) {
        return new TransferenciaResponse(t.getId(), t.getEstado().name(), t.getValor(), t.getGmf(),
                aBogota(t.getFechaCreacion()),
                t.getMotivoRechazo() == null ? null : t.getMotivoRechazo().name());
    }

    static OffsetDateTime aBogota(Instant instante) {
        return instante == null ? null : instante.atOffset(BOGOTA);
    }
}
