package co.com.andina.usecase;

import co.com.andina.model.common.SolicitudDuplicadaException;
import co.com.andina.model.common.UnidadDeTrabajo;
import co.com.andina.model.cuenta.Cuenta;
import co.com.andina.model.cuenta.EstadoCuenta;
import co.com.andina.model.cuenta.TipoCuenta;
import co.com.andina.model.cuenta.gateways.CuentaRepository;
import co.com.andina.model.movimiento.EstadoMovimiento;
import co.com.andina.model.movimiento.Movimiento;
import co.com.andina.model.movimiento.TipoMovimiento;
import co.com.andina.model.movimiento.gateways.MovimientoRepository;
import co.com.andina.model.rci.OrdenRci;
import co.com.andina.model.rci.ResultadoRci;
import co.com.andina.model.rci.gateways.RciGateway;
import co.com.andina.model.transferencia.EstadoTransferencia;
import co.com.andina.model.transferencia.Transferencia;
import co.com.andina.model.transferencia.gateways.TransferenciaRepository;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/** Dobles en memoria de los puertos; reemplazan a la BD en las pruebas unitarias de los casos de uso. */
public final class Fakes {

    public static final Clock RELOJ = Clock.fixed(Instant.parse("2026-11-20T15:00:00Z"), ZoneOffset.UTC);

    private Fakes() {
    }

    public static Cuenta cuenta(String numero, String documento, boolean exenta, EstadoCuenta estado,
                                long contable, long disponible) {
        return Cuenta.builder().numero(numero).titular("Titular").documento(documento).tipo(TipoCuenta.AHORROS)
                .estado(estado).exentaGmf(exenta).apertura(LocalDate.of(2020, 1, 1))
                .saldoContable(contable).saldoDisponible(disponible).build();
    }

    public static class Cuentas implements CuentaRepository {
        public final Map<String, Cuenta> datos = new HashMap<>();

        public Cuentas con(Cuenta c) {
            datos.put(c.getNumero(), c);
            return this;
        }

        @Override
        public Optional<Cuenta> buscarPorNumero(String numero) {
            return Optional.ofNullable(datos.get(numero));
        }

        @Override
        public boolean debitarSiHayFondos(String numero, long monto) {
            Cuenta c = datos.get(numero);
            if (c == null || !c.admiteDebitos() || c.getSaldoDisponible() < monto) {
                return false;
            }
            datos.put(numero, c.toBuilder().saldoContable(c.getSaldoContable() - monto)
                    .saldoDisponible(c.getSaldoDisponible() - monto).build());
            return true;
        }

        @Override
        public void acreditar(String numero, long monto) {
            Cuenta c = datos.get(numero);
            datos.put(numero, c.toBuilder().saldoContable(c.getSaldoContable() + monto)
                    .saldoDisponible(c.getSaldoDisponible() + monto).build());
        }
    }

    public static class Movimientos implements MovimientoRepository {
        public final List<Movimiento> datos = new ArrayList<>();
        public long acumuladoGravable;

        @Override
        public Movimiento guardar(Movimiento movimiento) {
            datos.add(movimiento);
            return movimiento;
        }

        @Override
        public long acumuladoDebitosGravables(String cuenta, Instant desde, Instant hasta) {
            return acumuladoGravable;
        }

        @Override
        public List<Movimiento> buscarPorTransferencia(UUID transferenciaId) {
            return datos.stream().filter(m -> transferenciaId.equals(m.getTransferenciaId())).toList();
        }

        @Override
        public void actualizarEstadoPorTransferencia(UUID transferenciaId, EstadoMovimiento nuevoEstado) {
            datos.replaceAll(m -> transferenciaId.equals(m.getTransferenciaId())
                    ? m.toBuilder().estado(nuevoEstado).build() : m);
        }

        public long debitos() {
            return datos.stream().filter(m -> m.getTipo() == TipoMovimiento.DEBITO).count();
        }
    }

    public static class Transferencias implements TransferenciaRepository {
        public final Map<UUID, Transferencia> datos = new HashMap<>();
        private Transferencia ocultaEnPrimeraLectura;

        /** Simula una carrera: la transferencia ya existe pero la primera busqueda por llave no la ve. */
        public void ganadoraOculta(Transferencia ganadora) {
            datos.put(ganadora.getId(), ganadora);
            ocultaEnPrimeraLectura = ganadora;
        }

        @Override
        public Transferencia guardar(Transferencia t) {
            if (datos.values().stream().anyMatch(x -> x.getIdempotencyKey().equals(t.getIdempotencyKey()))) {
                throw new SolicitudDuplicadaException(null);
            }
            datos.put(t.getId(), t);
            return t;
        }

        @Override
        public Transferencia actualizar(Transferencia t, String actor) {
            if (datos.get(t.getId()).getEstado() != EstadoTransferencia.PENDIENTE) {
                throw new co.com.andina.model.common.TransferenciaYaFinalizadaException();
            }
            datos.put(t.getId(), t);
            return t;
        }

        @Override
        public List<Transferencia> buscarPendientesCreadasAntesDe(Instant limite, int maximo) {
            return datos.values().stream()
                    .filter(t -> t.getEstado() == EstadoTransferencia.PENDIENTE
                            && t.getFechaCreacion().isBefore(limite))
                    .limit(maximo).toList();
        }

        @Override
        public Optional<Transferencia> buscarPorId(UUID id) {
            return Optional.ofNullable(datos.get(id));
        }

        @Override
        public Optional<Transferencia> buscarPorIdempotencyKey(UUID llave) {
            if (ocultaEnPrimeraLectura != null) {
                ocultaEnPrimeraLectura = null;
                return Optional.empty();
            }
            return datos.values().stream().filter(t -> t.getIdempotencyKey().equals(llave)).findFirst();
        }
    }

    public static class UnidadPasante implements UnidadDeTrabajo {
        @Override
        public <T> T ejecutar(Supplier<T> accion) {
            return accion.get();
        }
    }

    /** RCI programable: por defecto no responde, el peor caso para el estado de la transferencia. */
    public static class Rci implements RciGateway {
        public ResultadoRci alEnviar = ResultadoRci.de(ResultadoRci.Tipo.SIN_RESPUESTA);
        public ResultadoRci alConsultar = ResultadoRci.de(ResultadoRci.Tipo.SIN_RESPUESTA);
        public final List<OrdenRci> enviadas = new ArrayList<>();

        @Override
        public ResultadoRci enviar(OrdenRci orden) {
            enviadas.add(orden);
            return alEnviar;
        }

        @Override
        public ResultadoRci consultar(String referencia) {
            return alConsultar;
        }
    }
}


