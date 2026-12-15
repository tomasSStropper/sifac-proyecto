package sifac.comun.datos;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;
import org.junit.jupiter.api.Test;
import sifac.comun.entidades.Cliente;

import static org.junit.jupiter.api.Assertions.*;

class RepositorioClientesSocketTest {

    private ServerSocket padronFalso(String respuesta) throws IOException {
        ServerSocket servidor = new ServerSocket(0);
        Thread hilo = new Thread(() -> {
            try (Socket socket = servidor.accept();
                 BufferedReader entrada = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                 PrintWriter salida = new PrintWriter(socket.getOutputStream(), true)) {
                entrada.readLine();
                if (respuesta != null) {
                    salida.println(respuesta);
                }
                entrada.readLine();
            } catch (IOException ignorada) {
            }
        }, "padron-falso");
        hilo.setDaemon(true);
        hilo.start();
        return servidor;
    }

    @Test
    void consultaElClienteAlServidorDePadronPorSocket() throws IOException {
        try (ServerSocket servidor = padronFalso("OK|104560789|BRYAN ALEJANDRO VEGA RONDON|SAN JOSE|junta 1")) {
            RepositorioClientes clientes = new RepositorioClientesSocket("localhost", servidor.getLocalPort());

            Cliente cliente = clientes.buscar("1-0456-0789");

            assertNotNull(cliente);
            assertEquals("BRYAN ALEJANDRO VEGA RONDON", cliente.getNombre());
        }
    }

    @Test
    void elClienteConsultadoQuedaEnMemoriaSinVolverAlServidor() throws IOException {
        RepositorioClientes clientes;
        try (ServerSocket servidor = padronFalso("OK|104560789|BRYAN ALEJANDRO VEGA RONDON|SAN JOSE|junta 1")) {
            clientes = new RepositorioClientesSocket("localhost", servidor.getLocalPort());
            clientes.buscar("104560789");
        }

        assertNotNull(clientes.buscar("104560789"));
        assertEquals(1, clientes.listar().size());
    }

    @Test
    void cedulaInexistenteEnElPadronDevuelveNull() throws IOException {
        try (ServerSocket servidor = padronFalso("NOTFOUND")) {
            RepositorioClientes clientes = new RepositorioClientesSocket("localhost", servidor.getLocalPort());

            assertNull(clientes.buscar("999999999"));
        }
    }

    @Test
    void siElServidorNoRespondeAvisaAlVencerElTiempoDeEspera() throws IOException {
        try (ServerSocket servidor = padronFalso(null)) {
            RepositorioClientes clientes = new RepositorioClientesSocket("localhost", servidor.getLocalPort(), 300);

            IllegalStateException aviso = assertThrows(IllegalStateException.class,
                    () -> clientes.buscar("104560789"));
            assertTrue(aviso.getMessage().contains("no respondió"));
        }
    }

    @Test
    void siElServidorEstaApagadoAvisaQueNoSePudoConectar() throws IOException {
        int puertoLibre;
        try (ServerSocket temporal = new ServerSocket(0)) {
            puertoLibre = temporal.getLocalPort();
        }
        RepositorioClientes clientes = new RepositorioClientesSocket("localhost", puertoLibre, 300);

        IllegalStateException aviso = assertThrows(IllegalStateException.class,
                () -> clientes.buscar("104560789"));
        assertTrue(aviso.getMessage().contains("No se pudo conectar"));
    }

    @Test
    void conElPadronApagadoSePuedeRegistrarUnClienteYSeguirFacturando() throws IOException {
        int puertoLibre;
        try (ServerSocket temporal = new ServerSocket(0)) {
            puertoLibre = temporal.getLocalPort();
        }
        RepositorioClientes clientes = new RepositorioClientesSocket("localhost", puertoLibre, 300);

        clientes.guardar(new Cliente("1-0456-0789", "Cliente de prueba"));

        assertEquals("Cliente de prueba", clientes.buscar("104560789").getNombre());
        assertThrows(IllegalArgumentException.class,
                () -> clientes.guardar(new Cliente("104560789", "Repetido")));
    }

    @Test
    void conElPadronLevantadoNoSeRegistraUnaCedulaQueYaExiste() throws IOException {
        try (ServerSocket servidor = padronFalso("OK|104560789|PERSONA DE PRUEBA|SAN JOSE|junta 1")) {
            RepositorioClientes clientes = new RepositorioClientesSocket("localhost", servidor.getLocalPort());

            assertThrows(IllegalArgumentException.class,
                    () -> clientes.guardar(new Cliente("104560789", "Otro nombre")));
        }
    }
}
