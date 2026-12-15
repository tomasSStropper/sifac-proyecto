package sifac.comun.logica;

import org.junit.jupiter.api.Test;
import sifac.comun.entidades.Cliente;
import sifac.comun.entidades.Documento;
import sifac.comun.entidades.LineaDetalle;
import sifac.comun.entidades.NotaCredito;
import sifac.comun.entidades.Producto;

import static org.junit.jupiter.api.Assertions.*;

class MensajeDocumentoTest {

    private Documento notaConDosLineas() {
        Documento nota = new NotaCredito(7, new Cliente("104560789", "Ana Mora"), 13);
        nota.agregarDetalle(new LineaDetalle(new Producto("PVC-050", "Tubo", 1000, 10), 10));
        nota.agregarDetalle(new LineaDetalle(new Producto("CLA-2", "Clavos", 1200, 10), 2));
        return nota;
    }

    @Test
    void elDocumentoViajaPorElSocketSinPerderDatos() {
        MensajeDocumento recibido = MensajeDocumento.interpretar(MensajeDocumento.codificar(notaConDosLineas()));

        assertEquals(7, recibido.getNumeroLocal());
        assertEquals("Nota de crédito", recibido.getTipo());
        assertEquals(1, recibido.getSignoInventario());
        assertEquals("104560789", recibido.getCedula());
        assertEquals(-14012.0, recibido.getTotal(), 0.001);
        assertEquals(10, (int) recibido.getCantidades().get("PVC-050"));
        assertEquals(2, (int) recibido.getCantidades().get("CLA-2"));
    }

    @Test
    void elMismoProductoEnDosLineasSeSuma() {
        MensajeDocumento recibido = MensajeDocumento.interpretar("DOC|1|Factura de contado|-1|1|100.00|0.0000|CLA-2:1;CLA-2:4");

        assertEquals(5, (int) recibido.getCantidades().get("CLA-2"));
    }

    @Test
    void unMensajeMalFormadoSeRechaza() {
        assertThrows(IllegalArgumentException.class, () -> MensajeDocumento.interpretar("HOLA"));
        assertThrows(IllegalArgumentException.class,
                () -> MensajeDocumento.interpretar("DOC|x|Factura|-1|1|100|0|CLA-2:1"));
        assertThrows(IllegalArgumentException.class,
                () -> MensajeDocumento.interpretar("DOC|1|Factura|-1|1|100|0|CLA-2:0"));
        assertThrows(IllegalArgumentException.class,
                () -> MensajeDocumento.interpretar("DOC|1|Factura|-1|1|100|0|"));
    }
}
