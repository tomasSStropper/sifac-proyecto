package sifac.comun.logica;

public final class ConfirmacionEnvio {
    private final boolean aceptado;
    private final int consecutivo;
    private final String motivo;

    private ConfirmacionEnvio(boolean aceptado, int consecutivo, String motivo) {
        this.aceptado = aceptado;
        this.consecutivo = consecutivo;
        this.motivo = motivo;
    }

    public static ConfirmacionEnvio aceptado(int consecutivo) {
        if (consecutivo <= 0) {
            throw new IllegalArgumentException("El consecutivo debe ser mayor a cero.");
        }
        return new ConfirmacionEnvio(true, consecutivo, "");
    }

    public static ConfirmacionEnvio rechazado(String motivo) {
        return new ConfirmacionEnvio(false, 0, motivo == null ? "Sin motivo" : motivo);
    }

    public boolean isAceptado() {
        return aceptado;
    }

    public int getConsecutivo() {
        return consecutivo;
    }

    public String getMotivo() {
        return motivo;
    }
}
