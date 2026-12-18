# Buró — Reloj Nocturno AMOLED

**Buró** es una aplicación Android nativa en Kotlin y Jetpack Compose diseñada para las necesidades reales de David al usar un teléfono AMOLED en horizontal como reloj nocturno de cabecera mientras carga, junto con el control directo Bluetooth Low Energy (BLE) de su tira LED (`BJ_LED_M`).

Su flujo se inspiró en Nightstand para construir desde cero un producto propio y práctico adaptado a sus necesidades diarias —no como una app recreativa—, y cualquier persona es bienvenida a usarla, adaptarla o modificarla según lo que necesite.

## Qué hace hoy (v0.1.7)

- **Reloj personalizable y cielo dinámico:** Fondo vivo según la hora del día y reloj configurable en tipografía, grosor, tamaño, color, etiqueta personalizada, fecha, próxima alarma, clima mini y batería.
- **Modo Duo:** Hora grande a la izquierda y tarjetas verticales deslizables a la derecha para Clima, Música, Alarma, Luces LED, Dormir y Temporizador general.
- **Píldora superior sin solapes y controles rápidos:** Franja superior dedicada que nunca se encima con las tarjetas ni botones; muestra el temporizador activo, la música real o la carga, y al tocar la píldora de música abre los controles básicos (atrás, reproducir/pausar y siguiente).
- **Música del sistema y letras sin recortes:** Lee la sesión multimedia (`MediaSessionManager`), extrae acentos de la carátula, ajusta el volumen multimedia del sistema y muestra letras sincronizadas mediante LRCLIB estilo historia con ajuste automático de altura para que no se corten abajo.
- **Protección AMOLED y modo noche rojo:** Desplazamiento sutil de píxeles por minuto, malla ajedrez anti-quemadura tras inactividad configurable (3, 5 o 10 min) en cualquier modo y filtro rojo nocturno automático según el sensor de luz ambiental.
- **Tira LED BLE (`BJ_LED_M` / `0000EE01`):** Envío continuo sin espera (`WRITE_NR`), calibración gamma/RGB, rueda de color flotante, efectos suaves (respiración, degradado, arcoíris, atardecer/amanecer graduales y ciclo alternado) y modo Cine tenue (rojo o ámbar de 10% a 20%).
- **Modo música rítmico tipo juego musical:** Captura real con preferencia por `Visualizer(0)` y ruta automática por micrófono (`AudioRecord`), separando sub-graves y golpes rítmicos de la voz o ruido ambiente, con transiciones de color armónicas al beat en estilo **Tranquilo** y **Fiesta**.
- **Activación automática:** Servicio en primer plano y `DreamService` que abren directo en modo buró al conectarse el cargador en horizontal (con pantalla bloqueada o desbloqueada) y cierran al desconectarlo.

## Requisitos y compilación

- **Android Studio** o línea de comandos con **JDK 17** y Android SDK (`compileSdk 36`, `minSdk 24`).
- No requiere llaves privadas ni secretos para compilar o ejecutar las funciones principales.

### Comandos Gradle

```bash
# Ejecutar pruebas unitarias locales
./gradlew :app:testDebugUnitTest

# Compilar APK de depuración
./gradlew :app:assembleDebug
```

El APK generado queda en `app/build/outputs/apk/debug/`.

## Actualizaciones OTA desde GitHub

Buró incluye un comprobador integrado de actualizaciones sin tienda de aplicaciones:

1. La app consulta el archivo `version.json` en la raíz del repositorio en GitHub.
2. Compara `versionCode` contra la versión instalada.
3. Si hay una versión mayor disponible, muestra un aviso discreto dentro de la app y permite descargar e instalar el APK desde GitHub Releases mediante `FileProvider` (requiere el permiso del sistema *Instalar aplicaciones desconocidas*).

Formato de `version.json`:

```json
{
  "versionName": "0.1.7",
  "versionCode": 8,
  "apkUrl": "https://github.com/daur2221-hub/reloj-buro/releases/download/v0.1.7/reloj-buro-0.1.7-debug.apk"
}
```

## Créditos y licencia

App vibe codeada, hecha con amor por **David**, **Alma** y **Google AI Studio**.

Distribuido bajo licencia **MIT**. Consulta el archivo [LICENSE](LICENSE) para más detalles.
