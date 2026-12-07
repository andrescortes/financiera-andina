package co.com.andina.api.transferencia;

import com.fasterxml.jackson.annotation.JsonProperty;

public record TransferenciaRequest(
        @JsonProperty("cuenta_origen") String cuentaOrigen,
        @JsonProperty("entidad_destino") String entidadDestino,
        @JsonProperty("cuenta_destino") String cuentaDestino,
        @JsonProperty("tipo_cuenta_destino") String tipoCuentaDestino,
        @JsonProperty("documento_beneficiario") String documentoBeneficiario,
        @JsonProperty("nombre_beneficiario") String nombreBeneficiario,
        Long valor) {
}
