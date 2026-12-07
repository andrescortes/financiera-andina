package co.com.andina.model.rci;

public record OrdenRci(String referencia, String entidadDestino, String cuentaDestino, String tipoCuentaDestino,
                       String documentoBeneficiario, String nombreBeneficiario, long valor) {

    /** Evita que datos de terceros terminen en logs o trazas de excepcion. */
    @Override
    public String toString() {
        return "OrdenRci[referencia=" + referencia + ", entidadDestino=" + entidadDestino + ", valor=" + valor + "]";
    }
}
