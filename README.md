# Buró — Reloj Nocturno AMOLED

**Buró** es una aplicación Android nativa en Kotlin y Jetpack Compose diseñada para las necesidades reales de David al usar un teléfono AMOLED en horizontal como reloj nocturno de cabecera mientras carga, junto con el control directo Bluetooth Low Energy (BLE) de su tira LED (`BJ_LED_M`).

Su flujo se inspiró en el funcionamiento de Nightstand para construir desde cero un producto propio y práctico adaptado a sus necesidades diarias —inspirada en el funcionamiento de Nightstand, no iniciada como Nightstand—, y cualquier persona es bienvenida a usarla, adaptarla o modificarla según lo que necesite.

**Versión actual: 0.1.24**

## Qué hace hoy (v0.1.24)

- **Reloj personalizable y cielo dinámico:** Cielo vivo en la pantalla de reloj, con fondo vivo según la hora del día, fecha legible y reloj configurable en tipografía, grosor, tamaño, color, etiqueta personalizada, fecha, próxima alarma, clima mini y batería.
- **Mini Alma:** Se precarga desde la apertura de la app y el GIF solo se muestra si todavía no está lista.
- **Píldora superior:** Botones de linterna, temporizador, luz nocturna (con temporizador y color) y tira LED (encendido, color, brillo y escenas).
- **Música del sistema:** Detecta cualquier app que reproduzca audio, con carátula, anterior / play-pausa / siguiente y volumen por Bluetooth, además de la cola de reproducción en el reproductor, con un botón que reemplaza la carátula para verla. En **Ajustes → Música** hay además una sonda de exploración MediaBrowser.
- **Modo noche rojo:** Tiñe toda la pantalla de rojo para no deslumbrar de noche.
- **Protección AMOLED:** Anti-quemadura con movimiento de 1-2 px cada minuto, siempre, además de malla antipíxel, parpadeo RGB, atenuación nocturna programable y brillo controlado.
- **Tira LED Bluetooth:** Control BLE directo de la tira `BJ_LED_M` con escenas por temperatura de color (Cálido, Neutro, Frío, Blanco puro y Día) y modo música rítmico (la luz sigue la música del teléfono).
- **Activación automática:** Inicia sola al conectar el cargador, tanto con el teléfono bloqueado como también desbloqueado, y se queda en segundo plano al cerrar. El modo buró se fuerza en horizontal, con los menús adaptados a esa orientación.

## En camino / pendiente

- **Analizador de luces en modo música:** Sigue pendiente, sin cambios en esta versión.
- **Modo linterna:** Fichado para la versión 0.1.25.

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
