// =====================================================================
//  secrets.example.h — PLANTILLA. No escribas tus datos aquí.
// =====================================================================
//  1. Copia este archivo en la misma carpeta con el nombre  secrets.h
//  2. Rellena secrets.h con tu Wi-Fi y los datos del broker MQTT
//     (los mismos MQTT_* que usa la app en local.properties).
//  secrets.h nunca se comparte ni se sube a Git.
// =====================================================================
#pragma once

// --- Wi-Fi (solo redes de 2,4 GHz: el ESP32 no ve las de 5 GHz) ---
#define WIFI_SSID      ""
#define WIFI_PASSWORD  ""

// --- Broker MQTT ---
#define MQTT_HOST          ""     // nombre del broker, sin "mqtt://" (con TLS, el del certificado; nunca una IP)
#define MQTT_USE_TLS       false  // true = cifrado y verificando el certificado (certificados.h)
#define MQTT_PORT          0      // 0 = puerto estándar: 8883 con TLS, 1883 sin TLS
#define MQTT_TOPIC_PREFIX  ""     // sin "/" al principio ni al final; sin "+" ni "#"

// --- Opcionales (déjalos vacíos si tu broker no los usa) ---
#define MQTT_CASE_ID   ""         // id del estuche: la raíz pasa a ser <prefijo>/<id>
#define MQTT_USERNAME  ""
#define MQTT_PASSWORD  ""

// Sin TLS, las órdenes de PIN y de seguro se responden con "requiere_tls" sin
// ejecutarlas: el PIN nunca viaja sin cifrar. Con TLS se ejecutan (protocolo §10).
