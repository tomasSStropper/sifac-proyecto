package sifac.central.servidor;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import sifac.central.logica.RegistroCentral;
import sifac.comun.datos.CanalEnvioSocket;
import sifac.comun.datos.RepositorioProductosMemoria;
import sifac.comun.entidades.Cliente;
import sifac.comun.entidades.Documento;
import sifac.comun.entidades.EstadoDocumento;
import sifac.comun.entidades.FacturaContado;
import sifac.comun.entidades.LineaDetalle;
import sifac.comun.entidades.Producto;
import sifac.comun.logica.ColaEnvio;
import sifac.comun.logica.ConfirmacionEnvio;
import sifac.comun.logica.ProcesadorEnvios;

import static org.junit.jupiter.api.Assertions.*;

class ServidorCentralTest {
    private static final Cliente CLIENTE = new Cliente("104560789", "Ana Mora");

    private RegistroCentral registro;
    private ServidorCentral central;

    @BeforeEach
    void levantarCentral() throws IOException {
        registro = new RegistroCentral(new RepositorioProductosMemoria(List.of(
                new Producto("PVC-050", "Tubo PVC 1/2", 1000, 100),
                new Producto("MAR-16", "Martillo 16 oz", 6500, 2))));
        central = new ServidorCentral(0, registro);
        central.atenderEnSegundoPlano();
    }

    @AfterEach
    void apagarCentral() {
        central.close();
    }

    private static Documento factura(int numero, String codigo, int cantidad) {
        Documento documento = new FacturaContado(numero, CLIENTE, 13, 5);
        documento.agregarDetalle(new LineaDetalle(new Producto(codigo, codigo, 1000, 1000), cantidad));
        documento.cambiarEstado(EstadoDocumento.EMITIDO);
        return documento;
    }

    @Test
    void laCajaEnviaElDocumentoYRecibeElConsecutivo() throws IOException {
        try (CanalEnvioSocket canal = new CanalEnvioSocket("localhost", central.getPuerto(), "caja-1", 2000)) {
            ConfirmacionEnvio confirmacion = canal.enviar(factura(1, "PVC-050", 10));

            assertTrue(confirmacion.isAceptado());
            assertEquals(1, confirmacion.getConsecutivo());
            assertEquals(90, registro.existenciasDe("PVC-050"));
        }
    }

    @Test
    void siLaCajaReenviaPorqueNoLeLlegoLaConfirmacionElCentralNoDuplica() throws IOException {
        try (CanalEnvioSocket canal = new CanalEnvioSocket("localhost", central.getPuerto(), "caja-1", 2000)) {
            Documento documento = factura(1, "PVC-050", 10);

            int primero = canal.enviar(documento).getConsecutivo();
            int reenvio = canal.enviar(documento).getConsecutivo();

            assertEquals(primero, reenvio);
            assertEquals(90, registro.existenciasDe("PVC-050"));
        }
    }

    @Test
    void unaConexionQueNoSeIdentificaSeCierraSinRegistrarNada() throws Exception {
        try (Socket intruso = new Socket("localhost", central.getPuerto());
             PrintWriter salida = new PrintWriter(intruso.getOutputStream(), true);
             BufferedReader entrada = new BufferedReader(
                     new InputStreamReader(intruso.getInputStream()))) {
            intruso.setSoTimeout(2000);
            salida.println("DOC|1|Factura de contado|-1|1|1.00|0.0000|PVC-050:5");

            assertNull(entrada.readLine());
            assertEquals(0, registro.getConsecutivo());
            assertEquals(100, registro.existenciasDe("PVC-050"));
        }
    }

    @Test
    void elCentralRechazaSiNoAlcanzaElInventarioYLaConexionSigueViva() throws IOException {
        try (CanalEnvioSocket canal = new CanalEnvioSocket("localhost", central.getPuerto(), "caja-1", 2000)) {
            ConfirmacionEnvio rechazo = canal.enviar(factura(1, "MAR-16", 3));
            ConfirmacionEnvio siguiente = canal.enviar(factura(2, "MAR-16", 2));

            assertFalse(rechazo.isAceptado());
            assertTrue(rechazo.getMotivo().contains("Existencias insuficientes"));
            assertTrue(siguiente.isAceptado());
            assertEquals(1, siguiente.getConsecutivo());
        }
    }

    @Test
    void tresCajasALaVezSeAtiendenCadaUnaEnSuHiloSinRepetirConsecutivo() throws Exception {
        List<Integer> consecutivos = new ArrayList<>();
        List<Thread> cajas = new ArrayList<>();
        for (int c = 1; c <= 3; c++) {
            String nombre = "caja-" + c;
            cajas.add(new Thread(() -> {
                try (CanalEnvioSocket canal = new CanalEnvioSocket("localhost", central.getPuerto(), nombre, 3000)) {
                    for (int i = 1; i <= 10; i++) {
                        int consecutivo = canal.enviar(factura(i, "PVC-050", 1)).getConsecutivo();
                        synchronized (consecutivos) {
                            consecutivos.add(consecutivo);
                        }
                    }
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                }
            }, nombre));
        }
        for (Thread caja : cajas) {
            caja.start();
        }
        for (Thread caja : cajas) {
            caja.join(5000);
        }

        assertEquals(30, consecutivos.size());
        assertEquals(30, consecutivos.stream().distinct().count());
        assertEquals(30, registro.getConsecutivo());
        assertEquals(70, registro.existenciasDe("PVC-050"));
        assertTrue(registro.getBitacora().get(0).contains("[atiende-caja-"));
    }

    @Test
    void siElCentralEstaApagadoElCanalAvisaConIOException() throws IOException {
        int puertoLibre;
        try (ServerSocket temporal = new ServerSocket(0)) {
            puertoLibre = temporal.getLocalPort();
        }
        try (CanalEnvioSocket canal = new CanalEnvioSocket("localhost", puertoLibre, "caja-1", 300)) {
            IOException aviso = assertThrows(IOException.class, () -> canal.enviar(factura(1, "PVC-050", 1)));
            assertTrue(aviso.getMessage().contains("Servidor Central"));
        }
    }

    @Test
    void elProcesadorMarcaProcesadoSoloCuandoElCentralConfirma() throws InterruptedException {
        ColaEnvio cola = new ColaEnvio();
        ProcesadorEnvios procesador = new ProcesadorEnvios(cola,
                new CanalEnvioSocket("localhost", central.getPuerto(), "caja-1", 2000), 1, 0);
        Thread hilo = new Thread(procesador, "procesador-envios");
        hilo.start();
        Documento aceptado = factura(1, "PVC-050", 5);
        Documento rechazado = factura(2, "MAR-16", 9);

        cola.encolar(aceptado);
        cola.encolar(rechazado);
        cola.cerrar();
        hilo.join(5000);

        assertEquals(EstadoDocumento.PROCESADO, aceptado.getEstado());
        assertEquals(1, aceptado.getNumeroCentral());
        assertEquals(EstadoDocumento.EMITIDO, rechazado.getEstado());
        assertTrue(rechazado.getRespuestaCentral().startsWith("Rechazado"));
        assertEquals(List.of(1), procesador.getProcesados());
        assertEquals(List.of(2), procesador.getRechazados());
    }

    @Test
    void siElCentralNoEstaElDocumentoQuedaPendienteDespuesDeLosReintentos() throws Exception {
        int puertoLibre;
        try (ServerSocket temporal = new ServerSocket(0)) {
            puertoLibre = temporal.getLocalPort();
        }
        ColaEnvio cola = new ColaEnvio();
        ProcesadorEnvios procesador = new ProcesadorEnvios(cola,
                new CanalEnvioSocket("localhost", puertoLibre, "caja-1", 300), 2, 10);
        Thread hilo = new Thread(procesador, "procesador-envios");
        hilo.start();
        Documento documento = factura(1, "PVC-050", 1);

        cola.encolar(documento);
        cola.cerrar();
        hilo.join(5000);

        assertEquals(EstadoDocumento.EMITIDO, documento.getEstado());
        assertTrue(documento.getRespuestaCentral().startsWith("Pendiente"));
        assertEquals(List.of(1), procesador.getSinEnviar());
    }

    @Test
    void alCerrarElServidorSeCierranLasConexionesDeLasCajas() throws Exception {
        try (CanalEnvioSocket canal = new CanalEnvioSocket("localhost", central.getPuerto(), "caja-1", 1000)) {
            canal.enviar(factura(1, "PVC-050", 1));
            assertEquals(1, central.cajasConectadas());

            central.close();

            assertThrows(IOException.class, () -> canal.enviar(factura(2, "PVC-050", 1)));
            assertFalse(canal.estaConectado());
        }
    }
}
