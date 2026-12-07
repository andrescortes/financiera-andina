package co.com.andina.rci;

import co.com.andina.model.common.MotivoRechazo;
import co.com.andina.model.rci.OrdenRci;
import co.com.andina.model.rci.ResultadoRci.Tipo;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.json.JsonMapper;
import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.http.Fault;

import java.net.http.HttpClient;
import java.time.Duration;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.equalToJson;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Verifica que el cliente cumple el contrato publicado de la RCI v1 (enunciado 4.2) contra un simulador. */
class RciHttpClientContractTest {

    private static final String REF = "CFA0123456789ABC";

    @RegisterExtension
    static WireMockExtension rci = WireMockExtension.newInstance()
            .options(wireMockConfig().dynamicPort()).build();

    private RciHttpClient cliente;

    @BeforeEach
    void preparar() {
        var props = new RciProperties(rci.baseUrl(), "0012", Duration.ofSeconds(2), Duration.ofMillis(1500),
                null, null, null, null);
        cliente = new RciHttpClient(HttpClient.newHttpClient(), props, JsonMapper.builder().build());
    }

    @Test
    void enviar_cumpleElFormatoDeSolicitudDelContrato() {
        rci.stubFor(post("/rci/v1/ordenes").willReturn(aResponse().withStatus(200)
                .withBody("{\"referencia\":\"" + REF + "\",\"estado\":\"ACEPTADA\",\"codigo_rechazo\":null}")));

        var resultado = cliente.enviar(orden());

        assertEquals(Tipo.ACEPTADA, resultado.tipo());
        rci.verify(postRequestedFor(urlEqualTo("/rci/v1/ordenes"))
                .withHeader("X-Entidad-Origen", equalTo("0012"))
                .withHeader("Content-Type", equalTo("application/json"))
                .withRequestBody(equalToJson("""
                        {"referencia":"CFA0123456789ABC","entidad_destino":"0051","cuenta_destino":"5502318841",
                         "tipo_cuenta_destino":"AHORROS","documento_beneficiario":"CC 1","nombre_beneficiario":"Camila",
                         "valor":350000}""")));
    }

    @ParameterizedTest
    @CsvSource({"R01,RCI_CUENTA_INEXISTENTE", "R02,RCI_CUENTA_CERRADA", "R03,RCI_DOCUMENTO_NO_COINCIDE"})
    void enviar_rechazada_traduceElCodigoDeRechazo(String codigo, MotivoRechazo esperado) {
        rci.stubFor(post("/rci/v1/ordenes").willReturn(aResponse().withStatus(200)
                .withBody("{\"referencia\":\"" + REF + "\",\"estado\":\"RECHAZADA\",\"codigo_rechazo\":\"" + codigo + "\"}")));

        var resultado = cliente.enviar(orden());

        assertEquals(Tipo.RECHAZADA, resultado.tipo());
        assertEquals(esperado, resultado.motivo());
    }

    @Test
    void enviar_409_usaElResultadoOriginalDeLaReferencia() {
        rci.stubFor(post("/rci/v1/ordenes").willReturn(aResponse().withStatus(409)
                .withBody("{\"referencia\":\"" + REF + "\",\"estado\":\"ACEPTADA\",\"codigo_rechazo\":null}")));

        assertEquals(Tipo.ACEPTADA, cliente.enviar(orden()).tipo());
    }

    @Test
    void enviar_503_indicaQueLaOrdenNoFueRegistrada() {
        rci.stubFor(post("/rci/v1/ordenes").willReturn(aResponse().withStatus(503)));

        var resultado = cliente.enviar(orden());

        assertEquals(Tipo.NO_DISPONIBLE, resultado.tipo());
        assertNull(resultado.motivo());
    }

    @Test
    void enviar_respuestaMasLentaQueElTimeout_quedaSinRespuesta() {
        rci.stubFor(post("/rci/v1/ordenes").willReturn(aResponse().withStatus(200).withFixedDelay(3_000)
                .withBody("{\"estado\":\"ACEPTADA\"}")));

        assertEquals(Tipo.SIN_RESPUESTA, cliente.enviar(orden()).tipo());
    }

    @Test
    void enviar_conexionCortada_quedaSinRespuesta() {
        rci.stubFor(post("/rci/v1/ordenes").willReturn(aResponse().withFault(Fault.CONNECTION_RESET_BY_PEER)));

        assertEquals(Tipo.SIN_RESPUESTA, cliente.enviar(orden()).tipo());
    }

    @Test
    void enviar_cuerpoIlegibleOCodigoDesconocido_noInventaUnEstadoFinal() {
        rci.stubFor(post("/rci/v1/ordenes").willReturn(aResponse().withStatus(200)
                .withBody("{\"estado\":\"RECHAZADA\",\"codigo_rechazo\":\"R99\"}")));
        assertEquals(Tipo.SIN_RESPUESTA, cliente.enviar(orden()).tipo());

        rci.stubFor(post("/rci/v1/ordenes").willReturn(aResponse().withStatus(200).withBody("no es json")));
        assertEquals(Tipo.SIN_RESPUESTA, cliente.enviar(orden()).tipo());
    }

    @ParameterizedTest
    @CsvSource({"ACEPTADA,ACEPTADA", "EN_PROCESO,EN_PROCESO"})
    void consultar_200_traduceElEstado(String estadoRci, Tipo esperado) {
        rci.stubFor(get("/rci/v1/ordenes/" + REF).willReturn(aResponse().withStatus(200)
                .withBody("{\"referencia\":\"" + REF + "\",\"estado\":\"" + estadoRci + "\"}")));

        assertEquals(esperado, cliente.consultar(REF).tipo());
        rci.verify(WireMock.getRequestedFor(urlEqualTo("/rci/v1/ordenes/" + REF))
                .withHeader("X-Entidad-Origen", equalTo("0012")));
    }

    @Test
    void consultar_404_indicaQueLaRciNuncaLaRecibio() {
        rci.stubFor(get("/rci/v1/ordenes/" + REF).willReturn(aResponse().withStatus(404)));

        assertEquals(Tipo.NO_REGISTRADA, cliente.consultar(REF).tipo());
    }

    @Test
    void consultar_503_noEsConcluyente() {
        rci.stubFor(get("/rci/v1/ordenes/" + REF).willReturn(aResponse().withStatus(503)));

        assertEquals(Tipo.SIN_RESPUESTA, cliente.consultar(REF).tipo());
    }

    private static OrdenRci orden() {
        return new OrdenRci(REF, "0051", "5502318841", "AHORROS", "CC 1", "Camila", 350_000L);
    }
}
