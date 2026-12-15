package sifac.comun.logica;

import java.io.IOException;
import sifac.comun.entidades.Documento;

public interface CanalEnvio extends AutoCloseable {
    ConfirmacionEnvio enviar(Documento documento) throws IOException;

    @Override
    void close();
}
