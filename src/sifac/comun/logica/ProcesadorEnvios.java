package sifac.comun.logica;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import sifac.comun.entidades.Documento;
import sifac.comun.entidades.EstadoDocumento;

public class ProcesadorEnvios implements Runnable {
    public static final int REINTENTOS_PREDETERMINADOS = 3;
    public static final long ESPERA_REINTENTO_MS = 2000;

    private final ColaEnvio cola;
    private final CanalEnvio canal;
    private final int reintentos;
    private final long esperaReintentoMs;
    private final List<Integer> procesados = new ArrayList<>();
    private final List<Integer> rechazados = new ArrayList<>();
    private final List<Integer> sinEnviar = new ArrayList<>();

    public ProcesadorEnvios(ColaEnvio cola, long demoraMilisegundos) {
        this(cola, new CanalEnvioSimulado(demoraMilisegundos), 1, 0);
    }

    public ProcesadorEnvios(ColaEnvio cola, CanalEnvio canal, int reintentos, long esperaReintentoMs) {
        if (cola == null || canal == null || reintentos < 1 || esperaReintentoMs < 0) {
            throw new IllegalArgumentException("La cola y el canal son obligatorios, con al menos un intento.");
        }
        this.cola = cola;
        this.canal = canal;
        this.reintentos = reintentos;
        this.esperaReintentoMs = esperaReintentoMs;
    }

    @Override
    public void run() {
        try {
            Documento documento;
            while ((documento = cola.tomar()) != null) {
                procesar(documento);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            canal.close();
        }
    }

    private void procesar(Documento documento) throws InterruptedException {
        ConfirmacionEnvio confirmacion = enviarConReintentos(documento);
        if (confirmacion == null) {
            registrar(sinEnviar, documento.getNumero());
            return;
        }
        if (confirmacion.isAceptado()) {
            documento.confirmarEnCentral(confirmacion.getConsecutivo());
            documento.cambiarEstado(EstadoDocumento.PROCESADO);
            registrar(procesados, documento.getNumero());
            return;
        }
        documento.anotarRespuestaCentral("Rechazado por el Servidor Central: " + confirmacion.getMotivo());
        registrar(rechazados, documento.getNumero());
        avisar(documento + " fue rechazado por el Servidor Central: " + confirmacion.getMotivo());
    }

    private ConfirmacionEnvio enviarConReintentos(Documento documento) throws InterruptedException {
        String ultimoError = "";
        for (int intento = 1; intento <= reintentos; intento++) {
            try {
                return canal.enviar(documento);
            } catch (IOException e) {
                ultimoError = e.getMessage();
                avisar("intento " + intento + " de " + reintentos + " para " + documento + ": " + ultimoError);
                if (intento < reintentos && esperaReintentoMs > 0) {
                    Thread.sleep(esperaReintentoMs);
                }
            }
        }
        documento.anotarRespuestaCentral("Pendiente de envío: " + ultimoError);
        return null;
    }

    private synchronized void registrar(List<Integer> lista, int numero) {
        lista.add(numero);
    }

    private static void avisar(String mensaje) {
        System.out.println("\n[" + Thread.currentThread().getName() + "] " + mensaje);
    }

    public synchronized List<Integer> getProcesados() {
        return new ArrayList<>(procesados);
    }

    public synchronized List<Integer> getRechazados() {
        return new ArrayList<>(rechazados);
    }

    public synchronized List<Integer> getSinEnviar() {
        return new ArrayList<>(sinEnviar);
    }
}
