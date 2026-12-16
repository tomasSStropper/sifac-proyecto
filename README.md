# SIFAC - Entrega 2

Proyecto programado de Programación III, ULatina.
Carlos Tomás Tropper Azofeifa.

SIFAC es un sistema para facturar en una ferretería. Son tres programas que se hablan entre sí:
el Servidor de Padrón, el Servidor Central y la caja.

## Cómo levantarlo

Se ocupa Java 17 o más nuevo, y NetBeans o Maven. Cada programa va en su propia terminal.

Primero el Servidor de Padrón:

    mvn compile exec:java -Dexec.mainClass=sifac.padron.servidor.ServidorConcurrente

Después el Servidor Central:

    mvn compile exec:java -Dexec.mainClass=sifac.central.servidor.ServidorCentral

Y de último la caja. Se pueden abrir varias, cada una con su nombre:

    mvn compile exec:java -Dexec.args="caja-1"

En NetBeans se abre cada clase con clic derecho y Run File. La de la caja es `sifac.caja.ui.Principal`.

## Para probarlo

El padrón que viene es de prueba. Se puede facturar con la cédula `104560789`.
Las pruebas se corren con `mvn test`.

Para facturar en dólares se copia `bccr.properties.ejemplo` con el nombre `bccr.properties` y se pega
ahí un token del Banco Central. Sin token, se factura en colones.

## Si algo se cae

La caja sigue trabajando y avisa. Sin Padrón, el cliente se registra a mano. Sin Central, el documento
queda pendiente. Sin Banco Central, se usa el último tipo de cambio guardado.

## Limitaciones

Todo vive en memoria, entonces al cerrar el Central se pierden el consecutivo y el inventario.
Los documentos pendientes no se reenvían solos cuando el Central vuelve.

La evidencia y la matriz de requisitos están en `docs`.
