package sifac.comun.logica;

import sifac.comun.entidades.Documento;

public class CanalEnvioSimulado implements CanalEnvio {
    private final long demoraMilisegundos;
    private int consecutivo;

    public CanalEnvioSimulado(long demoraMilisegundos) {
        if (demoraMilisegundos < 0) {
            throw new IllegalArgumentException("La demora no puede ser negativa.");
        }
        this.demoraMilisegundos = demoraMilisegundos;
    }

    @Override
    public synchronized ConfirmacionEnvio enviar(Documento documento) {
        if (demoraMilisegundos > 0) {
            try {
                Thread.sleep(demoraMilisegundos);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return ConfirmacionEnvio.rechazado("El envío se interrumpió.");
            }
        }
        return ConfirmacionEnvio.aceptado(++consecutivo);
    }

    @Override
    public void close() {
    }
}
