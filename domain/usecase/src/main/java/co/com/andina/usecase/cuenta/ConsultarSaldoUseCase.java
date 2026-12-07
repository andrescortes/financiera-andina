package co.com.andina.usecase.cuenta;

import co.com.andina.model.common.RecursoNoEncontradoException;
import co.com.andina.model.cuenta.gateways.CuentaRepository;

import java.time.Clock;

public class ConsultarSaldoUseCase {

    private final CuentaRepository cuentas;
    private final Clock clock;

    public ConsultarSaldoUseCase(CuentaRepository cuentas, Clock clock) {
        this.cuentas = cuentas;
        this.clock = clock;
    }

    /** Lee los saldos materializados: costo constante, sin recorrer movimientos. */
    public SaldoCuenta ejecutar(String numero, String documentoCliente) {
        return cuentas.buscarPorNumero(numero)
                .filter(c -> c.perteneceA(documentoCliente))
                .map(c -> new SaldoCuenta(c.getNumero(), c.getSaldoContable(), c.getSaldoDisponible(),
                        clock.instant()))
                .orElseThrow(RecursoNoEncontradoException::new);
    }
}
