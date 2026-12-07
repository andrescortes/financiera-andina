package co.com.andina.jpa.transferencia;

import co.com.andina.model.common.MotivoRechazo;
import co.com.andina.model.transferencia.EstadoTransferencia;
import co.com.andina.model.transferencia.Transferencia;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "transferencia")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TransferenciaEntity {

    @Id
    private UUID id;
    @Column(name = "idempotency_key")
    private UUID idempotencyKey;
    @Column(name = "hash_solicitud")
    private String hashSolicitud;
    @Column(name = "cuenta_origen")
    private String cuentaOrigen;
    @Column(name = "entidad_destino")
    private String entidadDestino;
    @Column(name = "cuenta_destino")
    private String cuentaDestino;
    @Column(name = "tipo_cuenta_destino")
    private String tipoCuentaDestino;
    @Column(name = "documento_beneficiario")
    private String documentoBeneficiario;
    @Column(name = "nombre_beneficiario")
    private String nombreBeneficiario;
    private long valor;
    private long gmf;
    @Enumerated(EnumType.STRING)
    private EstadoTransferencia estado;
    @Column(name = "motivo_rechazo")
    @Enumerated(EnumType.STRING)
    private MotivoRechazo motivoRechazo;
    @Column(name = "referencia_rci")
    private String referenciaRci;
    @Column(name = "fecha_creacion")
    private Instant fechaCreacion;
    @Column(name = "fecha_actualizacion")
    private Instant fechaActualizacion;

    public static TransferenciaEntity from(Transferencia t) {
        var e = new TransferenciaEntity();
        e.id = t.getId();
        e.idempotencyKey = t.getIdempotencyKey();
        e.hashSolicitud = t.getHashSolicitud();
        e.cuentaOrigen = t.getCuentaOrigen();
        e.entidadDestino = t.getEntidadDestino();
        e.cuentaDestino = t.getCuentaDestino();
        e.tipoCuentaDestino = t.getTipoCuentaDestino();
        e.documentoBeneficiario = t.getDocumentoBeneficiario();
        e.nombreBeneficiario = t.getNombreBeneficiario();
        e.valor = t.getValor();
        e.gmf = t.getGmf();
        e.estado = t.getEstado();
        e.motivoRechazo = t.getMotivoRechazo();
        e.referenciaRci = t.getReferenciaRci();
        e.fechaCreacion = t.getFechaCreacion();
        e.fechaActualizacion = t.getFechaActualizacion();
        return e;
    }

    /** Solo el estado cambia despues de crear la transferencia; los demas campos son inmutables. */
    public void aplicarEstado(EstadoTransferencia nuevoEstado, MotivoRechazo motivo, Instant ahora) {
        this.estado = nuevoEstado;
        this.motivoRechazo = motivo;
        this.fechaActualizacion = ahora;
    }

    public Transferencia toDomain() {
        return Transferencia.builder()
                .id(id)
                .idempotencyKey(idempotencyKey)
                .hashSolicitud(hashSolicitud)
                .cuentaOrigen(cuentaOrigen)
                .entidadDestino(entidadDestino)
                .cuentaDestino(cuentaDestino)
                .tipoCuentaDestino(tipoCuentaDestino)
                .documentoBeneficiario(documentoBeneficiario)
                .nombreBeneficiario(nombreBeneficiario)
                .valor(valor)
                .gmf(gmf)
                .estado(estado)
                .motivoRechazo(motivoRechazo)
                .referenciaRci(referenciaRci)
                .fechaCreacion(fechaCreacion)
                .fechaActualizacion(fechaActualizacion)
                .build();
    }
}
