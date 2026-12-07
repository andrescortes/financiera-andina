package co.com.andina.usecase.transferencia;

import co.com.andina.model.common.AccesoDenegadoException;
import co.com.andina.model.common.IdempotenciaConflictoException;
import co.com.andina.model.common.MotivoRechazo;
import co.com.andina.model.common.ReglaNegocioException;
import co.com.andina.model.common.SolicitudInvalidaException;
import co.com.andina.model.cuenta.EstadoCuenta;
import co.com.andina.model.movimiento.ConceptoMovimiento;
import co.com.andina.model.transferencia.EstadoTransferencia;
import co.com.andina.usecase.Fakes;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static co.com.andina.usecase.Fakes.cuenta;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CrearTransferenciaUseCaseTest {

    private static final String DOC_ANDRES = "CC 1017224590";

    private Fakes.Cuentas cuentas;
    private Fakes.Movimientos movimientos;
    private Fakes.Transferencias transferencias;
    private Fakes.Rci rci;
    private CrearTransferenciaUseCase useCase;

    @BeforeEach
    void preparar() {
        cuentas = new Fakes.Cuentas()
                .con(cuenta("4401-0002", DOC_ANDRES, false, EstadoCuenta.ACTIVA, 1_000_810, 1_000_810))
                .con(cuenta("4401-0001", "CC 43512887", true, EstadoCuenta.ACTIVA, 7_100_000, 7_100_000))
                .con(cuenta("4401-0005", "CC 52884019", true, EstadoCuenta.BLOQUEADA, 3_200_000, 3_200_000));
        movimientos = new Fakes.Movimientos();
        transferencias = new Fakes.Transferencias();
        rci = new Fakes.Rci();
        var unidad = new Fakes.UnidadPasante();
        useCase = new CrearTransferenciaUseCase(cuentas, movimientos, transferencias, unidad,
                new EnviarOrdenRciUseCase(rci, cuentas, movimientos, transferencias, unidad), Fakes.RELOJ);
    }

    @Test
    void ejecutar_cuentaNoExenta_debitaValorMasGmfYRegistraDosMovimientos() {
        var resultado = useCase.ejecutar(comando(UUID.randomUUID(), "4401-0002", 350_000L));

        assertEquals(EstadoTransferencia.PENDIENTE, resultado.getEstado());
        assertEquals(1_400L, resultado.getGmf());
        assertEquals(1_000_810 - 351_400, cuentas.datos.get("4401-0002").getSaldoDisponible());
        assertEquals(2, movimientos.datos.size());
        assertTrue(movimientos.datos.stream().anyMatch(m -> m.getConcepto() == ConceptoMovimiento.GMF
                && m.getValor() == 1_400L));
    }

    @Test
    void ejecutar_cuentaExentaBajoElTope_noCobraGmfNiRegistraMovimientoGmf() {
        var resultado = useCase.ejecutar(comando(UUID.randomUUID(), "4401-0001", 1_000_000L, "CC 43512887"));

        assertEquals(0L, resultado.getGmf());
        assertEquals(1, movimientos.datos.size());
    }

    @Test
    void ejecutar_cuentaExentaQueSuperaElTope_cobraGmfSoloSobreElExcedente() {
        movimientos.acumuladoGravable = 17_900_000L;

        var resultado = useCase.ejecutar(comando(UUID.randomUUID(), "4401-0001", 1_000_000L, "CC 43512887"));

        // Excedente = 17.900.000 + 1.000.000 - 18.330.900 = 569.100 -> 4 por mil = 2.276,4 -> 2.276
        assertEquals(2_276L, resultado.getGmf());
        assertEquals(2, movimientos.datos.size());
    }

    @Test
    void ejecutar_cuentaDeOtroCliente_lanzaAccesoDenegado() {
        var otro = new CrearTransferenciaCommand(UUID.randomUUID().toString(), "CC 999", "4401-0002", "0051",
                "5502318841", "AHORROS", "CC 1", "Camila", 1_000L);

        assertThrows(AccesoDenegadoException.class, () -> useCase.ejecutar(otro));
        assertTrue(movimientos.datos.isEmpty());
    }

    @Test
    void ejecutar_cuentaInexistente_lanzaAccesoDenegadoSinRevelarExistencia() {
        assertThrows(AccesoDenegadoException.class,
                () -> useCase.ejecutar(comando(UUID.randomUUID(), "9999-0000", 1_000L)));
    }

    @Test
    void ejecutar_valorSuperaElDisponible_lanzaFondosInsuficientesSinMoverSaldo() {
        var ex = assertThrows(ReglaNegocioException.class,
                () -> useCase.ejecutar(comando(UUID.randomUUID(), "4401-0002", 1_000_000L)));

        assertEquals(MotivoRechazo.FONDOS_INSUFICIENTES, ex.getMotivo());
        assertEquals(1_000_810, cuentas.datos.get("4401-0002").getSaldoDisponible());
        assertTrue(movimientos.datos.isEmpty());
    }

    @Test
    void ejecutar_valorPorEncimaDelTope_lanzaTopeExcedido() {
        var ex = assertThrows(ReglaNegocioException.class,
                () -> useCase.ejecutar(comando(UUID.randomUUID(), "4401-0001", 20_000_001L, "CC 43512887")));

        assertEquals(MotivoRechazo.TOPE_EXCEDIDO, ex.getMotivo());
    }

    @Test
    void ejecutar_cuentaBloqueada_lanzaCuentaNoActiva() {
        var ex = assertThrows(ReglaNegocioException.class,
                () -> useCase.ejecutar(comando(UUID.randomUUID(), "4401-0005", 1_000L, "CC 52884019")));

        assertEquals(MotivoRechazo.CUENTA_NO_ACTIVA, ex.getMotivo());
    }

    @Test
    void ejecutar_mismaLlaveYMismoCuerpo_devuelveLaMismaTransferenciaSinDebitarDeNuevo() {
        var llave = UUID.randomUUID();
        var primera = useCase.ejecutar(comando(llave, "4401-0002", 350_000L));

        var segunda = useCase.ejecutar(comando(llave, "4401-0002", 350_000L));

        assertSame(primera, segunda);
        assertEquals(2, movimientos.datos.size());
        assertEquals(1_000_810 - 351_400, cuentas.datos.get("4401-0002").getSaldoDisponible());
    }

    @Test
    void ejecutar_mismaLlaveConCuerpoDistinto_lanzaConflicto() {
        var llave = UUID.randomUUID();
        useCase.ejecutar(comando(llave, "4401-0002", 350_000L));

        assertThrows(IdempotenciaConflictoException.class,
                () -> useCase.ejecutar(comando(llave, "4401-0002", 100_000L)));
    }

    @Test
    void ejecutar_carreraConLaMismaLlave_devuelveLaTransferenciaGanadora() {
        var llave = UUID.randomUUID();
        var otrosMovimientos = new Fakes.Movimientos();
        var otrasTransferencias = new Fakes.Transferencias();
        var unidadAparte = new Fakes.UnidadPasante();
        var ganadora = new CrearTransferenciaUseCase(cuentas, otrosMovimientos, otrasTransferencias, unidadAparte,
                new EnviarOrdenRciUseCase(rci, cuentas, otrosMovimientos, otrasTransferencias, unidadAparte),
                Fakes.RELOJ).ejecutar(comando(llave, "4401-0002", 350_000L));
        transferencias.ganadoraOculta(ganadora);

        var resultado = useCase.ejecutar(comando(llave, "4401-0002", 350_000L));

        assertEquals(ganadora.getId(), resultado.getId());
    }

    @Test
    void ejecutar_llaveQueNoEsUuid_lanzaSolicitudInvalida() {
        var invalido = new CrearTransferenciaCommand("no-es-uuid", DOC_ANDRES, "4401-0002", "0051",
                "5502318841", "AHORROS", "CC 1", "Camila", 1_000L);

        assertThrows(SolicitudInvalidaException.class, () -> useCase.ejecutar(invalido));
    }

    @Test
    void ejecutar_entidadDestinoDesconocida_lanzaSolicitudInvalida() {
        var invalido = new CrearTransferenciaCommand(UUID.randomUUID().toString(), DOC_ANDRES, "4401-0002", "9999",
                "5502318841", "AHORROS", "CC 1", "Camila", 1_000L);

        assertThrows(SolicitudInvalidaException.class, () -> useCase.ejecutar(invalido));
    }

    @Test
    void ejecutar_valorCeroONulo_lanzaSolicitudInvalida() {
        assertThrows(SolicitudInvalidaException.class,
                () -> useCase.ejecutar(comando(UUID.randomUUID(), "4401-0002", 0L)));
        assertThrows(SolicitudInvalidaException.class,
                () -> useCase.ejecutar(comando(UUID.randomUUID(), "4401-0002", null)));
    }

    @Test
    void generarReferencia_respetaElContratoDeLaRci() {
        var referencia = CrearTransferenciaUseCase.generarReferencia(UUID.randomUUID());

        assertTrue(referencia.matches("[A-Z0-9]{1,16}"), referencia);
        assertEquals(16, referencia.length());
    }

    private static CrearTransferenciaCommand comando(UUID llave, String origen, Long valor) {
        return comando(llave, origen, valor, DOC_ANDRES);
    }

    private static CrearTransferenciaCommand comando(UUID llave, String origen, Long valor, String documento) {
        return new CrearTransferenciaCommand(llave.toString(), documento, origen, "0051", "5502318841",
                "AHORROS", "CC 1020445871", "Camila Duarte", valor);
    }
}

