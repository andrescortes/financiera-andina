package co.com.andina.model.cuenta.gateways;

import co.com.andina.model.cuenta.Cuenta;

import java.util.Optional;

public interface CuentaRepository {

    Optional<Cuenta> buscarPorNumero(String numero);

    /**
     * Debito atomico y de seccion critica minima: solo descuenta si la cuenta esta ACTIVA y el
     * disponible alcanza. No recorre movimientos.
     *
     * @return true si el debito se aplico
     */
    boolean debitarSiHayFondos(String numero, long monto);

    /** Devuelve a la cuenta un debito previo (rechazo de la transferencia). */
    void acreditar(String numero, long monto);
}
