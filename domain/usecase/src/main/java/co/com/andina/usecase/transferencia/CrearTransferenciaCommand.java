package co.com.andina.usecase.transferencia;

/** Solicitud de transferencia ya extraida del transporte (HTTP); el dominio no conoce encabezados ni JSON. */
public record CrearTransferenciaCommand(
        String idempotencyKey,
        String documentoCliente,
        String cuentaOrigen,
        String entidadDestino,
        String cuentaDestino,
        String tipoCuentaDestino,
        String documentoBeneficiario,
        String nombreBeneficiario,
        Long valor) {

    /** Solo ultimos 4 digitos de la cuenta destino; nunca documentos ni nombres (datos de terceros). */
    @Override
    public String toString() {
        return "CrearTransferenciaCommand[idempotencyKey=" + idempotencyKey + ", entidadDestino=" + entidadDestino
                + ", cuentaDestino=****" + ultimos4(cuentaDestino) + ", valor=" + valor + "]";
    }

    private static String ultimos4(String valor) {
        return valor == null || valor.length() <= 4 ? "" : valor.substring(valor.length() - 4);
    }
}
