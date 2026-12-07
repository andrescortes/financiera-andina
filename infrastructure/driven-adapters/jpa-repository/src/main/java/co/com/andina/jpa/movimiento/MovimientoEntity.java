package co.com.andina.jpa.movimiento;

import co.com.andina.model.movimiento.ConceptoMovimiento;
import co.com.andina.model.movimiento.EstadoMovimiento;
import co.com.andina.model.movimiento.Movimiento;
import co.com.andina.model.movimiento.TipoMovimiento;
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
@Table(name = "movimiento")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MovimientoEntity {

    @Id
    private UUID id;
    private String cuenta;
    private Instant fecha;
    @Enumerated(EnumType.STRING)
    private ConceptoMovimiento concepto;
    @Enumerated(EnumType.STRING)
    private TipoMovimiento tipo;
    private long valor;
    @Enumerated(EnumType.STRING)
    private EstadoMovimiento estado;
    @Column(name = "transferencia_id")
    private UUID transferenciaId;

    public static MovimientoEntity from(Movimiento m) {
        var entity = new MovimientoEntity();
        entity.id = m.getId();
        entity.cuenta = m.getCuenta();
        entity.fecha = m.getFecha();
        entity.concepto = m.getConcepto();
        entity.tipo = m.getTipo();
        entity.valor = m.getValor();
        entity.estado = m.getEstado();
        entity.transferenciaId = m.getTransferenciaId();
        return entity;
    }

    public Movimiento toDomain() {
        return Movimiento.builder()
                .id(id)
                .cuenta(cuenta)
                .fecha(fecha)
                .concepto(concepto)
                .tipo(tipo)
                .valor(valor)
                .estado(estado)
                .transferenciaId(transferenciaId)
                .build();
    }
}
