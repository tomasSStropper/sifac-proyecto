package sifac.comun.logica;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import sifac.comun.entidades.Cliente;
import sifac.comun.entidades.Documento;
import sifac.comun.entidades.FacturaContado;
import sifac.comun.entidades.LineaDetalle;
import sifac.comun.entidades.Producto;

import static org.junit.jupiter.api.Assertions.*;

class ServicioTipoCambioTest {

    private static class BCCRFalso implements ProveedorTipoCambio {
        double valor;
        boolean caido;
        int consultas;

        BCCRFalso(double valor) {
            this.valor = valor;
        }

        @Override
        public double obtenerVentaDolar() throws IOException {
            consultas++;
            if (caido) {
                throw new IOException("sin conexión");
            }
            return valor;
        }
    }

    @Test
    void consultaAlBCCRYDentroDeLaVigenciaUsaElCache() {
        BCCRFalso bccr = new BCCRFalso(512.5);
        ServicioTipoCambio servicio = new ServicioTipoCambio(bccr, Duration.ofMinutes(30), null);

        TipoCambio primero = servicio.obtener();
        TipoCambio segundo = servicio.obtener();

        assertEquals(512.5, primero.getVenta(), 0.0001);
        assertFalse(primero.isDesdeCache());
        assertTrue(segundo.isDesdeCache());
        assertEquals(1, bccr.consultas);
    }

    @Test
    void siElBCCRNoRespondeUsaElUltimoValorYAvisa() {
        BCCRFalso bccr = new BCCRFalso(512.5);
        ServicioTipoCambio servicio = new ServicioTipoCambio(bccr, Duration.ZERO, null);
        servicio.obtener();
        bccr.caido = true;

        TipoCambio respaldo = servicio.obtener();

        assertEquals(512.5, respaldo.getVenta(), 0.0001);
        assertTrue(respaldo.isDesdeCache());
        assertTrue(respaldo.getAviso().contains("no respondió"));
    }

    @Test
    void siElBCCRNoRespondeYNoHayCacheSeAvisaAlUsuario() {
        BCCRFalso bccr = new BCCRFalso(512.5);
        bccr.caido = true;
        ServicioTipoCambio servicio = new ServicioTipoCambio(bccr, Duration.ofMinutes(30), null);

        IllegalStateException aviso = assertThrows(IllegalStateException.class, servicio::obtener);
        assertTrue(aviso.getMessage().contains("Facture en colones"));
    }

    @Test
    void elCacheSobreviveAUnReinicioDeLaCaja() throws IOException {
        Path archivo = Files.createTempFile("tipo-cambio", ".txt");
        try {
            new ServicioTipoCambio(new BCCRFalso(509.75), Duration.ofMinutes(30), archivo).obtener();
            BCCRFalso caido = new BCCRFalso(0);
            caido.caido = true;

            TipoCambio recuperado = new ServicioTipoCambio(caido, Duration.ofMinutes(30), archivo).obtener();

            assertEquals(509.75, recuperado.getVenta(), 0.0001);
            assertTrue(recuperado.isDesdeCache());
            assertEquals(1, caido.consultas);
        } finally {
            Files.deleteIfExists(archivo);
        }
    }

    @Test
    void unValorInvalidoDelBCCRNoSeGuarda() {
        ServicioTipoCambio servicio = new ServicioTipoCambio(new BCCRFalso(-1), Duration.ofMinutes(30), null);

        assertThrows(IllegalStateException.class, servicio::obtener);
    }

    @Test
    void laFacturaEnDolaresConvierteElTotalConElTipoDeCambio() {
        Documento factura = new FacturaContado(1, new Cliente("104560789", "Ana Mora"), 13, 5);
        factura.agregarDetalle(new LineaDetalle(new Producto("PVC-050", "Tubo", 1000, 100), 10));
        factura.facturarEnDolares(500);

        assertEquals(10735.0, factura.calcularTotal(), 0.001);
        assertEquals(21.47, factura.calcularTotalDolares(), 0.001);
        assertThrows(IllegalArgumentException.class, () -> factura.facturarEnDolares(0));
    }
}
