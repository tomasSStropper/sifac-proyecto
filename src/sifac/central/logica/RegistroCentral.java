package sifac.central.logica;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import sifac.comun.datos.RepositorioProductos;
import sifac.comun.entidades.ExistenciasInsuficientesException;
import sifac.comun.entidades.Producto;
import sifac.comun.logica.MensajeDocumento;

public class RegistroCentral {
    private final RepositorioProductos productos;
    private final List<String> bitacora = new ArrayList<>();
    private final Map<String, Integer> aceptados = new HashMap<>();
    private int consecutivo;
    private int rechazados;

    public RegistroCentral(RepositorioProductos productos) {
        if (productos == null) {
            throw new IllegalArgumentException("El inventario del Servidor Central es obligatorio.");
        }
        this.productos = productos;
    }

    public int registrar(String caja, MensajeDocumento documento) {
        return registrar(caja, caja, documento);
    }

    public synchronized int registrar(String caja, String sesion, MensajeDocumento documento) {
        if (caja == null || caja.isBlank() || sesion == null || sesion.isBlank() || documento == null) {
            throw new IllegalArgumentException("La caja, la sesión y el documento son obligatorios.");
        }
        String clave = sesion + "#" + documento.getNumeroLocal();
        Integer repetido = aceptados.get(clave);
        if (repetido != null) {
            bitacora.add(repetido + " <- " + caja + " reenvió " + documento.getTipo() + " N.º "
                    + documento.getNumeroLocal() + " (ya registrado)");
            return repetido;
        }
        List<Producto> encontrados = new ArrayList<>();
        for (Map.Entry<String, Integer> linea : documento.getCantidades().entrySet()) {
            Producto producto = productos.buscar(linea.getKey());
            if (producto == null) {
                rechazados++;
                throw new IllegalArgumentException("El producto " + linea.getKey() + " no existe en el inventario central.");
            }
            if (documento.getSignoInventario() < 0 && producto.getExistencias() < linea.getValue()) {
                rechazados++;
                throw new ExistenciasInsuficientesException(producto.getCodigo(), producto.getExistencias(),
                        linea.getValue());
            }
            encontrados.add(producto);
        }
        int indice = 0;
        for (int cantidad : documento.getCantidades().values()) {
            aplicar(documento.getSignoInventario(), encontrados.get(indice++), cantidad);
        }
        consecutivo++;
        aceptados.put(clave, consecutivo);
        bitacora.add(consecutivo + " <- " + caja + " " + documento.getTipo() + " N.º " + documento.getNumeroLocal()
                + " [" + Thread.currentThread().getName() + "]");
        return consecutivo;
    }

    public synchronized int getConsecutivo() {
        return consecutivo;
    }

    public synchronized int getRechazados() {
        return rechazados;
    }

    public synchronized List<String> getBitacora() {
        return new ArrayList<>(bitacora);
    }

    public int existenciasDe(String codigo) {
        Producto producto = productos.buscar(codigo);
        if (producto == null) {
            throw new IllegalArgumentException("El producto " + codigo + " no existe.");
        }
        return producto.getExistencias();
    }

    private static void aplicar(int signo, Producto producto, int cantidad) {
        if (signo < 0) {
            producto.descontar(cantidad);
        } else if (signo > 0) {
            producto.reponer(cantidad);
        }
    }
}
