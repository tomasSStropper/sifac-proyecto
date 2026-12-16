# Matriz de comprobaciones · Entregas 1 y 2

Cada requisito, dónde está implementado y cómo se comprueba. Resultado obtenido con `mvn test`
(77 pruebas, 0 fallos) y con las ejecuciones descritas en el README.

## Requisitos funcionales

| # | Requisito | Implementación | Comprobación | Resultado |
|---|---|---|---|---|
| 1 | Emitir los cuatro tipos con su cálculo | `FacturaContado`, `FacturaCredito`, `NotaCredito`, `Proforma` · `calcularTotal()`; `TipoDocumento.crear()` | `DocumentosTest`: 10.735 / 11.526 / −11.300 / 11.300; `ServicioFacturacionTest.emiteLosCuatroTiposDeDocumento` | ✔ |
| 2 | Agregar líneas: cantidad > 0 y producto existente | `ServicioFacturacion.agregarProducto()`, `LineaDetalle` | `cantidadCeroSeRechaza`, `productoInexistenteSeRechaza`, `lineaConCantidadCeroSeRechaza` | ✔ |
| 3 | Consultar cliente por cédula contra la capa de datos | `RepositorioClientes` → `RepositorioClientesPadron` / `RepositorioClientesMemoria` | `RepositoriosTest.consultaClientePorCedulaEnElPadron`, `cedulaInexistenteDevuelveNull`, `clienteNoRegistradoSeRechaza` | ✔ |
| 4 | Descontar inventario y rechazar si no alcanza | `Producto.descontar()` (synchronized), `ExistenciasInsuficientesException` | `agregarLineaDescuentaInventario`, `existenciasInsuficientesSeRechazanSinTocarElInventario`, `elInventarioNoSeVuelveNegativo` | ✔ |
| 5 | Deshacer la última línea | `Pila<LineaDetalle>` en `ServicioFacturacion.deshacerUltimaLinea()` | `deshacerQuitaLaUltimaLineaYDevuelveElInventario`, `deshacerSinLineasDevuelveFalse` | ✔ |
| 6 | Historial de estados y su consulta | `ListaEnlazada<RegistroEstado>` en `Documento`; menú opción 6 | `elHistorialEmpiezaAbiertoYAvanzaEnOrden`, `saltarseUnEstadoSeRechaza`, `emitirCambiaElEstadoYEncola` | ✔ |
| 7 | Encolar emitidos y vaciar la cola en segundo plano | `ColaEnvio` + `ProcesadorEnvios` (hilo `procesador-envios`) | `elProcesadorConsumeTodosLosEmitidosEnOrdenYEnOtroHilo` | ✔ |
| 8 | Cierre de caja del día | `ServicioFacturacion.cierreDeCaja()` → `ResumenCierre` | `cierreDeCajaSumaElDiaYNoCuentaDineroDeProformas` | ✔ |
| 9 | Listar del día por monto y buscar por número | `listarDelDiaPorMonto()` (`Collections.sort` + `Comparator`); `buscarPorNumero()` (`Collections.binarySearch`) | `listarPorMontoOrdenaDeMayorAMenor`, `buscarPorNumeroEncuentraElEmitidoYNoInventaOtros` | ✔ |

## Requisitos técnicos

| Requisito | Implementación | Comprobación | Resultado |
|---|---|---|---|
| Clase abstracta y polimorfismo sin condicionales por tipo | `Documento` abstracta; `calcularTotal`, `montoParaCaja`, `signoInventario`, `getTipo`; `TipoDocumento` | Ningún `switch`, `instanceof` ni `getClass()` por tipo en `comun` ni `caja` | ✔ |
| Capas y regla de dependencia | `entidades`, `estructuras`, `datos`, `logica`, `caja.ui` | `entidades` no importa capas superiores; la lógica usa solo interfaces de datos | ✔ |
| Repositorios como interfaces | `RepositorioClientes`, `RepositorioProductos`, `RepositorioDocumentos` | Implementaciones en memoria y contra archivo (padrón) | ✔ |
| JUnit con casos de rechazo | 11 clases de prueba, 77 casos | `mvn test` | ✔ 77/77 |
| Lista enlazada propia para el historial | `ListaEnlazada<RegistroEstado>` | `EstructurasTest.listaEliminaCabezaYUltimoSinPerderLaCadena` | ✔ |
| Pila propia para deshacer | `Pila<LineaDetalle>` | `pilaDevuelveEnOrdenInverso`, `pilaVaciaDevuelveNull` | ✔ |
| Cola propia de pendientes de envío | `Cola<Documento>` dentro de `ColaEnvio` | `colaRespetaElOrdenDeLlegada`, `colaFuncionaDespuesDeVaciarse` | ✔ |
| Colecciones de la API con ordenamiento y búsqueda binaria | `RepositorioDocumentosMemoria`: `Collections.sort`, `Comparator`, `Collections.binarySearch` | Pruebas del punto 9 | ✔ |
| Hilo que procesa la cola mientras la caja opera | `ProcesadorEnvios` en el hilo `procesador-envios` | Historial: Emitido en `main`, Procesado en `procesador-envios` | ✔ |
| Inventario sincronizado con evidencia | `Producto.descontar()` synchronized | `docs/evidencia/*.txt`, `inventarioSincronizadoNoVendeDeMas` (30 rondas) | ✔ |
| Productor-consumidor sobre la cola compartida | `ColaEnvio`: `wait()` / `notifyAll()` | `elConsumidorEsperaSinGastarCpuYDespiertaAlEncolar` (estado WAITING) | ✔ |

## Comprobación de que la prueba de concurrencia detecta el error

Se quitó `synchronized` de `Producto.descontar()` y se corrió la prueba 5 veces: falló las 5


# Entrega 2

| # | Requisito | Implementación | Comprobación | Resultado |
|---|---|---|---|---|
| 10 | Corrección de la nota de crédito | `NotaCredito.calcularTotal()` = −(subtotal + impuesto) | `DocumentosTest`: −11.300 para subtotal 10.000 | ✔ |
| 11 | Clientes contra el Servidor de Padrón por socket, sin tocar la lógica | `RepositorioClientesSocket` (clase nueva) y una línea en `Principal` | `RepositorioClientesSocketTest` (7 casos: consulta, caché, no existe, tiempo de espera, servidor apagado, registro a mano con el Padrón apagado, cédula que ya existe) | ✔ |
| 12 | Servidor Central con un hilo por caja | `ServidorCentral.atender()` crea un hilo `AtencionCaja` por conexión | `tresCajasALaVezSeAtiendenCadaUnaEnSuHiloSinRepetirConsecutivo`; bitácora con `atiende-caja-N` | ✔ |
| 13 | Consecutivo asignado por el Central sin repetidos | `RegistroCentral.registrar()` synchronized | `variasCajasALaVezNoRepitenConsecutivoNiVendenDeMas` (8 hilos × 20 rondas) | ✔ |
| 14 | Inventario central consistente y atómico por documento | Se valida todo el documento antes de descontar | `siUnaLineaNoAlcanzaNoSeTocaNingunProductoNiSeGastaConsecutivo`, `laNotaDeCreditoDevuelveInventarioYLaProformaNoLoToca` | ✔ |
| 15 | La caja envía los emitidos y recibe confirmación | `ProcesadorEnvios` + `CanalEnvioSocket`; `Documento.confirmarEnCentral()` | `laCajaEnviaElDocumentoYRecibeElConsecutivo`, `elProcesadorMarcaProcesadoSoloCuandoElCentralConfirma` | ✔ |
| 16 | Central caído o rechazo: aviso sin perder el documento | 3 reintentos; queda "Emitido" con el motivo | `siElCentralNoEstaElDocumentoQuedaPendienteDespuesDeLosReintentos`, `elCentralRechazaSiNoAlcanzaElInventarioYLaConexionSigueViva` | ✔ |
| 17 | Reenvío sin duplicar | Clave sesión + número local en `RegistroCentral` | `unReenvioDelMismoDocumentoNoSeCuentaDosVeces`, `siLaCajaReenviaPorqueNoLeLlegoLaConfirmacionElCentralNoDuplica` | ✔ |
| 18 | Protocolo validado | `MensajeDocumento.codificar/interpretar`; saludo `HOLA` obligatorio | `MensajeDocumentoTest` (3), `unaConexionQueNoSeIdentificaSeCierraSinRegistrarNada` | ✔ |
| 19 | Tipo de cambio del BCCR para facturar en dólares | `ProveedorTipoCambioBCCR` (indicador 318), `Documento.facturarEnDolares()` | `leeElValorDeLaRespuestaJsonDelBCCR`, `laFacturaEnDolaresConvierteElTotalConElTipoDeCambio` | ✔ |
| 20 | Caché del último valor y aviso si el BCCR no responde | `ServicioTipoCambio` (30 min en memoria + `tipo_cambio_cache.txt`) | `consultaAlBCCRYDentroDeLaVigenciaUsaElCache`, `siElBCCRNoRespondeUsaElUltimoValorYAvisa`, `siElBCCRNoRespondeYNoHayCacheSeAvisaAlUsuario`, `elCacheSobreviveAUnReinicioDeLaCaja` | ✔ |
| 21 | Cierre correcto de sockets y flujos | try con recursos, `AutoCloseable`, gancho de cierre | `alCerrarElServidorSeCierranLasConexionesDeLasCajas`; `docs/AUDITORIA_RECURSOS.md` | ✔ |

## Ensayo de integración con los tres componentes

Padrón, Central y dos cajas levantados a la vez:

- `caja-1` emitió una factura de contado (10 tubos) y una nota de crédito; el Central las aceptó con
  los consecutivos 2 y 3. `caja-2` vendió 2 martillos y recibió el consecutivo 1.
- `caja-3` intentó vender 2 martillos más; el Central respondió "Existencias insuficientes de MAR-16:
  hay 0 y se pidieron 2" y la caja lo reportó como rechazado.
- Con el Central apagado, la caja hizo los 3 intentos, avisó y al salir listó el documento pendiente.
- Ctrl+C en el Central imprimió "documentos aceptados: 3, rechazados: 1".
- Sin `bccr.properties`, escoger dólares avisa que falta el token y deja el documento en colones.
