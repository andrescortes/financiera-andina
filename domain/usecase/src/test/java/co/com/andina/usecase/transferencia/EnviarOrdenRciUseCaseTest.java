package co.com.andina.usecase.transferencia;

import co.com.andina.model.common.MotivoRechazo;
import co.com.andina.model.cuenta.EstadoCuenta;
import co.com.andina.model.movimiento.EstadoMovimiento;
import co.com.andina.model.rci.ResultadoRci;
import co.com.andina.model.rci.ResultadoRci.Tipo;
import co.com.andina.model.transferencia.EstadoTransferencia;
import co.com.andina.model.transferencia.Transferencia;
import co.com.andina.usecase.Fakes;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.UUID;

import static co.com.andina.usecase.Fakes.cuenta;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EnviarOrdenRciUseCaseTest {

    private static final String DOC = "CC 1017224590";
    private static final long SALDO_INICIAL = 1_000_810L;

    private Fakes.Cuentas cuentas;
    private Fakes.Movimientos movimientos;
    private Fakes.Transferencias transferencias;
    private Fakes.Rci rci;
    private CrearTransferenciaUseCase crear;
    private EnviarOrdenRciUseCase envio;
    private ConciliarTransferenciasUseCase conciliacion;

    @BeforeEach
    void preparar() {
        cuentas = new Fakes.Cuentas().con(cuenta("4401-0002", DOC, false, EstadoCuenta.ACTIVA, SALDO_INICIAL, SALDO_INICIAL));
        movimientos = new Fakes.Movimientos();
        transferencias = new Fakes.Transferencias();
        rci = new Fakes.Rci();
        var unidad = new Fakes.UnidadPasante();
        envio = new EnviarOrdenRciUseCase(rci, cuentas, movimientos, transferencias, unidad);
        crear = new CrearTransferenciaUseCase(cuentas, movimientos, transferencias, unidad, envio, Fakes.RELOJ);
        conciliacion = new ConciliarTransferenciasUseCase(transferencias, envio,
                java.time.Clock.offset(Fakes.RELOJ, Duration.ofMinutes(5)));
    }

    @Test
    void ejecutar_rciAcepta_quedaExitosaYConservaElDebito() {
        rci.alEnviar = ResultadoRci.de(Tipo.ACEPTADA);

        var resultado = crear.ejecutar(comando());

        assertEquals(EstadoTransferencia.EXITOSA, resultado.getEstado());
        assertEquals(SALDO_INICIAL - 351_400, saldo());
        assertEquals(1, rci.enviadas.size());
        assertEquals(resultado.getReferenciaRci(), rci.enviadas.get(0).referencia());
    }

    @Test
    void ejecutar_rciRechazaPorCuentaInexistente_rechazaYReversaValorMasGmf() {
        rci.alEnviar = ResultadoRci.rechazada(MotivoRechazo.RCI_CUENTA_INEXISTENTE);

        var resultado = crear.ejecutar(comando());

        assertEquals(EstadoTransferencia.RECHAZADA, resultado.getEstado());
        assertEquals(MotivoRechazo.RCI_CUENTA_INEXISTENTE, resultado.getMotivoRechazo());
        assertEquals(SALDO_INICIAL, saldo());
        assertTrue(movimientos.datos.stream().allMatch(m -> m.getEstado() == EstadoMovimiento.REVERSADO));
    }

    @Test
    void ejecutar_rci503_rechazaPorNoDisponibleYReversa() {
        rci.alEnviar = ResultadoRci.de(Tipo.NO_DISPONIBLE);

        var resultado = crear.ejecutar(comando());

        assertEquals(MotivoRechazo.RCI_NO_DISPONIBLE, resultado.getMotivoRechazo());
        assertEquals(SALDO_INICIAL, saldo());
    }

    @Test
    void ejecutar_rciNoResponde_quedaPendienteSinReversar() {
        var resultado = crear.ejecutar(comando());

        assertEquals(EstadoTransferencia.PENDIENTE, resultado.getEstado());
        assertEquals(SALDO_INICIAL - 351_400, saldo());
    }

    @Test
    void conciliar_rciYaAcepto_cierraExitosaSinReenviar() {
        var pendiente = crear.ejecutar(comando());
        rci.alConsultar = ResultadoRci.de(Tipo.ACEPTADA);

        assertEquals(1, conciliacion.ejecutar());

        assertEquals(EstadoTransferencia.EXITOSA, estadoDe(pendiente));
        assertEquals(1, rci.enviadas.size());
    }

    @Test
    void conciliar_rciRechazo_reversaLosFondos() {
        var pendiente = crear.ejecutar(comando());
        rci.alConsultar = ResultadoRci.rechazada(MotivoRechazo.RCI_DOCUMENTO_NO_COINCIDE);

        conciliacion.ejecutar();

        assertEquals(EstadoTransferencia.RECHAZADA, estadoDe(pendiente));
        assertEquals(SALDO_INICIAL, saldo());
    }

    @Test
    void conciliar_rciSigueEnProceso_dejaPendiente() {
        var pendiente = crear.ejecutar(comando());
        rci.alConsultar = ResultadoRci.de(Tipo.EN_PROCESO);

        assertEquals(0, conciliacion.ejecutar());

        assertEquals(EstadoTransferencia.PENDIENTE, estadoDe(pendiente));
        assertEquals(1, rci.enviadas.size());
    }

    @Test
    void conciliar_rciNuncaLaRecibio_reenviaConLaMismaReferencia() {
        var pendiente = crear.ejecutar(comando());
        rci.alConsultar = ResultadoRci.de(Tipo.NO_REGISTRADA);
        rci.alEnviar = ResultadoRci.de(Tipo.ACEPTADA);

        conciliacion.ejecutar();

        assertEquals(2, rci.enviadas.size());
        assertEquals(pendiente.getReferenciaRci(), rci.enviadas.get(1).referencia());
        assertEquals(EstadoTransferencia.EXITOSA, estadoDe(pendiente));
    }

    @Test
    void conciliar_pendienteReciente_noSeToca() {
        crear.ejecutar(comando());
        var sinEspera = new ConciliarTransferenciasUseCase(transferencias, envio, Fakes.RELOJ);
        rci.alConsultar = ResultadoRci.de(Tipo.ACEPTADA);

        assertEquals(0, sinEspera.ejecutar());
    }

    @Test
    void conciliar_dosPasadasSobreLaMismaRechazada_noReversaDosVeces() {
        var pendiente = crear.ejecutar(comando());
        rci.alConsultar = ResultadoRci.rechazada(MotivoRechazo.RCI_CUENTA_CERRADA);

        conciliacion.ejecutar();
        conciliacion.ejecutar();

        assertEquals(SALDO_INICIAL, saldo());
        assertEquals(EstadoTransferencia.RECHAZADA, estadoDe(pendiente));
    }

    private long saldo() {
        return cuentas.datos.get("4401-0002").getSaldoDisponible();
    }

    private EstadoTransferencia estadoDe(Transferencia t) {
        return transferencias.datos.get(t.getId()).getEstado();
    }

    private static CrearTransferenciaCommand comando() {
        return new CrearTransferenciaCommand(UUID.randomUUID().toString(), DOC, "4401-0002", "0051",
                "5502318841", "AHORROS", "CC 1", "Camila", 350_000L);
    }
}
