package co.com.andina.model.transferencia;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class GmfCalculatorTest {

    private static final long TOPE_EXENCION = 18_330_900L;

    @Test
    void shouldChargeFourPerThousandWhenAccountIsNotExempt() {
        long valor = 397_600L;

        long gmf = GmfCalculator.calcular(valor, false, 0L);

        assertThat(gmf).isEqualTo(1_590L);
    }

    @Test
    void shouldMatchMigratedExampleWhenValueIs2350000() {
        long gmf = GmfCalculator.calcular(2_350_000L, false, 0L);

        assertThat(gmf).isEqualTo(9_400L);
    }

    @Test
    void shouldRoundHalfUpToNearestPeso() {
        assertThat(GmfCalculator.calcular(125L, false, 0L)).isEqualTo(1L);
        assertThat(GmfCalculator.calcular(124L, false, 0L)).isZero();
    }

    @Test
    void shouldNotChargeWhenExemptAccountStaysUnderMonthlyCap() {
        long gmf = GmfCalculator.calcular(9_500_000L, true, 8_400_000L);

        assertThat(gmf).isZero();
    }

    @Test
    void shouldNotChargeWhenExemptAccumulatedReachesCapExactly() {
        long gmf = GmfCalculator.calcular(TOPE_EXENCION - 1_000L, true, 1_000L);

        assertThat(gmf).isZero();
    }

    @Test
    void shouldChargeOnlyTheExcessWhenExemptAccountCrossesTheCap() {
        // Arrange: excedente = 18.000.000 + 1.000.000 - 18.330.900 = 669.100

        long gmf = GmfCalculator.calcular(1_000_000L, true, 18_000_000L);

        assertThat(gmf).isEqualTo(2_676L);
    }

    @Test
    void shouldChargeWholeValueWhenExemptAccountAlreadyExceededTheCap() {
        long gmf = GmfCalculator.calcular(1_000_000L, true, 20_000_000L);

        assertThat(gmf).isEqualTo(4_000L);
    }
}
