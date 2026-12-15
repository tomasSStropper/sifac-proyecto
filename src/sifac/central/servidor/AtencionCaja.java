package sifac.central.servidor;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import sifac.central.logica.RegistroCentral;
import sifac.comun.logica.MensajeDocumento;

public class AtencionCaja implements Runnable {
    private final Socket socket;
    private final RegistroCentral registro;
    private final ServidorCentral servidor;

    public AtencionCaja(Socket socket, RegistroCentral registro, ServidorCentral servidor) {
        if (socket == null || registro == null || servidor == null) {
            throw new IllegalArgumentException("El socket, el registro y el servidor son obligatorios.");
        }
        this.socket = socket;
        this.registro = registro;
        this.servidor = servidor;
    }

    @Override
    public void run() {
        String caja = "caja-desconocida";
        String sesion = "";
        try (Socket conexion = socket;
             BufferedReader entrada = new BufferedReader(
                     new InputStreamReader(conexion.getInputStream(), StandardCharsets.UTF_8));
             PrintWriter salida = new PrintWriter(conexion.getOutputStream(), true, StandardCharsets.UTF_8)) {
            String[] saludo = saludar(entrada.readLine());
            caja = saludo[0];
            sesion = saludo[1];
            Thread.currentThread().setName("atiende-" + caja);
            salida.println(MensajeDocumento.BIENVENIDA + "|" + caja);
            registrarEvento("conectada " + caja + " desde " + conexion.getRemoteSocketAddress());

            String linea;
            while ((linea = entrada.readLine()) != null && !linea.equals(MensajeDocumento.SALIR)) {
                salida.println(responder(caja, sesion, linea));
            }
        } catch (IllegalArgumentException e) {
            registrarEvento("conexión rechazada: " + e.getMessage());
        } catch (IOException e) {
            registrarEvento("se perdió la conexión con " + caja + ": " + e.getMessage());
        } finally {
            servidor.olvidar(socket);
            registrarEvento("desconectada " + caja);
        }
    }

    private static String[] saludar(String linea) {
        String[] partes = linea == null ? new String[0] : linea.split("\\|", -1);
        if (partes.length != 3 || !partes[0].equals(MensajeDocumento.HOLA)
                || partes[1].isBlank() || partes[2].isBlank()) {
            throw new IllegalArgumentException("la caja no se identificó con HOLA|<caja>|<sesión>.");
        }
        return new String[] {partes[1].trim(), partes[2].trim()};
    }

    private String responder(String caja, String sesion, String linea) {
        try {
            MensajeDocumento documento = MensajeDocumento.interpretar(linea);
            int consecutivo = registro.registrar(caja, sesion, documento);
            registrarEvento(documento.getTipo() + " N.º " + documento.getNumeroLocal()
                    + " aceptado con consecutivo " + consecutivo);
            return MensajeDocumento.ACEPTADO + "|" + consecutivo;
        } catch (IllegalArgumentException | IllegalStateException e) {
            registrarEvento("rechazado: " + e.getMessage());
            return MensajeDocumento.RECHAZADO + "|" + e.getMessage().replace("|", " ");
        }
    }

    private static void registrarEvento(String mensaje) {
        System.out.println("[" + Thread.currentThread().getName() + "] " + mensaje);
    }
}
