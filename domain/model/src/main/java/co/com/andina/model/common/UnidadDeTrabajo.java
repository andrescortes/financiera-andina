package co.com.andina.model.common;

import java.util.function.Supplier;

/** Frontera transaccional: todo lo ejecutado dentro confirma o revierte junto. Nunca incluir llamadas a la RCI. */
public interface UnidadDeTrabajo {

    <T> T ejecutar(Supplier<T> accion);
}
