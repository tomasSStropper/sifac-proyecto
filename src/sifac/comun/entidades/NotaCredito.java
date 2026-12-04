package sifac.comun.entidades;

public class NotaCredito extends Documento {

    public NotaCredito(int numero, Cliente cliente, double impuesto) {
        super(numero, cliente, impuesto);
    }

    @Override
    public String getTipo() {
        return "Nota de crédito";
    }

    @Override
    public double calcularTotal() {
        double subtotal = calcularSubtotal();
        double impuesto = subtotal * getImpuesto() / 100;
        return -(subtotal + impuesto);
    }

    @Override
    public int signoInventario() {
        return 1;
    }
}
