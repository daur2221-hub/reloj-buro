# Buró — Reloj Nocturno AMOLED

**Buró** es una aplicación Android nativa en Kotlin y Jetpack Compose diseñada para las necesidades reales de David al usar un teléfono AMOLED en horizontal como reloj nocturno de cabecera mientras carga, junto con el control directo Bluetooth Low Energy (BLE) de su tira LED (`BJ_LED_M`).

Su flujo se inspiró en el funcionamiento de Nightstand para construir desde cero un producto propio y práctico adaptado a sus necesidades diarias —inspirada en el funcionamiento de Nightstand—, y cualquier persona es bienvenida a usarla, adaptarla o modificarla según lo que necesite.

**Versión actual: 0.1.27**

## Qué hace hoy (v0.1.27)

- **Reloj personalizable y cielo dinámico:** Cielo vivo en la pantalla de reloj, con fondo vivo según la hora del día, fecha legible y reloj configurable en tipografía, grosor, tamaño, color, etiqueta personalizada, fecha, próxima alarma, clima mini y batería.
- **Mini Alma:** Se precarga desde la apertura de la app y mantiene el GIF ya decodificado cubriendo el arranque inicial embebido del archivo `.riv` (`RiveCLIBootUp`) para evitar ver el logo de Rive; además el pager mantiene viva a Duo para regresar sin espera ni reinicio.
- **Linterna y píldora superior:** Botón de linterna integrado (flash de cámara + blanco en tira LED con restauración del estado previo y auto-apagado de seguridad a los 5 minutos), además de temporizador, luz nocturna y control LED.
- **Música del sistema, historial visual honesto y Duo sencillo:** Detecta el reproductor activo con carátula, anterior / play-pausa / siguiente, volumen y swipe horizontal reservado exclusivamente para cambiar de pantalla. En **Duo**, el reproductor es sencillo y **sin cola**. En la **pantalla completa de música** quedan la cola (reemplazando carátula), letra/EQ y la rejilla automática de historial visual con carátulas (aclarando con honestidad que YouTube Music ignora `playFromSearch`, por lo que tocar una portada abre el reproductor activo en lugar de fingir reproducción directa).
- **Ajustes ordenados y aviso de permiso tras actualizar:** Todas las pestañas principales y la sección de versión/OTA están visibles al entrar; solo las herramientas técnicas (QA de Mini Alma, diagnóstico en vivo, sonda MediaBrowser, prueba visible anti-quemadura, diagnóstico BLE y registros) quedan dentro de **Avanzado → Herramientas técnicas** colapsado. Si Android 14+ revoca **Pantalla completa sobre bloqueo (`fullScreenIntent`)** al actualizar el APK fuera de la tienda, la app lo detecta al abrir y muestra un aviso claro con botón directo al ajuste.
- **Modo noche rojo:** Tiñe toda la pantalla de rojo para no deslumbrar de noche.
- **Protección AMOLED:** Anti-quemadura con movimiento de 1-2 px cada minuto, siempre, además de malla antipíxel, parpadeo RGB, atenuación nocturna programable y brillo controlado.
- **Tira LED Bluetooth:** Control BLE directo de la tira `BJ_LED_M` con escenas por temperatura de color (Cálido, Neutro, Frío, Blanco puro y Día) y modo música rítmico (la luz sigue la música del teléfono).
- **Activación automática y sensores:** Inicia sola al conectar el cargador en horizontal, tanto bloqueado como desbloqueado. Mantiene el acelerómetro leyendo en segundo plano mientras carga (`SENSOR_DELAY_NORMAL` ~200 ms, reposo ≥ 2.4 s con ΔL1 ≤ 1.35 m/s² + 4 lecturas de confirmación) sin borrar la postura al abrir Diagnóstico, rearmando al salir de Ajustes y mostrando la condición exacta que frena la apertura. El modo buró se fuerza en horizontal, con los menús adaptados a esa orientación.

## En camino / pendiente

- **Analizador de luces en modo música:** Sigue pendiente, sin cambios en esta versión.
- **Exploración y reproducción externa en YouTube Music:** MediaBrowser fue rechazado (`onConnectionFailed`) y `playFromSearch` es ignorado por YouTube Music; se conserva la sonda solo como diagnóstico técnico y la rejilla funciona como historial visual honesto.

## Requisitos

- JDK 17
- Android SDK (compileSdk 36, minSdk 26)

## Compilar

```bash
./gradlew assembleDebug
```

## Actualizaciones automáticas (OTA)

La app puede buscar actualizaciones en este repositorio: consulta el archivo `version.json` de la raíz de la rama `main`, compara el `versionCode` con el de la app instalada y, si hay una versión nueva, descarga el APK desde la URL indicada y abre el instalador del sistema (pide una sola vez el permiso de instalar apps desconocidas). Si no hay conexión o el JSON no existe, no pasa nada: la app sigue funcionando normal.

Formato de `version.json` (con valores de ejemplo):

```json
{
  "versionCode": 8,
  "versionName": "0.1.7",
  "apkUrl": "https://github.com/daur2221-hub/reloj-buro/releases/download/v0.1.7/buru-v0.1.7.apk",
  "notes": "Mejoras y correcciones."
}
```

## Créditos y licencia

App vibe codeada, hecha con amor por **David**, **Alma** y **Google AI Studio**.

MIT. Úsala, modifícala y compártela como quieras.
