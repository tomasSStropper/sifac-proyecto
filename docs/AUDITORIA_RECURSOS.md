# Auditoría de recursos · Entrega 2

Revisión de cada socket, flujo, archivo e hilo que abre SIFAC: dónde se abre, quién lo cierra y qué
pasa si algo falla a medio camino.

| Recurso | Dónde se abre | Cómo se cierra | Si falla |
|---|---|---|---|
| `ServerSocket` del Servidor Central | `ServidorCentral` (constructor) | `close()` desde el `try` del `main` y desde el gancho `cierre-central` al hacer Ctrl+C | `accept()` lanza `SocketException`, el ciclo termina y se imprime el resumen |
| `Socket` de cada caja en el Central | `ServidorCentral.atender()` | `try (Socket conexion = socket; ...)` en `AtencionCaja.run()`; además `ServidorCentral.close()` cierra las que sigan abiertas | `finally` saca el socket de `conectadas` y registra la desconexión |
| `BufferedReader` / `PrintWriter` en `AtencionCaja` | mismo `try` | cierre automático en orden inverso | se cierran aunque haya excepción |
| `Socket` de la caja hacia el Central | `CanalEnvioSocket.conectar()` (una conexión que se reutiliza) | `close()` manda `SALIR` y cierra; lo llama el `finally` de `ProcesadorEnvios.run()` | ante cualquier `IOException` se cierra y en el siguiente envío se vuelve a conectar |
| Socket nuevo que no completa el saludo | `CanalEnvioSocket.conectar()` | `nuevo.close()` en el `catch` antes de relanzar | no queda ninguna conexión a medio abrir |
| `Socket` hacia el Servidor de Padrón | `RepositorioClientesSocket.consultarPadron()` | `try (Socket socket = new Socket())` y otro `try` para los flujos | tiempo de espera de 5 s en `connect` y en `setSoTimeout` |
| Conexión HTTP al BCCR | `ProveedorTipoCambioBCCR` con `HttpClient` | `HttpClient` administra la conexión; cuerpo leído completo con `ofString()` | tiempo de espera de 8 s para conectar y para responder |
| Archivo `bccr.properties` | `Principal.crearProveedorBCCR()` | `try (InputStream lector = ...)` | si no existe se sigue sin token y el BCCR avisa |
| Archivo `tipo_cambio_cache.txt` | `ServicioTipoCambio.cargarCache()` / `guardarCache()` | `try` con recursos en lectura y escritura | un caché dañado se ignora con aviso |
| Hilo `procesador-envios` | `Principal.main()` | `cola.cerrar()` lo despierta, vacía lo pendiente y termina; `main` lo espera con `join()` | si el Central no responde, cada documento tiene 3 intentos y luego queda pendiente |
| Hilos `atiende-caja-N` | uno por caja en `ServidorCentral.atender()` | terminan al recibir `SALIR`, al cerrarse la conexión o al apagar el Central | su `finally` siempre se ejecuta |

## Cómo se comprobó

- `ServidorCentralTest.alCerrarElServidorSeCierranLasConexionesDeLasCajas`: después de apagar el
  Central, la caja recibe `IOException` y su canal queda desconectado.
- `ServidorCentralTest.siElCentralEstaApagadoElCanalAvisaConIOException` y
  `siElCentralNoEstaElDocumentoQuedaPendienteDespuesDeLosReintentos`.
- `RepositorioClientesSocketTest`: tiempo de espera vencido y servidor apagado.
- Ejecución manual: Ctrl+C en el Central imprime `documentos aceptados` y `rechazados`, señal de que
  el gancho de cierre corrió.

## Decisiones

- La caja mantiene una sola conexión abierta con el Central en lugar de abrir una por documento:
  así el Central atiende a cada caja con un hilo durante toda la jornada.
- Si la confirmación se pierde y la caja reenvía, el Central reconoce el documento por la sesión de
  la caja y su número local, y devuelve el mismo consecutivo sin descontar dos veces.
