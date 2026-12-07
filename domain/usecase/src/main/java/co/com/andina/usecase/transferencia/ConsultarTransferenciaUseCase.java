package co.com.andina.usecase.transferencia;

import co.com.andina.model.common.RecursoNoEncontradoException;
import co.com.andina.model.cuenta.gateways.CuentaRepository;
import co.com.andina.model.transferencia.Transferencia;
import co.com.andina.model.transferencia.gateways.TransferenciaRepository;

import java.util.UUID;

public class ConsultarTransferenciaUseCase {

    private final TransferenciaRepository transferencias;
    private final CuentaRepository cuentas;

    public ConsultarTransferenciaUseCase(TransferenciaRepository transferencias, CuentaRepository cuentas) {
        this.transferencias = transferencias;
        this.cuentas = cuentas;
    }

    /** Responde "no encontrada" tanto si no existe como si pertenece a otro cliente. */
    public Transferencia ejecutar(UUID id, String documentoCliente) {
        return transferencias.buscarPorId(id)
                .filter(t -> cuentas.buscarPorNumero(t.getCuentaOrigen())
                        .map(c -> c.perteneceA(documentoCliente))
                        .orElse(false))
                .orElseThrow(RecursoNoEncontradoException::new);
    }
}
