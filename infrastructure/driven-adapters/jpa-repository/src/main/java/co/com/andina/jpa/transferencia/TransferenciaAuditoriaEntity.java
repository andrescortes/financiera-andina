package co.com.andina.jpa.transferencia;

import co.com.andina.model.transferencia.EstadoTransferencia;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "transferencia_auditoria")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TransferenciaAuditoriaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "transferencia_id")
    private UUID transferenciaId;
    @Column(name = "estado_anterior")
    @Enumerated(EnumType.STRING)
    private EstadoTransferencia estadoAnterior;
    @Column(name = "estado_nuevo")
    @Enumerated(EnumType.STRING)
    private EstadoTransferencia estadoNuevo;
    private String motivo;
    private String actor;
    private Instant fecha;

    public static TransferenciaAuditoriaEntity of(UUID transferenciaId, EstadoTransferencia anterior,
                                                  EstadoTransferencia nuevo, String motivo, String actor,
                                                  Instant fecha) {
        var e = new TransferenciaAuditoriaEntity();
        e.transferenciaId = transferenciaId;
        e.estadoAnterior = anterior;
        e.estadoNuevo = nuevo;
        e.motivo = motivo;
        e.actor = actor;
        e.fecha = fecha;
        return e;
    }
}
