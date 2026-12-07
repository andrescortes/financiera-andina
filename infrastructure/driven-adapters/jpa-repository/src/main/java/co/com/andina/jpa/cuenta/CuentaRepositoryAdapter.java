package co.com.andina.jpa.cuenta;

import co.com.andina.model.cuenta.Cuenta;
import co.com.andina.model.cuenta.EstadoCuenta;
import co.com.andina.model.cuenta.gateways.CuentaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Repository
class CuentaRepositoryAdapter implements CuentaRepository {

    private final CuentaJpaRepository repository;

    CuentaRepositoryAdapter(CuentaJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Cuenta> buscarPorNumero(String numero) {
        return repository.findById(numero).map(CuentaEntity::toDomain);
    }

    @Override
    @Transactional
    public boolean debitarSiHayFondos(String numero, long monto) {
        return repository.debitarSiHayFondos(numero, monto, EstadoCuenta.ACTIVA) == 1;
    }

    @Override
    @Transactional
    public void acreditar(String numero, long monto) {
        if (repository.acreditar(numero, monto) != 1) {
            throw new IllegalStateException("Cuenta inexistente al acreditar: " + numero);
        }
    }
}
