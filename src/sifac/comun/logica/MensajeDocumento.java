package sifac.comun.logica;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import sifac.comun.entidades.Documento;
import sifac.comun.entidades.LineaDetalle;

public final class MensajeDocumento {
    public static final String HOLA = "HOLA";
    public static final String BIENVENIDA = "BIENVENIDA";
    public static final String DOCUMENTO = "DOC";
    public static final String ACEPTADO = "OK";
    public static final String RECHAZADO = "RECHAZADO";
    public static final String ERROR = "ERROR";
    public static final String SALIR = "SALIR";

    private static final String SEPARADOR = "|";
    private static final String SEPARADOR_REGEX = "\\|";
    private static final int CAMPOS = 8;

    private final int numeroLocal;
    private final String tipo;
    private final int signoInventario;
    private final String cedula;
    private final double total;
    private final double tipoCambio;
    private final Map<String, Integer> cantidades;

    private MensajeDocumento(int numeroLocal, String tipo, int signoInventario, String cedula, double total,
                             double tipoCambio, Map<String, Integer> cantidades) {
        this.numeroLocal = numeroLocal;
        this.tipo = tipo;
        this.signoInventario = signoInventario;
        this.cedula = cedula;
        this.total = total;
        this.tipoCambio = tipoCambio;
        this.cantidades = Collections.unmodifiableMap(cantidades);
    }

    public static String codificar(Documento documento) {
        if (documento == null) {
            throw new IllegalArgumentException("El documento es obligatorio.");
        }
        StringBuilder lineas = new StringBuilder();
        for (LineaDetalle linea : documento.getDetalles()) {
            if (lineas.length() > 0) {
                lineas.append(';');
            }
            lineas.append(linea.getProducto().getCodigo()).append(':').append(linea.getCantidad());
        }
        return String.join(SEPARADOR, DOCUMENTO,
                String.valueOf(documento.getNumero()),
                limpiar(documento.getTipo()),
                String.valueOf(documento.signoInventario()),
                limpiar(documento.getCliente().getCedula()),
                String.format(Locale.ROOT, "%.2f", documento.calcularTotal()),
                String.format(Locale.ROOT, "%.4f", documento.getTipoCambio()),
                lineas.toString());
    }

    public static MensajeDocumento interpretar(String linea) {
        if (linea == null) {
            throw new IllegalArgumentException("El mensaje está vacío.");
        }
        String[] partes = linea.split(SEPARADOR_REGEX, -1);
        if (partes.length != CAMPOS || !partes[0].equals(DOCUMENTO)) {
            throw new IllegalArgumentException("El mensaje no tiene el formato de un documento.");
        }
        try {
            int numeroLocal = Integer.parseInt(partes[1]);
            int signo = Integer.parseInt(partes[3]);
            double total = Double.parseDouble(partes[5]);
            double tipoCambio = Double.parseDouble(partes[6]);
            if (numeroLocal <= 0 || signo < -1 || signo > 1 || partes[4].isBlank()) {
                throw new IllegalArgumentException("Los datos del documento no son válidos.");
            }
            return new MensajeDocumento(numeroLocal, partes[2], signo, partes[4], total, tipoCambio,
                    interpretarLineas(partes[7]));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("El documento trae un número mal escrito.");
        }
    }

    private static Map<String, Integer> interpretarLineas(String texto) {
        if (texto.isBlank()) {
            throw new IllegalArgumentException("El documento no trae líneas.");
        }
        Map<String, Integer> cantidades = new LinkedHashMap<>();
        for (String linea : texto.split(";")) {
            String[] campos = linea.split(":");
            if (campos.length != 2 || campos[0].isBlank()) {
                throw new IllegalArgumentException("La línea '" + linea + "' no es válida.");
            }
            int cantidad = Integer.parseInt(campos[1]);
            if (cantidad <= 0) {
                throw new IllegalArgumentException("La cantidad de " + campos[0] + " debe ser mayor a cero.");
            }
            cantidades.merge(campos[0].trim().toUpperCase(), cantidad, Integer::sum);
        }
        return cantidades;
    }

    private static String limpiar(String texto) {
        return texto.replace(SEPARADOR, " ").replace("\n", " ").replace("\r", " ");
    }

    public int getNumeroLocal() {
        return numeroLocal;
    }

    public String getTipo() {
        return tipo;
    }

    public int getSignoInventario() {
        return signoInventario;
    }

    public String getCedula() {
        return cedula;
    }

    public double getTotal() {
        return total;
    }

    public double getTipoCambio() {
        return tipoCambio;
    }

    public Map<String, Integer> getCantidades() {
        return cantidades;
    }
}
