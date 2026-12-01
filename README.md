<p align="center">
  <img src="capturas/portada-medicase.png" alt="MediCase Clínico: cuidando tu insulina, estés donde estés" width="100%">
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Kotlin-2.2-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin 2.2">
  <img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white" alt="Jetpack Compose y Material 3">
  <img src="https://img.shields.io/badge/arquitectura-MVVM%20%2B%20UDF-C1122F" alt="MVVM y UDF">
  <img src="https://img.shields.io/badge/IA-Gemini%20(LIVI)-F59E0B?logo=googlegemini&logoColor=white" alt="IA Gemini">
  <img src="https://img.shields.io/badge/IoT-ESP32%20%C2%B7%20MQTT-00979D?logo=espressif&logoColor=white" alt="ESP32 y MQTT">
  <img src="https://img.shields.io/badge/Firebase-Auth%20%C2%B7%20Firestore-FFCA28?logo=firebase&logoColor=black" alt="Firebase">
  <img src="https://img.shields.io/badge/pruebas-572-4F6532" alt="572 pruebas">
</p>

<p align="center">
  <a href="https://youtu.be/tlXtkBz8rvc"><b>Ver el video</b></a>
  &nbsp;·&nbsp;
  <a href="https://vitrina.xrlabs.lat/proyectos/mediclaseclinico"><b>Ficha en Vitrina</b></a>
  &nbsp;·&nbsp;
  <a href="hardware/mqtt-protocol.md">Protocolo MQTT</a>
  &nbsp;·&nbsp;
  <a href="firebase/firestore.rules">Reglas de Firestore</a>
</p>

MediCase Clínico es una app Android que vigila en tiempo real un estuche refrigerado de insulina. El estuche lleva un ESP32 con sensor de temperatura, GPS, teclado y cerradura; la app muestra su temperatura, su ubicación y si está cerrado, avisa si la insulina sale del rango seguro (15 °C – 30 °C), permite compartir el estuche con cuidadores y trae a **LIVI**, un asistente con IA (Gemini) que aconseja según el estado del estuche, tu agenda y el clima.

Está hecha con Kotlin y Jetpack Compose (Material 3), con arquitectura MVVM y flujo de datos unidireccional. Proyecto final del curso Programación en Móviles, Tecsup.

## La app en movimiento

<table>
  <tr>
    <td align="center" width="25%"><img src="capturas/demo-alerta.gif" width="210" alt="La temperatura sube, el estado pasa de Seguro a Crítico y llega la notificación"><br><sub>Calor: de Seguro a Crítico y llega la notificación</sub></td>
    <td align="center" width="25%"><img src="capturas/app-01-inicio.png" width="210" alt="Pantalla de Inicio con la temperatura real del estuche"><br><sub>Inicio: temperatura, cierre y conexión</sub></td>
    <td align="center" width="25%"><img src="capturas/app-02-historial-termico.png" width="210" alt="Historial térmico con gráfica interactiva y resumen"><br><sub>Historial térmico y reporte en PDF</sub></td>
    <td align="center" width="25%"><img src="capturas/app-03-mapa.png" width="210" alt="Mapa con la posición del estuche"><br><sub>Mapa y geocercas</sub></td>
  </tr>
  <tr>
    <td align="center" width="25%"><img src="capturas/app-04-alertas.png" width="210" alt="Lista de alertas de seguridad con filtros"><br><sub>Alertas con filtros</sub></td>
    <td align="center" width="25%"><img src="capturas/app-05-seguridad.png" width="210" alt="Seguridad del estuche, cuidadores y permisos"><br><sub>Seguridad y cuidadores</sub></td>
    <td align="center" width="25%"><img src="capturas/app-06-livi.png" width="210" alt="Chat con LIVI respondiendo con datos reales"><br><sub>LIVI, la asistente con IA</sub></td>
    <td></td>
  </tr>
</table>

Fondo animado, tarjetas que entran en cascada, transiciones entre pantallas y estados de carga, vacío y error con reintento en cada pantalla. Tema carmesí y blanco, claro u oscuro.

## Qué hace

| Área | Qué ve y qué puede hacer la persona |
|---|---|
| Inicio | Temperatura en vivo del estuche (sensor DS18B20 en un ESP32) con estado *Seguro / Precaución / Crítico*, cierre y conexión. |
| Historial térmico | 24 h, 7 y 30 días con gráfica interactiva, resumen del periodo y una **estimación orientativa** de si la insulina pudo perder efectividad. Exporta un **reporte médico en PDF**. |
| Alertas | Temperatura, desconexión, salida de geocerca y accesos no autorizados, como notificaciones y dentro de la app. |
| Mapa y geocercas | Posición GPS del estuche y la del teléfono con la distancia entre ambos, zonas seguras y **Modo Pérdida / Robo** con alarma sonora y GPS más frecuente. |
| Seguridad | PIN de 4 dígitos del estuche; **cada administrador controla solo su estuche** e invita cuidadores con permisos individuales. |
| LIVI (IA) | Asistente con Gemini que responde con los datos reales del estuche, tu agenda y el clima; con dictado y lectura en voz alta. |
| Recordatorios | Alarmas del sistema para la insulina. |
| Widgets | Dos widgets con Jetpack Glance: temperatura en tiempo real y últimas alertas. |
| Personalización | 4 idiomas (español, inglés, francés y portugués), tema claro u oscuro y tamaño de letra ajustable. |

## Componente de IA: LIVI

LIVI es un asistente conversacional integrado en el flujo principal (botón flotante en toda la app). Usa **Gemini a través de Firebase AI Logic** (`gemini-flash-lite-latest`, plan Spark), así que la app **no lleva ninguna clave de IA dentro**.

```mermaid
flowchart LR
    P["Tu pregunta"] --> UC["BuildAssistantContextUseCase<br/>arma el contexto real"]
    E["Estuche: temperatura,<br/>cierre, ubicación, alertas"] --> UC
    A["Agenda del teléfono<br/>CalendarContract"] --> UC
    W["Clima y recorrido<br/>Open-Meteo"] --> UC
    UC --> G["Gemini<br/>Firebase AI Logic"]
    G --> R["Respuesta corta, en tu idioma,<br/>con voz opcional"]
```

**Cómo funciona (datos reales, nada simulado):**
1. Al enviar una pregunta, `BuildAssistantContextUseCase` arma un resumen en texto con los datos del momento: temperatura y estado, cierre, conexión, ubicación del estuche y alertas recientes.
2. Se le suman la **agenda** del teléfono (`CalendarContract`, solo lectura y con permiso) y el **clima y recorrido** (Open-Meteo, con la posición del teléfono y la del estuche).
3. `FirebaseAssistantRepository` envía ese contexto, las instrucciones de LIVI (rol, tono, reglas de honestidad, idioma de la app) y el historial reciente a Gemini.
4. La respuesta se muestra con estados de **carga, vacío, error con reintentar y éxito**, y puede **leerse en voz alta** (TextToSpeech) o **dictarse** (reconocimiento de voz del sistema).

Guardas: respuestas cortas, máximo de tokens, historial limitado, "no soy médico" y nunca inventa datos (dice `sin dato` cuando falta algo). Un invitado solo recibe lo que sus permisos le dejan ver.

## Arquitectura

**MVVM + flujo de datos unidireccional (UDF)** con inyección manual (`AppContainer`): la pantalla dibuja el estado inmutable que le da su ViewModel y le avisa de cada acción; el ViewModel pide los datos a casos de uso y repositorios y publica un nuevo estado.

```mermaid
flowchart TD
    UI["UI: Jetpack Compose + Material 3<br/>observa StateFlow y emite eventos"]
    VM["ViewModel (viewModelScope)<br/>estado inmutable: Loading / Empty / Error / Success"]
    DOM["Domain: casos de uso y modelos puros<br/>lógica de negocio testeable en JVM"]
    REPO["Repository<br/>interfaces en domain, implementaciones en data"]
    UI --> VM --> DOM --> REPO
    REPO --> LOCAL["Room (lecturas, alertas, ubicaciones, geocercas)<br/>DataStore (preferencias)"]
    REPO --> IOT["MQTT con TLS (HiveMQ) / BLE de respaldo<br/>ESP32 del estuche"]
    REPO --> CLOUD["Firebase Auth + Firestore<br/>cuentas, invitados, estuche por cuenta"]
    REPO --> AI["Firebase AI Logic (Gemini)<br/>Open-Meteo · CalendarContract"]
```

- `app/src/main/java/com/example/medicaseclinico/`
  - `ui/`: pantallas (`dashboard`, `history`, `alerts`, `map`, `geofence`, `lossmode`, `security`, `users`, `assistant`, `reminders`, `auth`), componentes, tema y widgets.
  - `domain/`: casos de uso y modelos puros (estado de la temperatura, geocercas, resumen del periodo, permisos de invitados), sin dependencias de Android.
  - `data/`: Room, DataStore, MQTT, BLE, Firebase, Open-Meteo, calendario, ubicación, PDF y notificaciones.
  - `di/AppContainer.kt`: crea y comparte las dependencias.
- **Persistencia:** Room (`medicase_clinico.db`, con migraciones explícitas y esquemas versionados) y DataStore para las preferencias. La app sigue mostrando el historial sin conexión.
- **Nube:** Firebase Authentication y Firestore guardan cuentas, invitados y el estuche de cada cuenta. Las reglas están en [firebase/firestore.rules](firebase/firestore.rules): cada cuenta solo lee lo suyo y lo de su estuche.
- **Estuche:** el ESP32 publica por **MQTT con TLS**; si MQTT no está disponible, la app usa **Bluetooth LE**. Los contratos están en [hardware/mqtt-protocol.md](hardware/mqtt-protocol.md) y [hardware/ble-protocol.md](hardware/ble-protocol.md).
- **Mapa:** MapLibre con OpenFreeMap (datos de OpenStreetMap), sin clave ni cuenta de pago.

Ninguna pantalla muestra datos inventados: sin dato se ve `--` o un estado vacío.

## El estuche (hardware y firmware)

| Pieza | Para qué sirve |
|---|---|
| ESP32 | Cerebro del estuche; publica por Wi-Fi con MQTT y TLS. |
| Sensor DS18B20 | Temperatura de la insulina. |
| GPS NEO-6M | Posición del estuche (la app no usa la del teléfono para sustituirla). |
| Teclado 4×4 | PIN de 4 dígitos con 3 intentos y bloqueo de 30 s. |
| Servomotor | Cierre: abre 4 s y se cierra solo. |
| LCD, LEDs y zumbador | Estado, avisos y alarma local. |

El firmware (Arduino IDE 2) está en [firmware/medicase_esp32](firmware/medicase_esp32), con sketches de diagnóstico del sensor y de los pines.

## Seguridad

- El repositorio no contiene claves ni archivos de configuración privados. `local.properties`, `google-services.json` y `firmware/.../secrets.h` están en `.gitignore`.
- Las credenciales del broker MQTT se leen al compilar desde `local.properties`; la persona que usa la app nunca las ve. **Ojo:** el APK compilado lleva esas credenciales dentro (`BuildConfig`), así que para compartir un APK hay que compilarlo con credenciales de demostración de permisos limitados, nunca con las reales.
- El PIN del estuche nunca se guarda en la app y no viaja sin TLS (sin conexión segura, la app lo bloquea).
- Cada cuenta solo lee lo suyo en Firestore, y un estuche pertenece a una sola cuenta.

## Tecnologías

Kotlin 2.2 · Jetpack Compose + Material 3 · Navigation Compose · Coroutines / Flow · Room · DataStore · Firebase (Auth, Firestore, AI Logic) · MQTT (HiveMQ Client) · Bluetooth LE · MapLibre + OpenFreeMap · Glance (widgets) · Open-Meteo · AGP 9.3 / Gradle 9.6 · Arduino (ESP32).

## Cómo compilar

Requisitos: Android Studio reciente (AGP 9.3), JDK 17 y un teléfono Android 8.0 o superior (minSdk 26).

1. Clona el repositorio y ábrelo en Android Studio.
2. Copia [local.properties.example](local.properties.example) como `local.properties` y completa tus datos (**este archivo nunca se sube**):
   - `sdk.dir` (lo pone Android Studio).
   - Opcional, para MQTT: `MQTT_HOST`, `MQTT_PORT`, `MQTT_USE_TLS`, `MQTT_TOPIC_PREFIX`, `MQTT_USERNAME`, `MQTT_PASSWORD`. Sin ellas la app usa Bluetooth LE.
3. Crea un proyecto en Firebase, activa **Authentication** (correo), **Firestore** y **Firebase AI Logic**, descarga `google-services.json` y colócalo en `app/` (**tampoco se sube**). Publica `firebase/firestore.rules` en Firestore.
4. Compila e instala en un dispositivo físico:

```bash
./gradlew assembleDebug          # APK de depuración
./gradlew testDebugUnitTest      # pruebas unitarias JVM
./gradlew connectedDebugAndroidTest   # pruebas de interfaz (dispositivo conectado)
```

### Firmware del estuche
Abre `firmware/medicase_esp32/medicase_esp32.ino` en Arduino IDE 2, copia `secrets.example.h` como `secrets.h` con tu Wi-Fi y tu broker (**no se sube**) y carga la placa ESP32.

## Pruebas

**572 pruebas unitarias** en `app/src/test`, que cubren los casos de uso del dominio (clasificación de temperatura, geocercas, resumen del periodo, permisos y acceso de invitados, contexto de la IA, agenda y clima, recordatorios), la lectura de los mensajes MQTT y BLE, los ViewModels y la lógica del widget. Más pruebas de interfaz con Compose en `app/src/androidTest`.

```bash
./gradlew testDebugUnitTest
```

## Equipo

Proyecto final del curso Programación en Móviles, Tecsup. Docente asesor: **Benjamín Pareja**.

<table>
  <tr>
    <td align="center" width="20%">
      <a href="https://github.com/gabrielcuadros-cmyk"><img src="https://github.com/gabrielcuadros-cmyk.png?size=120" width="90" alt="Cuadros Meza, Gabriel Eduardo"></a><br>
      <sub><b>Cuadros Meza, Gabriel Eduardo</b></sub><br>
      <sub><a href="https://github.com/gabrielcuadros-cmyk">@gabrielcuadros-cmyk</a></sub>
    </td>
    <td align="center" width="20%">
      <a href="https://github.com/valeriaapazacu-maker"><img src="https://github.com/valeriaapazacu-maker.png?size=120" width="90" alt="Apaza Cueva, Hade Aileen Valeria"></a><br>
      <sub><b>Apaza Cueva, Hade Aileen Valeria</b></sub><br>
      <sub><a href="https://github.com/valeriaapazacu-maker">@valeriaapazacu-maker</a></sub>
    </td>
    <td align="center" width="20%">
      <a href="https://github.com/jahmpierohuillca-blip"><img src="https://github.com/jahmpierohuillca-blip.png?size=120" width="90" alt="Huillca Flores, Jahmpiero Andy"></a><br>
      <sub><b>Huillca Flores, Jahmpiero Andy</b></sub><br>
      <sub><a href="https://github.com/jahmpierohuillca-blip">@jahmpierohuillca-blip</a></sub>
    </td>
    <td align="center" width="20%">
      <a href="https://github.com/mauriciogallegos-create"><img src="https://github.com/mauriciogallegos-create.png?size=120" width="90" alt="Gallegos Inca, Mauricio Alonso Guido"></a><br>
      <sub><b>Gallegos Inca, Mauricio Alonso Guido</b></sub><br>
      <sub><a href="https://github.com/mauriciogallegos-create">@mauriciogallegos-create</a></sub>
    </td>
    <td align="center" width="20%">
      <a href="https://github.com/FRANK-0409"><img src="https://github.com/FRANK-0409.png?size=120" width="90" alt="Tipo Ccacho, Frank"></a><br>
      <sub><b>Tipo Ccacho, Frank</b></sub><br>
      <sub><a href="https://github.com/FRANK-0409">@FRANK-0409</a></sub>
    </td>
  </tr>
</table>
