# Buró — Reloj Nocturno AMOLED

**Buró** es una aplicación Android nativa en Kotlin y Jetpack Compose diseñada para las necesidades reales de David al usar un teléfono AMOLED en horizontal como reloj nocturno de cabecera mientras carga, junto con el control directo Bluetooth Low Energy (BLE) de su tira LED (`BJ_LED_M`).

Su flujo se inspiró en el funcionamiento de Nightstand para construir desde cero un producto propio y práctico adaptado a sus necesidades diarias —no como una app recreativa y no iniciada como Nightstand—, y cualquier persona es bienvenida a usarla, adaptarla o modificarla según lo que necesite.

**Versión actual: 0.1.24**

## Qué hace hoy (v0.1.24)

- **Reloj personalizable y cielo dinámico:** Cielo vivo en la pantalla de reloj, con fondo vivo según la hora del día, fecha legible y reloj configurable en tipografía, grosor, tamaño, color, etiqueta personalizada, fecha, próxima alarma, clima mini y batería.
- **Mini Alma:** Se precarga desde la apertura de la app y el GIF solo se muestra si todavía no está lista.
- **Modo Duo:** Hora grande a la izquierda y tarjetas verticales deslizables a la derecha para Clima, Tira LED, Música y Alma.
- **Píldora Alma:** Compañera animada con 22 estados y 5 niveles de atención (de presencia tranquila a aviso importante), que puede tomar la pantalla completa al tocarla. Integra Google Gemini para responder preguntas de voz y texto, con una personalidad cálida y clara.
- **Música y YouTube Music:** Reproductor nativo de YouTube Music dentro de la app (login con cookies y credenciales SAPISID), control de sesiones multimedia del sistema y cola de reproducción en el reproductor, con un botón que reemplaza la carátula para verla. En **Ajustes → Música** hay además una sonda de exploración MediaBrowser.
- **Protección AMOLED:** Anti-quemadura con movimiento de 1-2 px cada minuto, siempre, además de malla antipíxel, parpadeo RGB, atenuación nocturna programable y brillo controlado.
- **Tira LED Bluetooth:** Control BLE directo de la tira `BJ_LED_M` (encendido, brillo, color y efectos), con apagado automático de la tira cuando la app se cierra.
- **Activación automática:** Inicia sola al conectar el cargador, tanto con el teléfono bloqueado como también desbloqueado, y se queda en segundo plano al cerrar. El modo buró se fuerza en horizontal, con los menús adaptados a esa orientación.

## En camino / pendiente

- **Analizador de luces en modo música:** Sigue pendiente, sin cambios en esta versión.
- **Modo linterna:** Fichado para la versión 0.1.25.
- **Avisos de Alma:** Recordatorios por voz/texto con alertas visuales en pantalla y en la tira LED.
- **Más temas de cielo:** Amaneceres, atardeceres y noches estrelladas animadas.

## Actualizaciones dentro de la app

Al abrirse, Buró consulta el archivo `version.json` de este repositorio y, si hay una versión nueva, ofrece descargarla e instalarla sin salir de la app.

Ejemplo de formato de `version.json` (con valores de ejemplo):

```json
{
  "versionCode": 8,
  "versionName": "0.1.7",
  "apkUrl": "https://github.com/daur2221-hub/reloj-buro/releases/download/v0.1.7/buru-v0.1.7.apk",
  "notes": "Mejoras y correcciones."
}
```

## Cómo compilar

1. Abre el proyecto en Android Studio (o compila con Gradle: `./gradlew assembleDebug`).
2. Instala el APK generado en un teléfono Android.
3. Concede los permisos que pida la app (notificaciones, Bluetooth y, si quieres, acceso a notificaciones para el control de música).
4. Para usar Alma, configura tu clave de la API de Gemini en los ajustes de la app.

## Privacidad

- Tus credenciales de YouTube Music y tu clave de Gemini se guardan solo en tu dispositivo.
- La app no envía datos a servidores propios: solo se comunica con los servicios que tú conectes (YouTube Music y Gemini).

## Créditos

Vibe codeado con amor por **David**, **Alma** y **Google AI Studio**.

## Licencia

MIT. Úsala, modifícala y compártela como quieras.
