# SIFAC - Entrega 2

Proyecto programado de Programación III , ULatina.
Carlos Tomás Tropper Azofeifa.

El código de la Entrega 2 lo generó Claude (IA) a partir de mis indicaciones.

SIFAC es un sistema para facturar en una ferretería: el cajero busca al cliente por su cédula, arma
la factura, el sistema controla cuánto queda de cada producto y al final del día saca el cierre de caja.
En esta segunda entrega el sistema son tres programas que se hablan por sockets: el Servidor de Padrón,
el Servidor Central y una o varias cajas.

## Qué se necesita

- JDK 17 o más nuevo
- NetBeans o Maven
- Internet la primera vez, para que Maven baje JUnit
- Para facturar en dólares: token del BCCR en `bccr.properties`, se genera en «Mi perfil» del sitio de indicadores
  (hay un ejemplo en `bccr.properties.ejemplo`; el archivo real no se sube al repositorio)

## Orden de arranque

Los tres componentes se levantan en este orden, cada uno en su propia terminal (o con Run File en NetBeans):

1. **Servidor de Padrón** (puerto 5051): `sifac.padron.servidor.ServidorConcurrente`
   ```
   mvn compile exec:java -Dexec.mainClass=sifac.padron.servidor.ServidorConcurrente
   ```
2. **Servidor Central** (puerto 5060): `sifac.central.servidor.ServidorCentral`
   ```
   mvn compile exec:java -Dexec.mainClass=sifac.central.servidor.ServidorCentral
   ```
3. **Cajas**: `sifac.caja.ui.Principal`, una por terminal, cada una con su nombre
   ```
   mvn compile exec:java -Dexec.args="caja-1"
   mvn compile exec:java -Dexec.args="caja-2"
   ```
   El segundo argumento opcional es la dirección del Central si está en otra máquina
   (`-Dexec.args="caja-2 192.168.0.20"`).

Si el Padrón no está levantado, la caja avisa y se puede registrar al cliente a mano (opción 1). Si el Central no está, la caja
sigue facturando, reintenta el envío tres veces y deja el documento como pendiente.

Pruebas: `mvn test` (77 pruebas). La demo de la condición de carrera sigue en
`src/demos/DemoCarreraInventario.java`.

## Datos

- Clientes: se buscan por cédula en `PADRON_SINTETICO.txt` (3000 personas inventadas, ninguna es real).
  Para probar uso `104560789`, que también se puede escribir con guiones.
- Productos: están en memoria en `RepositorioProductosMemoria`. El martillo (`MAR-16`) tiene solo
  2 unidades a propósito, para probar el rechazo por existencias.
- El padrón real no se sube al repositorio, está en el `.gitignore`.

## Qué debería pasar

- Factura de contado con 10 tubos: 10735.00 (5 % de descuento y 13 % de impuesto).
- La misma de crédito: 11526.00. Nota de crédito: -11300.00 (subtotal más impuesto, sin descuento). Proforma: 11300.00.
- Al emitir, el documento queda "Emitido" y el hilo `procesador-envios` lo manda al Central. Cuando el
  Central confirma, pasa a "Procesado" y guarda el consecutivo central. En la opción 6 se ve con qué
  consecutivo lo aceptó el Central.
- Cada caja se atiende en su propio hilo del Central (`atiende-caja-1`, `atiende-caja-2`...).
- Inventario central: si dos cajas venden los 2 martillos, el Central acepta la primera y rechaza la
  segunda; ese documento queda "Emitido" con el motivo del rechazo.
- Dólares: al crear el documento se escoge la moneda. Con dólares se consulta el BCCR (indicador 318,
  venta). El valor se guarda 30 minutos en memoria y en `tipo_cambio_cache.txt`. Si el BCCR no
  responde se usa el último valor con un aviso; si nunca se obtuvo uno, se avisa y el documento queda
  en colones.
- El cierre de caja muestra la proforma, pero no la suma, porque una proforma no es dinero.

## Cómo está organizado

```
sifac
├── comun
│   ├── entidades     Documento y sus 4 tipos, Producto, Cliente, estados
│   ├── estructuras   lista enlazada, pila y cola hechas por mí
│   ├── datos         repositorios, canal por socket al Central y proveedor del BCCR
│   └── logica        ServicioFacturacion, cola de envío, procesador, protocolo y tipo de cambio
├── caja.ui           el menú de consola
├── central
│   ├── logica        RegistroCentral: consecutivo e inventario compartidos
│   └── servidor      ServidorCentral y AtencionCaja (un hilo por caja)
└── padron            el servidor de padrón de los laboratorios
```

La interfaz solo habla con la lógica, y la lógica solo conoce las interfaces de los repositorios.
El único lugar donde se escogen las clases concretas es el `main` de `Principal`.

Dónde está cada cosa que pide el enunciado:

- Deshacer: la pila en `ServicioFacturacion.deshacerUltimaLinea`.
- Historial: lista enlazada dentro de `Documento`.
- Cola de envío y productor/consumidor: `ColaEnvio` (con `wait` y `notifyAll`) y `ProcesadorEnvios`.
- Inventario sincronizado: `Producto.descontar` en la caja y `RegistroCentral.registrar` en el Central.
- Padrón por socket: `RepositorioClientesSocket`, una clase nueva y una línea en `Principal`.
- Servidor Central: `ServidorCentral` + `AtencionCaja`, protocolo en `MensajeDocumento`.
- Envío con confirmación: `ProcesadorEnvios` usa la interfaz `CanalEnvio` (`CanalEnvioSocket`).
- Tipo de cambio: `ServicioTipoCambio` con caché y `ProveedorTipoCambioBCCR`.
- Orden por monto y búsqueda binaria: `RepositorioDocumentosMemoria`.
- Sin `if` ni `switch` por tipo de documento: cada tipo calcula su total y el enum `TipoDocumento` sabe crear cada uno.

La evidencia de la condición de carrera está en `docs/evidencia`, la lista de requisitos con sus
pruebas en `docs/MATRIZ_COMPROBACIONES.md` y la revisión de sockets y flujos en
`docs/AUDITORIA_RECURSOS.md`.

## Protocolo con el Servidor Central

Texto, una línea por mensaje:

```
caja    -> HOLA|caja-1|<sesión>
central -> BIENVENIDA|caja-1
caja    -> DOC|<número local>|<tipo>|<signo inventario>|<cédula>|<total>|<tipo de cambio>|PVC-050:10;CLA-2:3
central -> OK|<consecutivo>        o        RECHAZADO|<motivo>
caja    -> SALIR
```

El signo de inventario lo da cada documento (`signoInventario()`), así que el Central tampoco necesita
preguntar por el tipo. La sesión es un identificador que la caja genera al arrancar; si reenvía un
documento porque no le llegó la confirmación, el Central devuelve el mismo consecutivo sin descontar dos veces.

## Limitaciones que noté

- Todo vive en memoria; al cerrar el Central se pierden el consecutivo y su inventario.
- La caja descuenta primero su inventario local y el Central decide después. Si el Central rechaza, la
  caja ya vendió: el documento queda "Emitido" con el motivo y hay que resolverlo a mano.
- Un documento que no se pudo enviar tras tres intentos queda pendiente; todavía no se reintenta solo
  cuando el Central vuelve.
- El número que ve el cajero es el local; el consecutivo oficial es el que asigna el Central.
- La nota de crédito devuelve inventario sin revisar contra qué factura se hace.
- Las pruebas de hilos encuentran el error con mucha probabilidad pero no con certeza.
