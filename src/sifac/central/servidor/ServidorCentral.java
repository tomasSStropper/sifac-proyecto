package sifac.central.servidor;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.util.HashSet;
import java.util.Set;
import sifac.central.logica.RegistroCentral;
import sifac.comun.datos.RepositorioProductosMemoria;

public class ServidorCentral implements AutoCloseable {
    public static final int PUERTO = 5060;

    private final ServerSocket servidor;
    private final RegistroCentral registro;
    private final Set<Socket> conectadas = new HashSet<>();
    private int atendidas;

    public ServidorCentral(int puerto, RegistroCentral registro) throws IOException {
        if (registro == null) {
            throw new IllegalArgumentException("El registro central es obligatorio.");
        }
        this.registro = registro;
        this.servidor = new ServerSocket(puerto);
    }

    public static void main(String[] args) throws IOException {
        int puerto = args.length > 0 ? Integer.parseInt(args[0]) : PUERTO;
        RegistroCentral registro = new RegistroCentral(new RepositorioProductosMemoria());
        try (ServidorCentral central = new ServidorCentral(puerto, registro)) {
            Runtime.getRuntime().addShutdownHook(new Thread(central::close, "cierre-central"));
            System.out.println("[central] escuchando en el puerto " + central.getPuerto());
            central.atender();
        }
        System.out.println("[central] documentos aceptados: " + registro.getConsecutivo()
                + ", rechazados: " + registro.getRechazados());
    }

    public void atender() {
        while (!servidor.isClosed()) {
            try {
                Socket socket = servidor.accept();
                Thread hilo = new Thread(new AtencionCaja(socket, registro, this), "caja-" + recordar(socket));
                hilo.start();
            } catch (SocketException e) {
                System.out.println("[central] dejó de aceptar conexiones");
            } catch (IOException e) {
                System.out.println("[central] error al aceptar una caja: " + e.getMessage());
            }
        }
    }

    public Thread atenderEnSegundoPlano() {
        Thread hilo = new Thread(this::atender, "central-aceptador");
        hilo.start();
        return hilo;
    }

    public int getPuerto() {
        return servidor.getLocalPort();
    }

    public synchronized int cajasConectadas() {
        return conectadas.size();
    }

    synchronized void olvidar(Socket socket) {
        conectadas.remove(socket);
    }

    private synchronized int recordar(Socket socket) {
        conectadas.add(socket);
        return ++atendidas;
    }

    @Override
    public void close() {
        try {
            servidor.close();
        } catch (IOException e) {
            System.out.println("[central] no se pudo cerrar el puerto: " + e.getMessage());
        }
        Set<Socket> abiertas;
        synchronized (this) {
            abiertas = new HashSet<>(conectadas);
            conectadas.clear();
        }
        for (Socket socket : abiertas) {
            try {
                socket.close();
            } catch (IOException e) {
                System.out.println("[central] no se pudo cerrar una conexión: " + e.getMessage());
            }
        }
    }
}
