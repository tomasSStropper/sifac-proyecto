package sifac.comun.logica;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Locale;

public class ServicioTipoCambio {
    public static final Duration VIGENCIA_PREDETERMINADA = Duration.ofMinutes(30);

    private final ProveedorTipoCambio proveedor;
    private final Duration vigencia;
    private final Path archivoCache;
    private double ultimaVenta;
    private LocalDateTime ultimaConsulta;
    private LocalDateTime vigenteHasta;

    public ServicioTipoCambio(ProveedorTipoCambio proveedor, Duration vigencia, Path archivoCache) {
        if (proveedor == null || vigencia == null || vigencia.isNegative()) {
            throw new IllegalArgumentException("El proveedor y la vigencia del tipo de cambio son obligatorios.");
        }
        this.proveedor = proveedor;
        this.vigencia = vigencia;
        this.archivoCache = archivoCache;
        cargarCache();
    }

    public synchronized TipoCambio obtener() {
        LocalDateTime ahora = LocalDateTime.now();
        if (vigenteHasta != null && vigenteHasta.isAfter(ahora)) {
            return new TipoCambio(ultimaVenta, ultimaConsulta, true, "");
        }
        try {
            double venta = proveedor.obtenerVentaDolar();
            if (!Double.isFinite(venta) || venta <= 0) {
                throw new IOException("el BCCR devolvió un tipo de cambio inválido (" + venta + ")");
            }
            ultimaVenta = venta;
            ultimaConsulta = ahora;
            vigenteHasta = ahora.plus(vigencia);
            guardarCache();
            return new TipoCambio(venta, ahora, false, "");
        } catch (IOException e) {
            if (ultimaConsulta == null) {
                throw new IllegalStateException("El servicio del BCCR no respondió (" + e.getMessage()
                        + ") y no hay un tipo de cambio guardado. Facture en colones o intente más tarde.");
            }
            return new TipoCambio(ultimaVenta, ultimaConsulta, true,
                    "El BCCR no respondió (" + e.getMessage() + "); se usa el último tipo de cambio guardado.");
        }
    }

    private void cargarCache() {
        if (archivoCache == null || !Files.exists(archivoCache)) {
            return;
        }
        try (BufferedReader lector = Files.newBufferedReader(archivoCache, StandardCharsets.UTF_8)) {
            String linea = lector.readLine();
            String[] partes = linea == null ? new String[0] : linea.split(";");
            if (partes.length == 2) {
                double venta = Double.parseDouble(partes[0]);
                LocalDateTime momento = LocalDateTime.parse(partes[1]);
                if (venta > 0) {
                    ultimaVenta = venta;
                    ultimaConsulta = momento;
                }
            }
        } catch (IOException | RuntimeException e) {
            System.out.println("[tipo de cambio] no se pudo leer el caché: " + e.getMessage());
        }
    }

    private void guardarCache() {
        if (archivoCache == null) {
            return;
        }
        try (BufferedWriter escritor = Files.newBufferedWriter(archivoCache, StandardCharsets.UTF_8)) {
            escritor.write(String.format(Locale.ROOT, "%.4f;%s", ultimaVenta, ultimaConsulta));
            escritor.newLine();
        } catch (IOException e) {
            System.out.println("[tipo de cambio] no se pudo guardar el caché: " + e.getMessage());
        }
    }
}
