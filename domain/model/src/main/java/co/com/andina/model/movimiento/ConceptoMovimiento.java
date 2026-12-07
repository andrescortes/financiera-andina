package co.com.andina.model.movimiento;

public enum ConceptoMovimiento {
    SALDO_MIGRADO,
    TRANSFERENCIA,
    RETIRO,
    GMF,
    CONSIGNACION,
    CHEQUE;

    /** Los debitos por estos conceptos causan GMF y suman al acumulado de la exencion. */
    public boolean causaGmf() {
        return this == TRANSFERENCIA || this == RETIRO;
    }
}
