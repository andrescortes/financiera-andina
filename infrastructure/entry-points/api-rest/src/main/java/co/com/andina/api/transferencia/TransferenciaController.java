package co.com.andina.api.transferencia;

import co.com.andina.model.common.SolicitudInvalidaException;
import co.com.andina.usecase.cuenta.ConsultarSaldoUseCase;
import co.com.andina.usecase.cuenta.SaldoCuenta;
import co.com.andina.usecase.transferencia.ConsultarTransferenciaUseCase;
import co.com.andina.usecase.transferencia.CrearTransferenciaCommand;
import co.com.andina.usecase.transferencia.CrearTransferenciaUseCase;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.OffsetDateTime;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class TransferenciaController {

    private static final String ENCABEZADO_DOCUMENTO = "X-Documento-Cliente";

    private final CrearTransferenciaUseCase crear;
    private final ConsultarTransferenciaUseCase consultar;
    private final ConsultarSaldoUseCase saldo;

    @PostMapping(path = "/transferencias", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public TransferenciaResponse crear(
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestHeader(value = ENCABEZADO_DOCUMENTO, required = false) String documento,
            @RequestBody TransferenciaRequest cuerpo) {
        exigirDocumento(documento);
        var comando = new CrearTransferenciaCommand(idempotencyKey, documento, cuerpo.cuentaOrigen(),
                cuerpo.entidadDestino(), cuerpo.cuentaDestino(), cuerpo.tipoCuentaDestino(),
                cuerpo.documentoBeneficiario(), cuerpo.nombreBeneficiario(), cuerpo.valor());
        return TransferenciaResponse.desde(crear.ejecutar(comando));
    }

    @GetMapping(path = "/transferencias/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public TransferenciaResponse obtener(@PathVariable("id") String id,
            @RequestHeader(value = ENCABEZADO_DOCUMENTO, required = false) String documento) {
        exigirDocumento(documento);
        return TransferenciaResponse.desde(consultar.ejecutar(parsearId(id), documento));
    }

    @GetMapping(path = "/cuentas/{numero}/saldo", produces = MediaType.APPLICATION_JSON_VALUE)
    public SaldoResponse saldo(@PathVariable("numero") String numero,
            @RequestHeader(value = ENCABEZADO_DOCUMENTO, required = false) String documento) {
        exigirDocumento(documento);
        return SaldoResponse.desde(saldo.ejecutar(numero, documento));
    }

    private static void exigirDocumento(String documento) {
        if (documento == null || documento.isBlank()) {
            throw new SolicitudInvalidaException("El encabezado X-Documento-Cliente es obligatorio");
        }
    }

    private static UUID parsearId(String id) {
        try {
            return UUID.fromString(id);
        } catch (IllegalArgumentException e) {
            throw new SolicitudInvalidaException("El id de la transferencia no es un UUID valido");
        }
    }

    public record SaldoResponse(
            String numero,
            @JsonProperty("saldo_contable") long saldoContable,
            @JsonProperty("saldo_disponible") long saldoDisponible,
            @JsonProperty("fecha_consulta") OffsetDateTime fechaConsulta) {

        static SaldoResponse desde(SaldoCuenta s) {
            return new SaldoResponse(s.numero(), s.saldoContable(), s.saldoDisponible(),
                    TransferenciaResponse.aBogota(s.fechaConsulta()));
        }
    }
}
