package sifac.comun.datos;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import sifac.comun.logica.ProveedorTipoCambio;

public class ProveedorTipoCambioBCCR implements ProveedorTipoCambio {
    public static final String URL_PREDETERMINADA =
            "https://gee.bccr.fi.cr/Indicadores/Suscripciones/WS/wsindicadoreseconomicos.asmx/ObtenerIndicadoresEconomicosXML";
    public static final String INDICADOR_VENTA = "318";

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final Pattern VALOR = Pattern.compile("NUM_VALOR\\s*(?:>|&gt;)\\s*([0-9]+(?:[.,][0-9]+)?)");

    private final String url;
    private final String correo;
    private final String token;
    private final String nombre;
    private final Duration espera;
    private final HttpClient cliente;

    public ProveedorTipoCambioBCCR(String url, String correo, String token, String nombre, Duration espera) {
        if (url == null || url.isBlank() || espera == null || espera.isNegative() || espera.isZero()) {
            throw new IllegalArgumentException("La dirección y el tiempo de espera del BCCR son obligatorios.");
        }
        this.url = url.trim();
        this.correo = correo == null ? "" : correo.trim();
        this.token = token == null ? "" : token.trim();
        this.nombre = nombre == null || nombre.isBlank() ? "SIFAC" : nombre.trim();
        this.espera = espera;
        this.cliente = HttpClient.newBuilder().connectTimeout(espera).build();
    }

    @Override
    public double obtenerVentaDolar() throws IOException {
        if (correo.isEmpty() || token.isEmpty()) {
            throw new IOException("faltan el correo y el token de suscripción del BCCR en bccr.properties");
        }
        String hoy = FECHA.format(LocalDate.now());
        String consulta = "Indicador=" + INDICADOR_VENTA
                + "&FechaInicio=" + codificar(hoy)
                + "&FechaFinal=" + codificar(hoy)
                + "&Nombre=" + codificar(nombre)
                + "&SubNiveles=N"
                + "&CorreoElectronico=" + codificar(correo)
                + "&Token=" + codificar(token);
        HttpRequest solicitud = HttpRequest.newBuilder(URI.create(url + "?" + consulta))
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
        return Double.parseDouble(valor.group(1).replace(',', '.'));
    }

    private static String codificar(String texto) {
        return URLEncoder.encode(texto, StandardCharsets.UTF_8);
    }
}
