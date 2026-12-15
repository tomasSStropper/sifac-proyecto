package sifac.comun.datos;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.List;
import sifac.comun.entidades.Cliente;

public class RepositorioClientesSocket implements RepositorioClientes {
    public static final int ESPERA_PREDETERMINADA_MS = 5000;

    private final String host;
    private final int puerto;
    private final int esperaMs;
    private final RepositorioClientes registrados = new RepositorioClientesMemoria();

    public RepositorioClientesSocket(String host, int puerto) {
        this(host, puerto, ESPERA_PREDETERMINADA_MS);
    }

    public RepositorioClientesSocket(String host, int puerto, int esperaMs) {
        if (host == null || host.isBlank() || puerto <= 0 || puerto > 65535 || esperaMs <= 0) {
            throw new IllegalArgumentException("Los datos de conexión al Servidor de Padrón no son válidos.");
        }
        this.host = host;
        this.puerto = puerto;
        this.esperaMs = esperaMs;
    }

    @Override
    public void guardar(Cliente cliente) {
        if (cliente == null) {
            throw new IllegalArgumentException("El cliente es obligatorio.");
        }
        String cedula = normalizar(cliente.getCedula());
        if (existeEnPadron(cedula)) {
            throw new IllegalArgumentException("La cédula ya existe en el padrón; consúltela en lugar de registrarla.");
        }
        registrados.guardar(new Cliente(cedula, cliente.getNombre()));
    }

    @Override
    public Cliente buscar(String cedula) {
        if (cedula == null) {
            return null;
        }
        String normalizada = normalizar(cedula);
        Cliente cliente = registrados.buscar(normalizada);
        if (cliente != null) {
            return cliente;
        }
        Cliente desdePadron = consultarPadron(normalizada);
        if (desdePadron != null) {
            registrados.guardar(desdePadron);
        }
        return desdePadron;
    }

    @Override
    public List<Cliente> listar() {
        return registrados.listar();
    }

    private boolean existeEnPadron(String cedula) {
        try {
            return consultarPadron(cedula) != null;
        } catch (IllegalStateException e) {
            System.out.println("Aviso: el Servidor de Padrón no responde; el cliente queda registrado solo en esta caja.");
            return false;
        }
    }

    private Cliente consultarPadron(String cedula) {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, puerto), esperaMs);
            socket.setSoTimeout(esperaMs);
            try (BufferedReader entrada = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                 PrintWriter salida = new PrintWriter(socket.getOutputStream(), true)) {
                salida.println(cedula);
                String respuesta = entrada.readLine();
                salida.println("SALIR");
                return interpretar(respuesta);
            }
        } catch (SocketTimeoutException e) {
            throw new IllegalStateException("El Servidor de Padrón no respondió en " + esperaMs
                    + " ms. Verifique que esté levantado o registre al cliente a mano.");
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo conectar con el Servidor de Padrón en " + host + ":"
                    + puerto + ". Verifique que esté levantado o registre al cliente a mano.");
        }
    }

    private static Cliente interpretar(String respuesta) {
        if (respuesta == null) {
            throw new IllegalStateException("El Servidor de Padrón cerró la conexión sin responder.");
        }
        if (respuesta.equals("NOTFOUND")) {
            return null;
        }
        String[] partes = respuesta.split("\\|");
        if (partes.length < 3 || !partes[0].equals("OK")) {
            throw new IllegalStateException("Respuesta inesperada del Servidor de Padrón: " + respuesta);
        }
        return new Cliente(partes[1], partes[2]);
    }

    private static String normalizar(String cedula) {
        return cedula.replace("-", "").replace(" ", "").trim();
    }
}
