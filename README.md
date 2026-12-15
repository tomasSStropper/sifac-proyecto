# SIFAC - Entrega 2

Proyecto programado de Programación III, ULatina.
Carlos Tomás Tropper Azofeifa.

El código de la Entrega 2 lo generó Claude (IA) a partir de mis indicaciones.

SIFAC es un sistema para facturar en una ferretería. El cajero busca al cliente por cédula, arma la
factura y al final del día saca el cierre de caja. En la primera entrega todo corría en un solo
programa. Ahora son tres que se hablan por sockets: el Servidor de Padrón, el Servidor Central y las cajas.

## Cómo levantarlo

Se ocupa JDK 17 o más nuevo, y NetBeans o Maven. El orden importa, y cada programa va en su propia terminal.

1. El Servidor de Padrón, que busca los nombres por cédula:

   ```
   mvn compile exec:java -Dexec.mainClass=sifac.padron.servidor.ServidorConcurrente
   ```

2. El Servidor Central, que lleva el consecutivo y el inventario:

   ```
   mvn compile exec:java -Dexec.mainClass=sifac.central.servidor.ServidorCentral
   ```

3. Las cajas, una por terminal y cada una con su nombre:

   ```
   mvn compile exec:java -Dexec.args="caja-1"
   mvn compile exec:java -Dexec.args="caja-2"
   ```

En NetBeans es lo mismo: clic derecho a cada clase y Run File. La clase de la caja es `sifac.caja.ui.Principal`.

Para facturar en dólares hace falta un token del Banco Central. Se copia `bccr.properties.ejemplo` con
el nombre `bccr.properties` y se pega ahí el token. Ese archivo no se sube al repositorio.

Las pruebas se corren con `mvn test` y son 77.

## Para probarlo

La cédula `104560789` sirve para cualquier factura. El padrón que viene es inventado, ninguna persona es real.

Una factura de contado con 10 tubos tiene que dar 10735.00, con el 5 % de descuento y el 13 % de impuesto.

El martillo tiene solo 2 unidades a propósito. Si dos cajas venden los 2 al mismo tiempo, el Central
acepta la primera que llega y rechaza la otra.

## Si algo se cae

La idea es que la caja siga trabajando y avise qué pasó.

- Sin Padrón, se puede registrar al cliente a mano.
- Sin Central, la caja intenta enviar tres veces y deja el documento pendiente.
- Sin Banco Central, usa el último tipo de cambio guardado. Si nunca hubo uno, factura en colones.

## Cómo está organizado

El código está separado en entidades, estructuras, datos y lógica, dentro de `comun`. La caja, el Central
y el Padrón tienen cada uno su carpeta. La lógica solo conoce interfaces, por eso se pudo conectar el
Padrón y el Banco Central sin cambiar `ServicioFacturacion`.

En `docs` está la evidencia de la condición de carrera, la auditoría de recursos y la lista de requisitos
con sus pruebas.

## Lo que le falta

- Todo vive en memoria. Si se cierra el Central, se pierden el consecutivo y el inventario.
- La caja descuenta antes de que el Central confirme. Si el Central rechaza, hay que resolverlo a mano.
- Un documento que quedó pendiente no se vuelve a enviar solo cuando el Central regresa.
- La nota de crédito no revisa contra qué factura se hace.
