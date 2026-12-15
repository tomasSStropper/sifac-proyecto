package sifac.comun.logica;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public final class TipoCambio {
    private static final DateTimeFormatter FORMATO = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final double venta;
    private final LocalDateTime obtenido;
    private final boolean desdeCache;
    private final String aviso;

    public TipoCambio(double venta, LocalDateTime obtenido, boolean desdeCache, String aviso) {
        if (!Double.isFinite(venta) || venta <= 0 || obtenido == null) {
            throw new IllegalArgumentException("El tipo de cambio no es válido.");
        }
        this.venta = venta;
        this.obtenido = obtenido;
        this.desdeCache = desdeCache;
        this.aviso = aviso == null ? "" : aviso;
    }

    public double getVenta() {
        return venta;
    }

    public LocalDateTime getObtenido() {
        return obtenido;
    }

    public boolean isDesdeCache() {
        return desdeCache;
    }

    public String getAviso() {
        return aviso;
    }

    @Override
    public String toString() {
        return String.format("CRC %.2f por dólar (%s del %s)", venta,
                desdeCache ? "último valor guardado" : "BCCR", FORMATO.format(obtenido));
    }
}
