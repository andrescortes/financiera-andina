package co.com.andina.api.transferencia;

import co.com.andina.model.common.AccesoDenegadoException;
import co.com.andina.model.common.IdempotenciaConflictoException;
import co.com.andina.model.common.MotivoRechazo;
import co.com.andina.model.common.ReglaNegocioException;
import co.com.andina.model.common.RecursoNoEncontradoException;
import co.com.andina.model.transferencia.EstadoTransferencia;
import co.com.andina.model.transferencia.Transferencia;
import co.com.andina.usecase.cuenta.ConsultarSaldoUseCase;
import co.com.andina.usecase.cuenta.SaldoCuenta;
import co.com.andina.usecase.transferencia.ConsultarTransferenciaUseCase;
import co.com.andina.usecase.transferencia.CrearTransferenciaUseCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TransferenciaControllerTest {

    private static final String CUERPO = """
            {"cuenta_origen":"4401-0002","entidad_destino":"0051","cuenta_destino":"5502318841",
             "tipo_cuenta_destino":"AHORROS","documento_beneficiario":"CC 1020445871",
             "nombre_beneficiario":"Camila Duarte","valor":350000}""";

    private CrearTransferenciaUseCase crear;
    private ConsultarTransferenciaUseCase consultar;
    private ConsultarSaldoUseCase saldo;
    private MockMvc mvc;

    @BeforeEach
    void preparar() {
        crear = Mockito.mock(CrearTransferenciaUseCase.class);
        consultar = Mockito.mock(ConsultarTransferenciaUseCase.class);
        saldo = Mockito.mock(ConsultarSaldoUseCase.class);
        mvc = MockMvcBuilders.standaloneSetup(new TransferenciaController(crear, consultar, saldo))
                .setControllerAdvice(new ManejadorErrores()).build();
    }

    @Test
    void crear_solicitudValida_responde201ConElContrato() throws Exception {
        when(crear.ejecutar(any())).thenReturn(transferencia());

        mvc.perform(post("/transferencias").contentType(MediaType.APPLICATION_JSON).content(CUERPO)
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .header("X-Documento-Cliente", "CC 1017224590"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("PENDIENTE"))
                .andExpect(jsonPath("$.valor").value(350000))
                .andExpect(jsonPath("$.gmf").value(1400))
                .andExpect(jsonPath("$.fecha_creacion").value("2026-11-19T09:12:00-05:00"))
                .andExpect(jsonPath("$.motivo_rechazo").doesNotExist());
    }

    @Test
    void crear_sinDocumentoDelCliente_responde400() throws Exception {
        mvc.perform(post("/transferencias").contentType(MediaType.APPLICATION_JSON).content(CUERPO))
                .andExpect(status().isBadRequest());
    }

    @Test
    void crear_cuerpoMalformado_responde400() throws Exception {
        mvc.perform(post("/transferencias").contentType(MediaType.APPLICATION_JSON).content("{no es json")
                        .header("X-Documento-Cliente", "CC 1"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void crear_cuentaAjena_responde403() throws Exception {
        when(crear.ejecutar(any())).thenThrow(new AccesoDenegadoException());

        mvc.perform(post("/transferencias").contentType(MediaType.APPLICATION_JSON).content(CUERPO)
                        .header("X-Documento-Cliente", "CC 1"))
                .andExpect(status().isForbidden());
    }

    @Test
    void crear_llaveReutilizadaConOtroCuerpo_responde409() throws Exception {
        when(crear.ejecutar(any())).thenThrow(new IdempotenciaConflictoException());

        mvc.perform(post("/transferencias").contentType(MediaType.APPLICATION_JSON).content(CUERPO)
                        .header("X-Documento-Cliente", "CC 1"))
                .andExpect(status().isConflict());
    }

    @Test
    void crear_reglaDeNegocio_responde422ConElMotivo() throws Exception {
        when(crear.ejecutar(any())).thenThrow(new ReglaNegocioException(MotivoRechazo.FONDOS_INSUFICIENTES));

        mvc.perform(post("/transferencias").contentType(MediaType.APPLICATION_JSON).content(CUERPO)
                        .header("X-Documento-Cliente", "CC 1"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("FONDOS_INSUFICIENTES"));
    }

    @Test
    void obtener_noExiste_responde404() throws Exception {
        when(consultar.ejecutar(any(), any())).thenThrow(new RecursoNoEncontradoException());

        mvc.perform(get("/transferencias/" + UUID.randomUUID()).header("X-Documento-Cliente", "CC 1"))
                .andExpect(status().isNotFound());
    }

    @Test
    void obtener_idNoUuid_responde400() throws Exception {
        mvc.perform(get("/transferencias/abc").header("X-Documento-Cliente", "CC 1"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void saldo_titular_respondeContratoConOffsetDeBogota() throws Exception {
        when(saldo.ejecutar("4401-0002", "CC 1"))
                .thenReturn(new SaldoCuenta("4401-0002", 1_000_810, 1_000_810, Instant.parse("2026-11-19T14:12:00Z")));

        mvc.perform(get("/cuentas/4401-0002/saldo").header("X-Documento-Cliente", "CC 1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saldo_contable").value(1000810))
                .andExpect(jsonPath("$.saldo_disponible").value(1000810))
                .andExpect(jsonPath("$.fecha_consulta").value("2026-11-19T09:12:00-05:00"));
    }

    private static Transferencia transferencia() {
        return Transferencia.builder().id(UUID.randomUUID()).idempotencyKey(UUID.randomUUID())
                .valor(350_000).gmf(1_400).estado(EstadoTransferencia.PENDIENTE)
                .fechaCreacion(Instant.parse("2026-11-19T14:12:00Z")).build();
    }
}
