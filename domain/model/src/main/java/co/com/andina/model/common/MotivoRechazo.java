package co.com.andina.model.common;

import lombok.Getter;

@Getter
public enum MotivoRechazo {
    CUENTA_NO_ACTIVA("La cuenta de origen no esta activa"),
    TOPE_EXCEDIDO("El valor supera el tope por operacion"),
    FONDOS_INSUFICIENTES("Fondos insuficientes"),
    VALOR_INVALIDO("El valor debe ser mayor a cero"),
    RCI_CUENTA_INEXISTENTE("La cuenta destino no existe"),
    RCI_CUENTA_CERRADA("La cuenta destino esta cerrada"),
    RCI_DOCUMENTO_NO_COINCIDE("El documento no corresponde a la cuenta destino"),
    RCI_NO_DISPONIBLE("La RCI no esta disponible; la transferencia no fue procesada");

    private final String descripcion;

    MotivoRechazo(String descripcion) {
        this.descripcion = descripcion;
    }
}

