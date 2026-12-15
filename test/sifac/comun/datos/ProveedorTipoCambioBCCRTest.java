package sifac.comun.datos;

import java.io.IOException;
import java.time.Duration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ProveedorTipoCambioBCCRTest {

    @Test
    void leeElValorDeLaRespuestaXmlDelBCCR() throws IOException {
        String escapado = "<string>&lt;Datos_de_INGC011_CAT_INDICADORECONOMIC&gt;&lt;INGC011_CAT_INDICADORECONOMIC&gt;"
                + "&lt;COD_INDICADORINTERNO&gt;318&lt;/COD_INDICADORINTERNO&gt;"
                + "&lt;NUM_VALOR&gt;511.27000000&lt;/NUM_VALOR&gt;&lt;/INGC011_CAT_INDICADORECONOMIC&gt;</string>";
        String plano = "<Datos><NUM_VALOR>498,10</NUM_VALOR></Datos>";

        assertEquals(511.27, ProveedorTipoCambioBCCR.interpretar(escapado), 0.0001);
        assertEquals(498.10, ProveedorTipoCambioBCCR.interpretar(plano), 0.0001);
    }

    @Test
    void unaRespuestaSinValorSeReportaComoFalla() {
        assertThrows(IOException.class, () -> ProveedorTipoCambioBCCR.interpretar("<Datos></Datos>"));
    }

    @Test
    void sinCorreoNiTokenAvisaSinSalirAInternet() {
        ProveedorTipoCambioBCCR bccr = new ProveedorTipoCambioBCCR(ProveedorTipoCambioBCCR.URL_PREDETERMINADA,
                "", "", "SIFAC", Duration.ofSeconds(1));

        IOException aviso = assertThrows(IOException.class, bccr::obtenerVentaDolar);
        assertTrue(aviso.getMessage().contains("token"));
    }
}
