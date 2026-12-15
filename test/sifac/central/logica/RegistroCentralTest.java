package sifac.central.logica;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import sifac.comun.datos.RepositorioProductosMemoria;
import sifac.comun.entidades.ExistenciasInsuficientesException;
import sifac.comun.entidades.Producto;
import sifac.comun.logica.MensajeDocumento;

import static org.junit.jupiter.api.Assertions.*;

class RegistroCentralTest {

    private RegistroCentral registroCon(int tubos, int martillos) {
        return new RegistroCentral(new RepositorioProductosMemoria(List.of(
                new Producto("PVC-050", "Tubo PVC 1/2", 1000, tubos),
                new Producto("MAR-16", "Martillo 16 oz", 6500, martillos))));
    }

    private static MensajeDocumento factura(int numero, String lineas) {
        return MensajeDocumento.interpretar("DOC|" + numero + "|Factura de contado|-1|104560789|1.00|0.0000|" + lineas);
    }

    @Test
    void asignaConsecutivosSeguidosYDescuentaElInventario() {
        RegistroCentral registro = registroCon(100, 2);

        assertEquals(1, registro.registrar("caja-1", factura(1, "PVC-050:10")));
        assertEquals(2, registro.registrar("caja-2", factura(1, "PVC-050:5")));
        assertEquals(85, registro.existenciasDe("PVC-050"));
    }

    @Test
    void siUnaLineaNoAlcanzaNoSeTocaNingunProductoNiSeGastaConsecutivo() {
        RegistroCentral registro = registroCon(100, 2);

        assertThrows(ExistenciasInsuficientesException.class,
                () -> registro.registrar("caja-1", factura(1, "PVC-050:10;MAR-16:3")));

        assertEquals(100, registro.existenciasDe("PVC-050"));
        assertEquals(2, registro.existenciasDe("MAR-16"));
        assertEquals(0, registro.getConsecutivo());
        assertEquals(1, registro.getRechazados());
    }

    @Test
    void laNotaDeCreditoDevuelveInventarioYLaProformaNoLoToca() {
        RegistroCentral registro = registroCon(100, 2);

        registro.registrar("caja-1", MensajeDocumento.interpretar(
                "DOC|1|Nota de crédito|1|104560789|-11300.00|0.0000|PVC-050:10"));
        registro.registrar("caja-1", MensajeDocumento.interpretar(
                "DOC|2|Proforma|0|104560789|11300.00|0.0000|PVC-050:50"));

        assertEquals(110, registro.existenciasDe("PVC-050"));
    }

    @Test
    void unReenvioDelMismoDocumentoNoSeCuentaDosVeces() {
        RegistroCentral registro = registroCon(100, 2);

        int primero = registro.registrar("caja-1", "sesion-a", factura(1, "PVC-050:10"));
        int reenvio = registro.registrar("caja-1", "sesion-a", factura(1, "PVC-050:10"));
        int otraSesion = registro.registrar("caja-1", "sesion-b", factura(1, "PVC-050:10"));

        assertEquals(primero, reenvio);
        assertEquals(2, otraSesion);
        assertEquals(80, registro.existenciasDe("PVC-050"));
    }

    @Test
    void productoQueNoExisteEnElCentralSeRechaza() {
        RegistroCentral registro = registroCon(100, 2);

        assertThrows(IllegalArgumentException.class, () -> registro.registrar("caja-1", factura(1, "XYZ-1:1")));
    }

    @Test
    void variasCajasALaVezNoRepitenConsecutivoNiVendenDeMas() throws InterruptedException {
        for (int ronda = 0; ronda < 20; ronda++) {
            RegistroCentral registro = registroCon(100, 2);
            List<Integer> consecutivos = Collections.synchronizedList(new ArrayList<>());
            List<Thread> cajas = new ArrayList<>();
            for (int c = 1; c <= 8; c++) {
                String caja = "caja-" + c;
                cajas.add(new Thread(() -> {
                    for (int i = 1; i <= 25; i++) {
                        try {
                            consecutivos.add(registro.registrar(caja, factura(i, "PVC-050:1")));
                        } catch (ExistenciasInsuficientesException e) {
                            continue;
                        }
                    }
                }, caja));
            }
            for (Thread caja : cajas) {
                caja.start();
            }
            for (Thread caja : cajas) {
                caja.join();
            }

            Set<Integer> distintos = new HashSet<>(consecutivos);
            assertEquals(100, consecutivos.size(), "ronda " + ronda);
            assertEquals(100, distintos.size(), "ronda " + ronda);
            assertEquals(0, registro.existenciasDe("PVC-050"), "ronda " + ronda);
            assertEquals(100, registro.getRechazados(), "ronda " + ronda);
        }
    }
}
