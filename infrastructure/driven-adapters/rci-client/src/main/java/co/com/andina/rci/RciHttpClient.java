package co.com.andina.rci;

import co.com.andina.model.common.MotivoRechazo;
import co.com.andina.model.rci.OrdenRci;
import co.com.andina.model.rci.ResultadoRci;
import co.com.andina.model.rci.ResultadoRci.Tipo;
import co.com.andina.model.rci.gateways.RciGateway;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Cliente del contrato RCI v1. Nunca registra documentos, cuentas ni nombres: solo referencia y estado.
 * Cualquier respuesta que no se pueda interpretar con certeza se trata como SIN_RESPUESTA para que la
 * conciliacion decida, en lugar de adivinar un estado final.
 */
class RciHttpClient implements RciGateway {

    private static final Logger LOG = LoggerFactory.getLogger(RciHttpClient.class);
    static final String RUTA_ORDENES = "/rci/v1/ordenes";
    static final String CABECERA_ENTIDAD = "X-Entidad-Origen";

    private final HttpClient http;
    private final RciProperties props;
    private final JsonMapper json;

    RciHttpClient(HttpClient http, RciProperties props, JsonMapper json) {
        this.http = http;
        this.props = props;
        this.json = json;
    }

    @Override
    public ResultadoRci enviar(OrdenRci orden) {
        var solicitud = base(RUTA_ORDENES)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(cuerpo(orden), StandardCharsets.UTF_8))
                .build();
        return ejecutar(solicitud, orden.referencia(), true);
    }

    @Override
    public ResultadoRci consultar(String referencia) {
        var solicitud = base(RUTA_ORDENES + "/" + URLEncoder.encode(referencia, StandardCharsets.UTF_8))
                .GET().build();
        return ejecutar(solicitud, referencia, false);
    }

    private HttpRequest.Builder base(String ruta) {
        return HttpRequest.newBuilder(URI.create(props.baseUrl() + ruta))
                .timeout(props.timeoutRespuesta())
                .header("Accept", "application/json")
                .header(CABECERA_ENTIDAD, props.entidadOrigen());
    }

    private ResultadoRci ejecutar(HttpRequest solicitud, String referencia, boolean envio) {
        HttpResponse<String> respuesta;
        try {
            respuesta = http.send(solicitud, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (IOException e) {
            // Incluye HttpTimeoutException: la orden pudo haber llegado a la RCI.
            LOG.warn("RCI sin respuesta ref={} causa={}", referencia, e.getClass().getSimpleName());
            return ResultadoRci.de(Tipo.SIN_RESPUESTA);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return ResultadoRci.de(Tipo.SIN_RESPUESTA);
        }
        int estado = respuesta.statusCode();
        ResultadoRci resultado = switch (estado) {
            case 200, 409 -> interpretar(respuesta.body());
            case 503 -> envio ? ResultadoRci.de(Tipo.NO_DISPONIBLE) : ResultadoRci.de(Tipo.SIN_RESPUESTA);
            case 404 -> envio ? ResultadoRci.de(Tipo.SIN_RESPUESTA) : ResultadoRci.de(Tipo.NO_REGISTRADA);
            default -> ResultadoRci.de(Tipo.SIN_RESPUESTA);
        };
        LOG.info("RCI ref={} http={} resultado={}", referencia, estado, resultado.tipo());
        return resultado;
    }

    /** 409 devuelve el resultado original de la referencia, por eso comparte el mismo mapeo que 200. */
    private ResultadoRci interpretar(String cuerpo) {
        try {
            JsonNode raiz = json.readTree(cuerpo);
            return switch (raiz.path("estado").asString("")) {
                case "ACEPTADA" -> ResultadoRci.de(Tipo.ACEPTADA);
                case "EN_PROCESO" -> ResultadoRci.de(Tipo.EN_PROCESO);
                case "RECHAZADA" -> rechazo(raiz.path("codigo_rechazo").asString(""));
                default -> ResultadoRci.de(Tipo.SIN_RESPUESTA);
            };
        } catch (RuntimeException e) {
            return ResultadoRci.de(Tipo.SIN_RESPUESTA);
        }
    }

    private static ResultadoRci rechazo(String codigo) {
        return switch (codigo) {
            case "R01" -> ResultadoRci.rechazada(MotivoRechazo.RCI_CUENTA_INEXISTENTE);
            case "R02" -> ResultadoRci.rechazada(MotivoRechazo.RCI_CUENTA_CERRADA);
            case "R03" -> ResultadoRci.rechazada(MotivoRechazo.RCI_DOCUMENTO_NO_COINCIDE);
            default -> ResultadoRci.de(Tipo.SIN_RESPUESTA);
        };
    }

    private String cuerpo(OrdenRci orden) {
        Map<String, Object> campos = new LinkedHashMap<>();
        campos.put("referencia", orden.referencia());
        campos.put("entidad_destino", orden.entidadDestino());
        campos.put("cuenta_destino", orden.cuentaDestino());
        campos.put("tipo_cuenta_destino", orden.tipoCuentaDestino());
        campos.put("documento_beneficiario", orden.documentoBeneficiario());
        campos.put("nombre_beneficiario", orden.nombreBeneficiario());
        campos.put("valor", orden.valor());
        return json.writeValueAsString(campos);
    }
}
