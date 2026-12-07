package co.com.andina.jpa.cuenta;

import co.com.andina.model.cuenta.Cuenta;
import co.com.andina.model.cuenta.EstadoCuenta;
import co.com.andina.model.cuenta.TipoCuenta;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Entity
@Table(name = "cuenta")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CuentaEntity {

    @Id
    private String numero;
    private String titular;
    private String documento;
    @Enumerated(EnumType.STRING)
    private TipoCuenta tipo;
    @Enumerated(EnumType.STRING)
    private EstadoCuenta estado;
    @Column(name = "exenta_gmf")
    private boolean exentaGmf;
    private LocalDate apertura;
    @Column(name = "saldo_contable")
    private long saldoContable;
    @Column(name = "saldo_disponible")
    private long saldoDisponible;

    public Cuenta toDomain() {
        return Cuenta.builder()
                .numero(numero)
                .titular(titular)
                .documento(documento)
                .tipo(tipo)
                .estado(estado)
                .exentaGmf(exentaGmf)
                .apertura(apertura)
                .saldoContable(saldoContable)
                .saldoDisponible(saldoDisponible)
                .build();
    }
}
