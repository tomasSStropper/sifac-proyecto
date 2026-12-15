package sifac.comun.datos;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import sifac.comun.entidades.Documento;
import sifac.comun.logica.CanalEnvio;
import sifac.comun.logica.ConfirmacionEnvio;
import sifac.comun.logica.MensajeDocumento;

public class CanalEnvioSocket implements CanalEnvio {
    public static final int ESPERA_PREDETERMINADA_MS = 5000;

    private final String host;
    private final int puerto;
    private final String caja;
    private final int esperaMs;
    private final String sesion = UUID.randomUUID().toString();
    private Socket socket;
    private BufferedReader entrada;
    private PrintWriter salida;

    public CanalEnvioSocket(String host, int puerto, String caja) {
        this(host, puerto, caja, ESPERA_PREDETERMINADA_MS);
    }

    public CanalEnvioSocket(String host, int puerto, String caja, int esperaMs) {
        if (host == null || host.isBlank() || puerto <= 0 || puerto > 65535 || esperaMs <= 0
                || caja == null || caja.isBlank() || caja.contains("|")) {
            throw new IllegalArgumentException("Los datos de conexión al Servidor Central no son válidos.");
        }
        this.host = host;
        this.puerto = puerto;
        this.caja = caja.trim();
        this.esperaMs = esperaMs;
    }

    @Override
    public synchronized ConfirmacionEnvio enviar(Documento documento) throws IOException {
        String mensaje = MensajeDocumento.codificar(documento);
        try {
            conectar();
            salida.println(mensaje);
            if (salida.checkError()) {
                throw new IOException("no se pudo escribir en la conexión");
            }
            return interpretar(entrada.readLine());
        } catch (SocketTimeoutException e) {
            cerrarConexion();
            throw new IOException("El Servidor Central no respondió en " + esperaMs + " ms.", e);
        } catch (IOException e) {
            cerrarConexion();
            throw new IOException("No se pudo enviar al Servidor Central en " + host + ":" + puerto
                    + " (" + e.getMessage() + ").", e);
        }
    }

    public synchronized boolean estaConectado() {
        return socket != null && !socket.isClosed();
    }

    @Override
    public synchronized void close() {
        if (salida != null) {
            salida.println(MensajeDocumento.SALIR);
        }
        cerrarConexion();
    }

    private void conectar() throws IOException {
        if (estaConectado()) {
            return;
        }
        Socket nuevo = new Socket();
        try {
            nuevo.connect(new InetSocketAddress(host, puerto), esperaMs);
            nuevo.setSoTimeout(esperaMs);
            BufferedReader lector = new BufferedReader(
                    new InputStreamReader(nuevo.getInputStream(), StandardCharsets.UTF_8));
            PrintWriter escritor = new PrintWriter(nuevo.getOutputStream(), true, StandardCharsets.UTF_8);
            escritor.println(MensajeDocumento.HOLA + "|" + caja + "|" + sesion);
            String respuesta = lector.readLine();
            if (respuesta == null || !respuesta.startsWith(MensajeDocumento.BIENVENIDA)) {
                throw new IOException("el Servidor Central no aceptó a " + caja);
            }
            socket = nuevo;
            entrada = lector;
            salida = escritor;
        } catch (IOException e) {
            nuevo.close();
            throw e;
        }
    }

    private void cerrarConexion() {
        try {
            if (socket != null) {
                socket.close();
            }
        } catch (IOException e) {
            System.out.println("[envíos] no se pudo cerrar la conexión: " + e.getMessage());
        } finally {
            socket = null;
            entrada = null;
            salida = null;
        }
    }

    private static ConfirmacionEnvio interpretar(String respuesta) throws IOException {
        if (respuesta == null) {
            throw new IOException("el Servidor Central cerró la conexión sin responder");
        }
        String[] partes = respuesta.split("\\|", 2);
        if (partes[0].equals(MensajeDocumento.ACEPTADO) && partes.length == 2) {
            try {
                return ConfirmacionEnvio.aceptado(Integer.parseInt(partes[1].trim()));
            } catch (IllegalArgumentException e) {
                throw new IOException("consecutivo inválido en la respuesta: " + respuesta);
            }
        }
        if (partes[0].equals(MensajeDocumento.RECHAZADO)) {
            return ConfirmacionEnvio.rechazado(partes.length == 2 ? partes[1] : "Sin motivo");
        }
        throw new IOException("respuesta inesperada del Servidor Central: " + respuesta);
    }
}
