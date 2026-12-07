package co.com.andina.jpa.common;

import co.com.andina.model.common.UnidadDeTrabajo;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.function.Supplier;

@Component
class TransaccionUnidadDeTrabajo implements UnidadDeTrabajo {

    private final TransactionTemplate plantilla;

    TransaccionUnidadDeTrabajo(PlatformTransactionManager gestor) {
        this.plantilla = new TransactionTemplate(gestor);
    }

    @Override
    public <T> T ejecutar(Supplier<T> accion) {
        return plantilla.execute(estado -> accion.get());
    }
}
