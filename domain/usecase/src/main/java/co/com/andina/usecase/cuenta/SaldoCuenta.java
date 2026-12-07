package co.com.andina.usecase.cuenta;

import java.time.Instant;

public record SaldoCuenta(String numero, long saldoContable, long saldoDisponible, Instant fechaConsulta) {
}
