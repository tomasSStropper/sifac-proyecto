package sifac.comun.datos;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import sifac.comun.logica.ProveedorTipoCambio;

public class ProveedorTipoCambioBCCR implements ProveedorTipoCambio {
    public static final String URL_PREDETERMINADA =
            "https://apim.bccr.fi.cr/SDDE/api/Bccr.GE.SDDE.Publico.Indicadores.API/indicadoresEconomicos/";
    public static final String INDICADOR_VENTA = "318";

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("yyyy/MM/dd");
    private static final Pattern VALOR = Pattern.compile("\"valorDatoPorPeriodo\"\\s*:\\s*([0-9]+(?:\\.[0-9]+)?)");

    private final String url;
    private final String token;
    private final Duration espera;
    private final HttpClient cliente;

    public ProveedorTipoCambioBCCR(String url, String token, Duration espera) {
        if (url == null || url.isBlank() || espera == null || espera.isNegative() || espera.isZero()) {
            throw new IllegalArgumentException("La dirección y el tiempo de espera del BCCR son obligatorios.");
        }
        this.url = url.trim();
        this.token = token == null ? "" : token.trim();
        this.espera = espera;
        this.cliente = HttpClient.newBuilder().connectTimeout(espera).build();
    }

    @Override
    public double obtenerVentaDolar() throws IOException {
        if (token.isEmpty()) {
            throw new IOException("falta el token del BCCR en bccr.properties");
        }
        String hoy = FECHA.format(LocalDate.now());
        String consulta = INDICADOR_VENTA + "/series?fechaInicio=" + hoy
                + "&fechaFin=" + hoy
                + "&idioma=ES";
        HttpRequest solicitud = HttpRequest.newBuilder(URI.create(url + consulta))
                .header("Authorization", "Bearer " + token)
                .timeout(espera)
                .GET()
                .build();
        try {
            HttpResponse<String> respuesta = cliente.send(solicitud, HttpResponse.BodyHandlers.ofString());
            if (respuesta.statusCode() != 200) {
                throw new IOException("el BCCR respondió con el código " + respuesta.statusCode());
            }
            return interpretar(respuesta.body());
        } catch (HttpTimeoutException e) {
            throw new IOException("el BCCR no respondió en " + espera.toSeconds() + " s", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("la consulta al BCCR se interrumpió", e);
        }
    }

    static double interpretar(String cuerpo) throws IOException {
        if (cuerpo == null) {
            throw new IOException("el BCCR respondió vacío");
        }
        Matcher valor = VALOR.matcher(cuerpo);
        if (!valor.find()) {
            throw new IOException("la respuesta del BCCR no trae el tipo de cambio de hoy");
        }
        return Double.parseDouble(valor.group(1));
    }
}
