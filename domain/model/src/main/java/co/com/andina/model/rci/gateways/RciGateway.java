package co.com.andina.model.rci.gateways;

import co.com.andina.model.rci.OrdenRci;
import co.com.andina.model.rci.ResultadoRci;

/** Puerto hacia la RCI. Las implementaciones no lanzan por fallos de transporte: los devuelven como resultado. */
public interface RciGateway {

    ResultadoRci enviar(OrdenRci orden);

    ResultadoRci consultar(String referencia);
}
