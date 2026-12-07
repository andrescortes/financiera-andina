package co.com.andina.model.transferencia;

/** Calculo puro del GMF (4 por mil), con exencion mensual por acumulado. */
public final class GmfCalculator {

    public static final long TOPE_EXENCION_MENSUAL = 18_330_900L;
    private static final long TASA_POR_MIL = 4L;
    private static final long MIL = 1_000L;

    private GmfCalculator() {
    }

    /**
     * @param valorDebito           valor del debito por TRANSFERENCIA o RETIRO
     * @param exenta                si la cuenta tiene exenta_gmf=SI
     * @param acumuladoExentoPrevio debitos TRANSFERENCIA/RETIRO aplicados en el mes calendario (sin GMF)
     */
    public static long calcular(long valorDebito, boolean exenta, long acumuladoExentoPrevio) {
        long baseGravable = exenta ? excedenteSobreTope(valorDebito, acumuladoExentoPrevio) : valorDebito;
        return (baseGravable * TASA_POR_MIL + MIL / 2) / MIL;
    }

    private static long excedenteSobreTope(long valorDebito, long acumuladoPrevio) {
        long excedenteTotal = Math.max(0L, acumuladoPrevio + valorDebito - TOPE_EXENCION_MENSUAL);
        long excedentePrevio = Math.max(0L, acumuladoPrevio - TOPE_EXENCION_MENSUAL);
        return excedenteTotal - excedentePrevio;
    }
}
