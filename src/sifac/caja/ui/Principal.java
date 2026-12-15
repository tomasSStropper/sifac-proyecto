package sifac.caja.ui;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Scanner;
import sifac.comun.datos.CanalEnvioSocket;
import sifac.comun.datos.ProveedorTipoCambioBCCR;
import sifac.comun.datos.RepositorioClientesSocket;
import sifac.comun.datos.RepositorioDocumentosMemoria;
import sifac.comun.datos.RepositorioProductosMemoria;
import sifac.comun.entidades.Cliente;
import sifac.comun.entidades.Documento;
import sifac.comun.entidades.LineaDetalle;
import sifac.comun.entidades.Producto;
import sifac.comun.entidades.RegistroEstado;
import sifac.comun.logica.ColaEnvio;
import sifac.comun.logica.ProcesadorEnvios;
import sifac.comun.logica.ResumenCierre;
import sifac.comun.logica.ServicioFacturacion;
import sifac.comun.logica.ServicioTipoCambio;
import sifac.comun.logica.TipoCambio;
import sifac.comun.logica.TipoDocumento;

public class Principal {
    private static final String HOST_PADRON = "localhost";
    private static final int PUERTO_PADRON = 5051;
    private static final String HOST_CENTRAL = "localhost";
    private static final int PUERTO_CENTRAL = 5060;
    private static final String CONFIGURACION_BCCR = "bccr.properties";
    private static final String CACHE_TIPO_CAMBIO = "tipo_cambio_cache.txt";
    private static final Duration ESPERA_BCCR = Duration.ofSeconds(8);

    private final Scanner entrada = new Scanner(System.in);
    private final ServicioFacturacion servicio;
    private final ServicioTipoCambio tipoCambio;
    private final String caja;

    public Principal(ServicioFacturacion servicio, ServicioTipoCambio tipoCambio, String caja) {
        this.servicio = servicio;
        this.tipoCambio = tipoCambio;
        this.caja = caja;
    }

    public static void main(String[] args) throws InterruptedException {
        String caja = args.length > 0 ? args[0] : "caja-1";
        String hostCentral = args.length > 1 ? args[1] : HOST_CENTRAL;

        ColaEnvio cola = new ColaEnvio();
        ServicioFacturacion servicio = new ServicioFacturacion(
                new RepositorioClientesSocket(HOST_PADRON, PUERTO_PADRON),
                new RepositorioProductosMemoria(),
                new RepositorioDocumentosMemoria(),
                cola);
        ServicioTipoCambio tipoCambio = new ServicioTipoCambio(crearProveedorBCCR(),
                ServicioTipoCambio.VIGENCIA_PREDETERMINADA, Path.of(CACHE_TIPO_CAMBIO));

        ProcesadorEnvios envios = new ProcesadorEnvios(cola,
                new CanalEnvioSocket(hostCentral, PUERTO_CENTRAL, caja),
                ProcesadorEnvios.REINTENTOS_PREDETERMINADOS, ProcesadorEnvios.ESPERA_REINTENTO_MS);
        Thread procesador = new Thread(envios, "procesador-envios");
        procesador.start();

        new Principal(servicio, tipoCambio, caja).menu();

        int pendientes = servicio.pendientesDeEnvio();
        if (pendientes > 0) {
            System.out.println("Enviando " + pendientes + " documento(s) pendiente(s) al Servidor Central antes de salir...");
        }
        cola.cerrar();
        procesador.join();
        if (!envios.getSinEnviar().isEmpty()) {
            System.out.println("No se pudieron enviar al Servidor Central: " + envios.getSinEnviar());
        }
        if (!envios.getRechazados().isEmpty()) {
            System.out.println("Rechazados por el Servidor Central: " + envios.getRechazados());
        }
        System.out.println("Hasta luego.");
    }

    private static ProveedorTipoCambioBCCR crearProveedorBCCR() {
        Properties configuracion = new Properties();
        Path archivo = Path.of(CONFIGURACION_BCCR);
        if (Files.exists(archivo)) {
            try (InputStream lector = Files.newInputStream(archivo)) {
                configuracion.load(lector);
            } catch (IOException e) {
                System.out.println("No se pudo leer " + CONFIGURACION_BCCR + ": " + e.getMessage());
            }
        }
        return new ProveedorTipoCambioBCCR(
                configuracion.getProperty("url", ProveedorTipoCambioBCCR.URL_PREDETERMINADA),
                configuracion.getProperty("correo", System.getenv("BCCR_CORREO")),
                configuracion.getProperty("token", System.getenv("BCCR_TOKEN")),
                configuracion.getProperty("nombre", "SIFAC"),
                ESPERA_BCCR);
    }

    private void menu() {
        int opcion = -1;
        while (opcion != 0) {
            System.out.println("\nSIFAC " + caja + "  (pendientes de envío: " + servicio.pendientesDeEnvio() + ")");
            System.out.println("1. Registrar cliente");
            System.out.println("2. Consultar cliente por cédula");
            System.out.println("3. Ver clientes");
            System.out.println("4. Nuevo documento");
            System.out.println("5. Listar documentos del día por monto");
            System.out.println("6. Buscar documento por número");
            System.out.println("7. Cierre de caja del día");
            System.out.println("8. Ver inventario");
            System.out.println("9. Tipo de cambio del BCCR");
            System.out.println("0. Salir");
            try {
                opcion = leerNumero("Opción: ");
                switch (opcion) {
                    case 1:
                        registrarCliente();
                        break;
                    case 2:
                        consultarCliente();
                        break;
                    case 3:
                        verClientes();
                        break;
                    case 4:
                        nuevoDocumento();
                        break;
                    case 5:
                        listarPorMonto();
                        break;
                    case 6:
                        buscarDocumento();
                        break;
                    case 7:
                        cierreDeCaja();
                        break;
                    case 8:
                        verInventario();
                        break;
                    case 9:
                        verTipoCambio();
                        break;
                    case 0:
                        break;
                    default:
                        System.out.println("Opción incorrecta.");
                }
            } catch (IllegalArgumentException | IllegalStateException e) {
                System.out.println(e.getMessage());
            }
        }
    }

    private void registrarCliente() {
        String cedula = leerTexto("Cédula: ");
        String nombre = leerTexto("Nombre: ");
        servicio.registrarCliente(cedula, nombre);
        System.out.println("Cliente registrado.");
    }

    private void consultarCliente() {
        Cliente cliente = servicio.consultarCliente(leerTexto("Cédula: "));
        System.out.println(cliente);
    }

    private void verClientes() {
        List<Cliente> clientes = servicio.listarClientes();
        if (clientes.isEmpty()) {
            System.out.println("No hay clientes registrados ni consultados.");
        }
        for (Cliente cliente : clientes) {
            System.out.println(cliente);
        }
    }

    private void nuevoDocumento() {
        TipoDocumento[] tipos = TipoDocumento.values();
        for (int i = 0; i < tipos.length; i++) {
            System.out.println((i + 1) + ". " + tipos[i].getDescripcion());
        }
        int indiceTipo = leerNumero("Tipo: ");
        if (indiceTipo < 1 || indiceTipo > tipos.length) {
            System.out.println("El tipo de documento no es válido.");
            return;
        }
        String cedula = leerTexto("Cédula del cliente: ");
        Documento documento = servicio.crearDocumento(tipos[indiceTipo - 1], cedula);
        System.out.println(documento + " para " + documento.getCliente());
        escogerMoneda(documento);

        while (true) {
            List<Producto> productos = servicio.listarProductos();
            mostrarProductos(productos);
            String opcion = leerTexto("Producto (número), D deshacer, E emitir, C cancelar: ").toUpperCase();
            try {
                if (opcion.equals("E")) {
                    servicio.emitir(documento);
                    mostrarDocumento(documento);
                    System.out.println("Emitido; se envía al Servidor Central en segundo plano.");
                    return;
                } else if (opcion.equals("C")) {
                    servicio.cancelar(documento);
                    System.out.println("Documento cancelado; el inventario quedó como estaba.");
                    return;
                } else if (opcion.equals("D")) {
                    System.out.println(servicio.deshacerUltimaLinea(documento)
                            ? "Se deshizo la última línea." : "No hay líneas para deshacer.");
                } else {
                    int indice = Integer.parseInt(opcion);
                    if (indice < 1 || indice > productos.size()) {
                        System.out.println("Producto incorrecto.");
                        continue;
                    }
                    int cantidad = leerNumero("Cantidad: ");
                    servicio.agregarProducto(documento, productos.get(indice - 1).getCodigo(), cantidad);
                    System.out.println("Producto agregado.");
                }
                mostrarLineas(documento);
            } catch (NumberFormatException e) {
                System.out.println("Opción incorrecta.");
            } catch (IllegalArgumentException | IllegalStateException e) {
                System.out.println(e.getMessage());
            }
        }
    }

    private void escogerMoneda(Documento documento) {
        if (!leerTexto("Moneda (1 colones, 2 dólares): ").equals("2")) {
            return;
        }
        try {
            TipoCambio cambio = tipoCambio.obtener();
            if (!cambio.getAviso().isEmpty()) {
                System.out.println("Aviso: " + cambio.getAviso());
            }
            documento.facturarEnDolares(cambio.getVenta());
            System.out.println("Se factura en dólares con " + cambio + ".");
        } catch (IllegalStateException e) {
            System.out.println(e.getMessage());
            System.out.println("El documento queda en colones.");
        }
    }

    private void verTipoCambio() {
        TipoCambio cambio = tipoCambio.obtener();
        if (!cambio.getAviso().isEmpty()) {
            System.out.println("Aviso: " + cambio.getAviso());
        }
        System.out.println("Tipo de cambio de venta: " + cambio);
    }

    private void listarPorMonto() {
        List<Documento> documentos = servicio.listarDelDiaPorMonto(true);
        if (documentos.isEmpty()) {
            System.out.println("No hay documentos emitidos.");
        }
        for (Documento documento : documentos) {
            System.out.printf("N.º %-4d %-20s %-35s CRC %12.2f  %-10s %s%n", documento.getNumero(),
                    documento.getTipo(), documento.getCliente().getNombre(), documento.calcularTotal(),
                    documento.getEstado().getDescripcion(), documento.getRespuestaCentral());
        }
    }

    private void buscarDocumento() {
        int numero = leerNumero("Número: ");
        Documento documento = servicio.buscarPorNumero(numero);
        if (documento == null) {
            System.out.println("No existe el documento N.º " + numero + ".");
            return;
        }
        mostrarDocumento(documento);
        System.out.println("Servidor Central: " + documento.getRespuestaCentral());
        System.out.println("Historial de estados:");
        for (RegistroEstado registro : documento.getHistorial()) {
            System.out.println("  " + registro);
        }
    }

    private void cierreDeCaja() {
        ResumenCierre resumen = servicio.cierreDeCaja();
        System.out.println("Cierre de caja del " + resumen.getFecha());
        for (Map.Entry<String, Integer> tipo : resumen.getCantidadPorTipo().entrySet()) {
            System.out.printf("  %-20s %3d documento(s)   CRC %12.2f%n", tipo.getKey(), tipo.getValue(),
                    resumen.getMontoPorTipo().get(tipo.getKey()));
        }
        System.out.printf("  Total del día (%d documentos): CRC %.2f%n",
                resumen.getCantidadDocumentos(), resumen.getTotal());
        System.out.println("  Las proformas se cuentan pero no suman: no mueven dinero.");
    }

    private void verInventario() {
        for (Producto producto : servicio.listarProductos()) {
            System.out.printf("%-8s %-28s CRC %10.2f   existencias %d%n", producto.getCodigo(),
                    producto.getNombre(), producto.getPrecio(), producto.getExistencias());
        }
    }

    private void mostrarProductos(List<Producto> productos) {
        for (int i = 0; i < productos.size(); i++) {
            Producto producto = productos.get(i);
            System.out.printf("%d. %-8s %-28s CRC %10.2f  (existencias %d)%n", i + 1, producto.getCodigo(),
                    producto.getNombre(), producto.getPrecio(), producto.getExistencias());
        }
    }

    private void mostrarLineas(Documento documento) {
        for (LineaDetalle detalle : documento.getDetalles()) {
            System.out.printf("   %s x %d = CRC %.2f%n", detalle.getProducto().getNombre(),
                    detalle.getCantidad(), detalle.calcularSubtotal());
        }
        System.out.printf("   Subtotal: CRC %.2f   Total: CRC %.2f%n",
                documento.calcularSubtotal(), documento.calcularTotal());
        if (documento.esEnDolares()) {
            System.out.printf("   Total en dólares: USD %.2f (tipo de cambio %.2f)%n",
                    documento.calcularTotalDolares(), documento.getTipoCambio());
        }
    }

    private void mostrarDocumento(Documento documento) {
        System.out.println("\n" + documento + "   [" + documento.getEstado().getDescripcion() + "]");
        System.out.println("Cliente: " + documento.getCliente());
        mostrarLineas(documento);
    }

    private String leerTexto(String mensaje) {
        System.out.print(mensaje);
        if (!entrada.hasNextLine()) {
            return "0";
        }
        return entrada.nextLine().trim();
    }

    private int leerNumero(String mensaje) {
        try {
            return Integer.parseInt(leerTexto(mensaje));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Ingrese un número entero.");
        }
    }
}
