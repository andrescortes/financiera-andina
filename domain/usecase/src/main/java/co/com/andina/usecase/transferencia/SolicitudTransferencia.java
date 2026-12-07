package co.com.andina.usecase.transferencia;

import co.com.andina.model.common.SolicitudInvalidaException;
import co.com.andina.model.cuenta.TipoCuenta;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Set;
import java.util.UUID;

/** Validacion de entrada y huella de la solicitud para distinguir un reintento de una llave reutilizada. */
final class SolicitudTransferencia {

    static final Set<String> ENTIDADES_VALIDAS = Set.of("0007", "0013", "0023", "0051");

    private SolicitudTransferencia() {
    }

    static UUID validar(CrearTransferenciaCommand c) {
        UUID llave = parsearLlave(c.idempotencyKey());
        exigirTexto(c.documentoCliente(), "X-Documento-Cliente");
        exigirTexto(c.cuentaOrigen(), "cuenta_origen");
        exigirTexto(c.cuentaDestino(), "cuenta_destino");
        exigirTexto(c.documentoBeneficiario(), "documento_beneficiario");
        exigirTexto(c.nombreBeneficiario(), "nombre_beneficiario");
        if (c.entidadDestino() == null || !ENTIDADES_VALIDAS.contains(c.entidadDestino())) {
            throw new SolicitudInvalidaException("entidad_destino invalida");
        }
        if (!esTipoCuenta(c.tipoCuentaDestino())) {
            throw new SolicitudInvalidaException("tipo_cuenta_destino invalido");
        }
        if (c.valor() == null || c.valor() <= 0) {
            throw new SolicitudInvalidaException("valor debe ser un entero positivo");
        }
        return llave;
    }

    static String huella(CrearTransferenciaCommand c) {
        String canonico = String.join("|", c.cuentaOrigen(), c.entidadDestino(), c.cuentaDestino(),
                c.tipoCuentaDestino(), c.documentoBeneficiario(), c.nombreBeneficiario(), String.valueOf(c.valor()));
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(canonico.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no disponible", e);
        }
    }

    private static UUID parsearLlave(String valor) {
        try {
            return UUID.fromString(valor);
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new SolicitudInvalidaException("Idempotency-Key debe ser un UUID");
        }
    }

    private static void exigirTexto(String valor, String campo) {
        if (valor == null || valor.isBlank()) {
            throw new SolicitudInvalidaException(campo + " es obligatorio");
        }
    }

    private static boolean esTipoCuenta(String valor) {
        for (TipoCuenta tipo : TipoCuenta.values()) {
            if (tipo.name().equals(valor)) {
                return true;
            }
        }
        return false;
    }
}
