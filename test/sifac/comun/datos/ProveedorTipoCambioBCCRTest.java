package sifac.comun.datos;

import java.io.IOException;
import java.time.Duration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ProveedorTipoCambioBCCRTest {

    @Test
    void leeElValorDeLaRespuestaJsonDelBCCR() throws IOException {
        String json = "{\"estado\":true,\"datos\":[{\"codigoIndicador\":\"318\",\"series\":"
                + "[{\"fecha\":\"2026-12-15\",\"valorDatoPorPeriodo\":445.11000000}]}]}";

        assertEquals(445.11, ProveedorTipoCambioBCCR.interpretar(json), 0.0001);
    }

    @Test
    void unaRespuestaSinValorSeReportaComoFalla() {
        assertThrows(IOException.class, () -> ProveedorTipoCambioBCCR.interpretar("<Datos></Datos>"));
    }

    @Test
    void sinTokenAvisaSinSalirAInternet() {
        ProveedorTipoCambioBCCR bccr = new ProveedorTipoCambioBCCR(ProveedorTipoCambioBCCR.URL_PREDETERMINADA,
                "", Duration.ofSeconds(1));

        IOException aviso = assertThrows(IOException.class, bccr::obtenerVentaDolar);
        assertTrue(aviso.getMessage().contains("token"));
    }
}
