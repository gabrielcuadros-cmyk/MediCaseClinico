#include "red.h"

#include <WiFi.h>
#include <esp_mac.h>
#include <espMqttClient.h>

#include <atomic>

#include "config.h"
#include "protocolo.h"

#if __has_include("secrets.h")
#include "secrets.h"
#else
#error "Falta secrets.h: copia secrets.example.h como secrets.h (en la misma carpeta) y rellena tus datos."
#endif

#ifndef MQTT_USE_TLS
#error "Falta MQTT_USE_TLS en secrets.h: agrega  #define MQTT_USE_TLS true  (o false), como en secrets.example.h."
#endif

#if MQTT_USE_TLS
#include "certificados.h"
#endif

namespace red {

namespace {

// En el ESP32, espMqttClient corre por defecto en su propia tarea: una conexión
// lenta al broker (o el saludo TLS, que tarda 1–2 s) no congela el teclado ni la pantalla.
#if MQTT_USE_TLS
espMqttClientSecure mqtt;
#else
espMqttClient mqtt;
#endif

// espMqttClient guarda PUNTEROS a estos textos (no copias): deben vivir siempre.
char idCliente[24];
char raizTopics[96];
char topicEstado[96 + SUBTOPIC_MAX];
bool configOk = false;

// --- Lo que la tarea de MQTT le cuenta al loop() ---
QueueHandle_t colaMensajes = nullptr;
constexpr UBaseType_t COLA_MENSAJES = 8;
std::atomic<bool> conectado{false};
std::atomic<bool> avisoConexion{false};
std::atomic<bool> avisoDesconexion{false};
std::atomic<uint8_t> motivoDesconexion{0};

// --- Reconexión (solo la toca el loop()) ---
enum class FaseMqtt : uint8_t { DESCONECTADO, CONECTANDO, CONECTADO };
FaseMqtt fase = FaseMqtt::DESCONECTADO;
bool primerIntentoMqtt = true;
uint32_t ultimoIntentoMqtt = 0;
uint32_t esperaMqtt = RECONEXION_MIN_MS;
uint32_t inicioConexionMqtt = 0;

bool wifiEstabaConectado = false;
uint32_t ultimoIntentoWifi = 0;
uint32_t esperaWifi = WIFI_REINTENTO_MIN_MS;

bool conexionNueva = false;

const char* textoMotivo(uint8_t motivo) {
  switch (static_cast<espMqttClientTypes::DisconnectReason>(motivo)) {
    case espMqttClientTypes::DisconnectReason::USER_OK: return "cierre normal";
    case espMqttClientTypes::DisconnectReason::MQTT_UNACCEPTABLE_PROTOCOL_VERSION: return "version MQTT no aceptada";
    case espMqttClientTypes::DisconnectReason::MQTT_IDENTIFIER_REJECTED: return "Client ID rechazado";
    case espMqttClientTypes::DisconnectReason::MQTT_SERVER_UNAVAILABLE: return "broker no disponible";
    case espMqttClientTypes::DisconnectReason::MQTT_MALFORMED_CREDENTIALS: return "usuario/clave mal formados";
    case espMqttClientTypes::DisconnectReason::MQTT_NOT_AUTHORIZED: return "no autorizado (usuario/clave)";
    case espMqttClientTypes::DisconnectReason::TLS_BAD_FINGERPRINT: return "TLS";
    case espMqttClientTypes::DisconnectReason::TCP_DISCONNECTED:
#if MQTT_USE_TLS
      // Un certificado que no se pudo verificar también acaba aquí.
      return "conexion perdida, rechazada o certificado TLS no valido";
#else
      return "conexion TCP perdida o rechazada";
#endif
  }
  return "desconocido";
}

/** Prefijo sin "+", "#", ni niveles vacíos (§2). */
bool prefijoValido(const char* prefijo) {
  size_t n = strlen(prefijo);
  if (n == 0) return false;
  if (prefijo[0] == '/' || prefijo[n - 1] == '/') return false;
  if (strstr(prefijo, "//") != nullptr) return false;
  return strpbrk(prefijo, "+#") == nullptr;
}

/** El id del estuche es un solo nivel: sin "/", "+" ni "#". Vacío está permitido. */
bool idEstucheValido(const char* id) { return strpbrk(id, "/+#") == nullptr; }

bool topicCompleto(char* buf, size_t tam, const char* subtopic) {
  int n = snprintf(buf, tam, "%s/%s", raizTopics, subtopic);
  return n > 0 && static_cast<size_t>(n) < tam;
}

// ------------------------------------------------------------------
//  Callbacks: corren en la tarea de MQTT. Solo avisan o encolan; nunca
//  tocan el servo, la pantalla ni publican (eso lo hace el loop()).
// ------------------------------------------------------------------
void alConectar(bool /*sesionPresente*/) {
  conectado = true;
  avisoConexion = true;
}

void alDesconectar(espMqttClientTypes::DisconnectReason motivo) {
  conectado = false;
  motivoDesconexion = static_cast<uint8_t>(motivo);
  avisoDesconexion = true;
}

void alRecibir(const espMqttClientTypes::MessageProperties& propiedades, const char* topic,
               const uint8_t* payload, size_t longitud, size_t indice, size_t total) {
  // Las órdenes son pequeñas: un mensaje troceado o enorme no es una orden válida.
  if (indice != 0 || longitud != total || longitud >= PAYLOAD_MAX) return;

  size_t largoRaiz = strlen(raizTopics);
  if (strncmp(topic, raizTopics, largoRaiz) != 0 || topic[largoRaiz] != '/') return;
  const char* subtopic = topic + largoRaiz + 1;
  if (strlen(subtopic) >= SUBTOPIC_MAX) return;

  Mensaje mensaje{};
  strcpy(mensaje.subtopic, subtopic);
  if (longitud > 0) memcpy(mensaje.payload, payload, longitud);
  mensaje.payload[longitud] = '\0';
  mensaje.longitud = longitud;
  mensaje.retenido = propiedades.retain;
  // Cola llena: se pierde. La app da la orden por fallida a los 10 s y se puede repetir.
  xQueueSend(colaMensajes, &mensaje, 0);
}

// ------------------------------------------------------------------
//  Pasos del loop()
// ------------------------------------------------------------------
void alConectarseAlBroker() {
  fase = FaseMqtt::CONECTADO;
  esperaMqtt = RECONEXION_MIN_MS;
  Serial.println("[mqtt] Conectado al broker");

  // §3: estado online (retenido), suscripción a las 4 órdenes una por una.
  mqtt.publish(topicEstado, 1, true, protocolo::ESTADO_ONLINE);
  const char* ordenes[] = {protocolo::TOPIC_ORDEN_PIN, protocolo::TOPIC_ORDEN_SEGURO,
                           protocolo::TOPIC_ORDEN_ALARMA, protocolo::TOPIC_ORDEN_GPS};
  for (const char* orden : ordenes) {
    char topic[sizeof(topicEstado)];
    if (topicCompleto(topic, sizeof(topic), orden)) mqtt.subscribe(topic, 1);
  }
  conexionNueva = true;  // el sketch publica ahora el cierre (retenido)
}

/** Explicación del motivo de desconexión que da el ESP32, para el Monitor Serie. */
const char* motivoWifi(uint8_t motivo) {
  switch (motivo) {
    case WIFI_REASON_NO_AP_FOUND:
      return "no se encuentra la red: revisa el nombre (WIFI_SSID) y que sea de 2,4 GHz";
    case WIFI_REASON_AUTH_FAIL:
    case WIFI_REASON_4WAY_HANDSHAKE_TIMEOUT:
    case WIFI_REASON_HANDSHAKE_TIMEOUT:
    case WIFI_REASON_MIC_FAILURE:
      return "la red rechaza la clave: revisa WIFI_PASSWORD";
    case WIFI_REASON_AUTH_EXPIRE:
    case WIFI_REASON_ASSOC_EXPIRE:
    case WIFI_REASON_BEACON_TIMEOUT:
      return "senal debil o el router no responde";
    case WIFI_REASON_ASSOC_TOOMANY:
      return "el router tiene demasiados equipos conectados";
    default:
      return "otro motivo";
  }
}

// Solo se imprime cuando el motivo cambia, para no llenar el Monitor Serie.
std::atomic<uint8_t> ultimoMotivoWifi{0};

void alDesconectarWifi(WiFiEvent_t, WiFiEventInfo_t info) {
  uint8_t motivo = info.wifi_sta_disconnected.reason;
  if (ultimoMotivoWifi.exchange(motivo) != motivo) {
    Serial.printf("[wifi] Desconectado, motivo %u: %s\n", motivo, motivoWifi(motivo));
  }
}

void vigilarWifi(uint32_t ahora) {
  bool wifiOk = WiFi.status() == WL_CONNECTED;
  if (wifiOk != wifiEstabaConectado) {
    wifiEstabaConectado = wifiOk;
    if (wifiOk) {
      esperaWifi = WIFI_REINTENTO_MIN_MS;
      ultimoMotivoWifi = 0;
      Serial.printf("[wifi] Conectado. IP: %s\n", WiFi.localIP().toString().c_str());
    } else {
      ultimoIntentoWifi = ahora;
      Serial.println("[wifi] Sin conexion: reintentando sola");
    }
  }
  // El ESP32 ya reintenta por su cuenta; si tras un rato sigue sin red, se
  // empieza de cero, cada vez esperando un poco más (hasta 60 s).
  if (!wifiOk && ahora - ultimoIntentoWifi >= esperaWifi) {
    ultimoIntentoWifi = ahora;
    esperaWifi = min(esperaWifi * 2, RECONEXION_MAX_MS);
    Serial.println("[wifi] Reintentando conexion...");
    WiFi.disconnect();
    WiFi.begin(WIFI_SSID, WIFI_PASSWORD);
  }
}

void vigilarMqtt(uint32_t ahora) {
  // Primero la desconexión y luego la conexión: si llegaron las dos, la última es la buena.
  if (avisoDesconexion.exchange(false) && fase != FaseMqtt::DESCONECTADO) {
    Serial.printf("[mqtt] Desconectado (%s). Reintento en %lu s\n",
                  textoMotivo(motivoDesconexion.load()), static_cast<unsigned long>(esperaMqtt / 1000));
    fase = FaseMqtt::DESCONECTADO;
    ultimoIntentoMqtt = ahora;
  }
  if (avisoConexion.exchange(false)) alConectarseAlBroker();
  if (fase == FaseMqtt::CONECTADO && !conectado.load()) {
    fase = FaseMqtt::DESCONECTADO;
    ultimoIntentoMqtt = ahora;
  }

  if (fase == FaseMqtt::CONECTANDO && ahora - inicioConexionMqtt >= MQTT_CONEXION_TIMEOUT_MS) {
    Serial.println("[mqtt] El broker no responde: se cancela el intento");
    mqtt.disconnect(true);
    fase = FaseMqtt::DESCONECTADO;
    ultimoIntentoMqtt = ahora;
  }

  if (fase != FaseMqtt::DESCONECTADO || WiFi.status() != WL_CONNECTED) return;
  if (!primerIntentoMqtt && ahora - ultimoIntentoMqtt < esperaMqtt) return;

  primerIntentoMqtt = false;
  ultimoIntentoMqtt = ahora;
  inicioConexionMqtt = ahora;
  Serial.println("[mqtt] Conectando al broker...");
  if (mqtt.connect()) fase = FaseMqtt::CONECTANDO;
  esperaMqtt = min(esperaMqtt * 2, RECONEXION_MAX_MS);  // vuelve a 1 s al conectar
}

}  // namespace

void iniciar() {
  colaMensajes = xQueueCreate(COLA_MENSAJES, sizeof(Mensaje));

  WiFi.mode(WIFI_STA);
  WiFi.setAutoReconnect(true);
  WiFi.onEvent(alDesconectarWifi, ARDUINO_EVENT_WIFI_STA_DISCONNECTED);

  // §3: Client ID = "mcesp32" + MAC Wi-Fi en hexadecimal minúscula (19 caracteres).
  // Se lee de los eFuses: WiFi.macAddress() devuelve ceros si la radio aún no arrancó,
  // y dos estuches con el mismo ID se desconectarían entre sí en el broker.
  uint8_t mac[6];
  esp_read_mac(mac, ESP_MAC_WIFI_STA);
  snprintf(idCliente, sizeof(idCliente), "mcesp32%02x%02x%02x%02x%02x%02x",
           mac[0], mac[1], mac[2], mac[3], mac[4], mac[5]);

  if (strlen(WIFI_SSID) == 0) {
    Serial.println("[config] WIFI_SSID vacio en secrets.h: el estuche funcionara sin red");
    return;
  }
  if (strlen(MQTT_HOST) == 0 || !prefijoValido(MQTT_TOPIC_PREFIX) || !idEstucheValido(MQTT_CASE_ID)) {
    Serial.println("[config] MQTT_HOST o MQTT_TOPIC_PREFIX vacios o invalidos en secrets.h: sin red");
    return;
  }
  int n = strlen(MQTT_CASE_ID) > 0
              ? snprintf(raizTopics, sizeof(raizTopics), "%s/%s", MQTT_TOPIC_PREFIX, MQTT_CASE_ID)
              : snprintf(raizTopics, sizeof(raizTopics), "%s", MQTT_TOPIC_PREFIX);
  if (n <= 0 || static_cast<size_t>(n) >= sizeof(raizTopics) ||
      !topicCompleto(topicEstado, sizeof(topicEstado), protocolo::TOPIC_ESTADO)) {
    Serial.println("[config] El prefijo de los topics es demasiado largo: sin red");
    return;
  }

#if MQTT_USE_TLS
  // El certificado se emite para un nombre: con una IP la verificación fallaría
  // siempre, y desactivarla dejaría el PIN expuesto. Mejor no conectar.
  IPAddress comoIp;
  if (comoIp.fromString(MQTT_HOST)) {
    Serial.println("[config] Con MQTT_USE_TLS, MQTT_HOST debe ser el nombre del certificado, no una IP: sin red");
    return;
  }
  mqtt.setCACert(certificados::RAICES_LETS_ENCRYPT);
  uint16_t puerto = MQTT_PORT > 0 ? MQTT_PORT : MQTT_PUERTO_TLS_DEFECTO;
#else
  uint16_t puerto = MQTT_PORT > 0 ? MQTT_PORT : MQTT_PUERTO_DEFECTO;
#endif
  Serial.printf("[mqtt] Puerto %u, %s\n", static_cast<unsigned>(puerto),
                usaTls() ? "con TLS (certificado verificado)" : "SIN TLS: orden/pin y orden/seguro desactivadas");

  // setServer con el NOMBRE (no una IP): el saludo TLS lo usa para comprobar que el
  // certificado es de este broker (SNI + verificación del nombre).
  mqtt.setClientId(idCliente)
      .setCleanSession(true)
      .setKeepAlive(MQTT_KEEP_ALIVE_S)
      // §4: si el estuche desaparece, el broker publica él solo {"online":false} retenido.
      .setWill(topicEstado, 1, true, protocolo::ESTADO_OFFLINE)
      .setServer(MQTT_HOST, puerto)
      .onConnect(alConectar)
      .onDisconnect(alDesconectar)
      .onMessage(alRecibir);
  if (strlen(MQTT_USERNAME) > 0) {
    mqtt.setCredentials(MQTT_USERNAME, strlen(MQTT_PASSWORD) > 0 ? MQTT_PASSWORD : nullptr);
  }

  configOk = true;
  WiFi.begin(WIFI_SSID, WIFI_PASSWORD);  // no espera: la conexión sigue en segundo plano
  ultimoIntentoWifi = millis();
}

void actualizar(uint32_t ahora) {
  if (!configOk) return;
  vigilarWifi(ahora);
  vigilarMqtt(ahora);
}

bool configuracionValida() { return configOk; }
bool wifiConectado() { return WiFi.status() == WL_CONNECTED; }
bool mqttConectado() { return configOk && fase == FaseMqtt::CONECTADO && conectado.load(); }
bool usaTls() { return MQTT_USE_TLS; }

bool tomarConexionNueva() {
  bool nueva = conexionNueva;
  conexionNueva = false;
  return nueva;
}

bool tomarMensaje(Mensaje& mensaje) {
  return colaMensajes != nullptr && xQueueReceive(colaMensajes, &mensaje, 0) == pdTRUE;
}

bool publicar(const char* subtopic, const char* json, uint8_t qos, bool retenido) {
  if (!mqttConectado()) return false;
  char topic[sizeof(topicEstado)];
  if (!topicCompleto(topic, sizeof(topic), subtopic)) return false;
  return mqtt.publish(topic, qos, retenido, json) != 0;
}

const char* clientId() { return idCliente; }
const char* raiz() { return raizTopics; }

}  // namespace red
