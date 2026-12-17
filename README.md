# Buró — Reloj Nocturno AMOLED

**Buró** es una aplicación Android nativa en Kotlin y Jetpack Compose pensada para reutilizar un teléfono AMOLED como reloj nocturno de cabecera (standby/nightstand) en horizontal mientras carga, acompañada de control Bluetooth Low Energy (BLE) para tiras LED compatibles con el protocolo MohuanLED (`BJ_LED_M`).

## Características principales

- **Reloj adaptativo y cielo en vivo:** Fondo dinámico según la hora del día con reloj personalizable (fecha, próxima alarma, clima mini, batería y tamaño).
- **Modo Duo (hora fija + tarjetas deslizables):** Hora centrada a la izquierda y tarjetas verticales intercambiables a la derecha para Clima, Música, Alarma, Luces LED, Dormir y Temporizador general.
- **Protección AMOLED y modo noche rojo:** Desplazamiento sutil de píxeles cada minuto, malla anti-quemadura opcional y filtro rojo nocturno automático basado en el sensor de luz ambiental, con pausa temporal al tocar la pantalla y suspensión tras inactividad en oscuridad total.
- **Música del sistema y letras sincronizadas:** Lee la sesión multimedia activa (`MediaSessionManager`), extrae acentos de la carátula, controla el volumen multimedia del sistema y muestra letras estilo historia sincronizadas mediante LRCLIB.
- **Tira LED BLE (`BJ_LED_M` / `0000EE01`):** Envío continuo sin espera de confirmación (`WRITE_NR`), calibración gamma/RGB, rueda de color, efectos fluidos (respiración, degradado, arcoíris, vela, atardecer), modo ritmo al beat y alarma de amanecer gradual.
- **Activación automática:** Servicio en primer plano + `DreamService` para abrir en modo buró al estar cargando en horizontal (incluso sobre pantalla de bloqueo) y cerrar al desconectar el cargador.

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
  "versionName": "0.1.4",
  "versionCode": 5,
  "apkUrl": "https://github.com/daur2221-hub/reloj-buro/releases/download/v0.1.4/reloj-buro-0.1.4-debug.apk"
}
```

## Licencia

Distribuido bajo licencia **MIT**. Consulta el archivo [LICENSE](LICENSE) para más detalles.
