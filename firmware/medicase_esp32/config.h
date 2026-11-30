// =====================================================================
//  config.h — Pines, tiempos y valores de fábrica del estuche MediCase
// =====================================================================
//  Todo número "mágico" del firmware vive aquí con un nombre que explica
//  para qué sirve. Los datos de tu Wi-Fi y del broker NO van aquí: van en
//  secrets.h (que nunca se comparte).
// =====================================================================
#pragma once

#include <Arduino.h>

// ---------------------------------------------------------------------
//  Pines (los mismos del montaje original)
// ---------------------------------------------------------------------
constexpr uint8_t PIN_ONE_WIRE   = 4;   // DS18B20
constexpr uint8_t PIN_GPS_RX     = 16;  // RX2 del ESP32 ← TX del NEO-6M
constexpr uint8_t PIN_GPS_TX     = 17;  // TX2 del ESP32 → RX del NEO-6M
constexpr uint8_t PIN_SERVO      = 18;
constexpr uint8_t PIN_LED_VERDE  = 2;
constexpr uint8_t PIN_LED_ROJO   = 15;
constexpr uint8_t PIN_ZUMBADOR   = 19;

// Teclado 4x4: filas y columnas (en cerradura.cpp están las teclas).
constexpr uint8_t TECLADO_FILAS    = 4;
constexpr uint8_t TECLADO_COLUMNAS = 4;
#define TECLADO_PINES_FILAS    {13, 14, 27, 26}
#define TECLADO_PINES_COLUMNAS {25, 33, 32, 23}

// Pantalla LCD 16x2 con adaptador I2C.
constexpr uint8_t LCD_DIRECCION_I2C = 0x27;
constexpr uint8_t LCD_COLUMNAS      = 16;
constexpr uint8_t LCD_FILAS         = 2;

constexpr uint32_t GPS_BAUDIOS = 9600;

// ---------------------------------------------------------------------
//  Servomotor (cierre)
// ---------------------------------------------------------------------
constexpr int SERVO_ANGULO_CERRADO = 0;
constexpr int SERVO_ANGULO_ABIERTO = 90;
constexpr uint32_t APERTURA_MS     = 4000;  // abre 4 s y se cierra solo
// El servo queda siempre conectado (ver cerradura.cpp): soltarlo entre
// movimientos hacía que solo se moviera la primera vez.

// ---------------------------------------------------------------------
//  Teclado, PIN y bloqueo
// ---------------------------------------------------------------------
constexpr uint8_t  PIN_LONGITUD          = 4;
// PIN de fábrica: solo se usa si el estuche nunca guardó otro en la memoria NVS.
constexpr const char* PIN_FABRICA        = "1234";
// Seguro de fábrica: true = hay que teclear el PIN para abrir.
constexpr bool     SEGURO_FABRICA        = true;
constexpr uint8_t  INTENTOS_PARA_BLOQUEO = 3;
constexpr uint32_t BLOQUEO_MS            = 30000;
constexpr uint32_t MENSAJE_CLAVE_INCORRECTA_MS = 2000;

// ---------------------------------------------------------------------
//  Pantalla
// ---------------------------------------------------------------------
constexpr uint32_t PANTALLA_INICIO_MS   = 1500;  // "Estuche Insulina" al encender
constexpr uint32_t PAGINA_LCD_MS        = 5000;  // alterna temperatura ↔ GPS
// Autorreparación de la LCD: un pico de ruido (p. ej. al moverse el servo) puede
// dejar basura o desincronizar el HD44780. Reescribir sin borrar no parpadea;
// reiniciar la vuelve a sincronizar.
constexpr uint32_t LCD_REESCRIBIR_MS          = 2000;
constexpr uint32_t LCD_REINICIAR_MS           = 30000;
constexpr uint32_t LCD_REINICIO_TRAS_SERVO_MS = 700;   // el servo ya terminó de moverse
constexpr uint32_t LCD_I2C_HZ                 = 50000; // más tolerante al ruido que 100 kHz

// ---------------------------------------------------------------------
//  Temperatura (rango seguro de trabajo: ambiente 15–30 °C, igual que la app)
// ---------------------------------------------------------------------
constexpr float TEMP_MIN_SEGURA_C = 15.0f;
constexpr float TEMP_MAX_SEGURA_C = 30.0f;
// Lo que el DS18B20 devuelve cuando NO es una temperatura de verdad.
constexpr float DS18B20_DESCONECTADO_C = -127.0f;
constexpr float DS18B20_ENCENDIDO_C    = 85.0f;
// Rango físico creíble (el mismo que acepta la app).
constexpr float TEMP_MIN_FISICA_C = -40.0f;
constexpr float TEMP_MAX_FISICA_C = 125.0f;

constexpr uint32_t LECTURA_TEMP_MS        = 1000;  // una lectura por segundo, como el original
constexpr uint32_t CONVERSION_DS18B20_MS  = 750;   // tiempo de conversión a 12 bits
constexpr uint32_t TEMP_VIGENCIA_MS       = 3000;  // una lectura más vieja ya no vale
constexpr uint32_t PUBLICAR_TEMP_MS       = 5000;  // el protocolo pide entre 2 y 10 s
constexpr uint32_t PITIDO_ALERTA_TEMP_MS  = 1000;

// ---------------------------------------------------------------------
//  GPS
// ---------------------------------------------------------------------
// Si TinyGPS++ no recibe una posición válida en este tiempo, no hay fix.
constexpr uint32_t GPS_FIX_VIGENCIA_MS     = 3000;
// El NEO-6M manda ~500 bytes por segundo. Con el búfer de fábrica (256 bytes),
// un loop() parado medio segundo (p. ej. el saludo TLS al reconectar el broker)
// lo desborda, las frases NMEA llegan cortadas y TinyGPS++ nunca ve un fix.
constexpr size_t   GPS_BUFER_RX_BYTES      = 2048;
// Si el módulo enmudece este tiempo (tras haber hablado), se reabre su puerto.
constexpr uint32_t GPS_SIN_DATOS_MS        = 5000;
// Diagnóstico: copia al Monitor Serie todo lo que envía el módulo. Dejar en false.
constexpr bool     GPS_ECO_CRUDO           = false;
constexpr uint8_t  GPS_INTERVALO_DEFECTO_S = 5;
constexpr uint8_t  GPS_INTERVALO_MIN_S     = 1;
constexpr uint8_t  GPS_INTERVALO_MAX_S     = 60;

// ---------------------------------------------------------------------
//  Alarma sonora (orden/alarma, Modo Pérdida)
// ---------------------------------------------------------------------
constexpr uint32_t ALARMA_PERIODO_MS     = 600;
constexpr uint32_t ALARMA_PITIDO_MS      = 300;
constexpr unsigned ALARMA_FRECUENCIA_HZ  = 2500;

// ---------------------------------------------------------------------
//  Wi-Fi y MQTT (ver hardware/mqtt-protocol.md)
// ---------------------------------------------------------------------
constexpr uint16_t MQTT_PUERTO_DEFECTO     = 1883;  // MQTT sin cifrar
constexpr uint16_t MQTT_PUERTO_TLS_DEFECTO = 8883;  // MQTT sobre TLS
constexpr uint16_t MQTT_KEEP_ALIVE_S       = 30;
constexpr uint32_t RECONEXION_MIN_MS       = 1000;
constexpr uint32_t RECONEXION_MAX_MS       = 60000;
constexpr uint32_t MQTT_CONEXION_TIMEOUT_MS = 20000;
constexpr uint32_t WIFI_REINTENTO_MIN_MS   = 10000;  // asociarse a la red tarda unos segundos

constexpr uint32_t ESTADO_SERIAL_MS = 5000;  // resumen en el Monitor Serie
