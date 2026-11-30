// =====================================================================
//  MediCase - Diagnóstico del ESP32 tras un posible cortocircuito
// ---------------------------------------------------------------------
//  Sketch temporal (no es el firmware del estuche). Comprueba:
//   1. Chip: modelo, revisión, flash, PSRAM, MAC y motivo del último reinicio
//      (un "brownout" repetido indica alimentación dañada o insuficiente).
//   2. Cada GPIO usable, con tres pruebas:
//      - Pull-up interno   -> sin nada conectado debe leer 1.
//      - Pull-down interno -> sin nada conectado debe leer 0.
//      - Salida/lectura    -> el pin se pone en 1 y en 0 con la corriente
//        MÁS BAJA (≈5 mA) y durante ~0,2 ms, y se lee su propio nivel.
//        Si no sigue a la salida, el pin está quemado o en corto a GND/3V3.
//   3. ADC1 (GPIO32/33) con las resistencias internas.
//   4. Wi-Fi: busca redes (comprueba la parte de radio).
//
//  Lo ideal es probar el ESP32 SOLO, fuera de la PCB y alimentado por USB:
//  así cualquier pin que falle es del chip y no de lo que tiene conectado.
//  Monitor Serie a 115200 baudios. Enviar 'r' repite la prueba.
// =====================================================================
#include <Arduino.h>
#include <WiFi.h>
#include <esp_chip_info.h>
#include <esp_mac.h>
#include <esp_system.h>
#include <driver/gpio.h>

// GPIO probados. No se tocan: 1 y 3 (USB/Serie), 6-11 (memoria flash interna)
// ni 34-39 (solo entrada, sin resistencias internas).
const uint8_t PINES[] = {0, 2, 4, 5, 12, 13, 14, 15, 16, 17, 18, 19,
                         21, 22, 23, 25, 26, 27, 32, 33};

// Para qué usa cada pin el firmware del estuche (para leer el informe).
const char* usoDelPin(uint8_t pin) {
  switch (pin) {
    case 0:  return "boton BOOT";
    case 2:  return "LED verde";
    case 4:  return "DS18B20";
    case 13: case 14: case 27: case 26: return "teclado fila";
    case 25: case 33: case 32: case 23: return "teclado columna";
    case 15: return "LED rojo";
    case 16: return "GPS RX";
    case 17: return "GPS TX";
    case 18: return "servo";
    case 19: return "zumbador";
    case 21: return "LCD SDA";
    case 22: return "LCD SCL";
    default: return "libre";
  }
}

const char* motivoReinicio(esp_reset_reason_t r) {
  switch (r) {
    case ESP_RST_POWERON:  return "encendido normal";
    case ESP_RST_SW:       return "reinicio por software";
    case ESP_RST_PANIC:    return "fallo del programa (panic)";
    case ESP_RST_INT_WDT:
    case ESP_RST_TASK_WDT:
    case ESP_RST_WDT:      return "watchdog";
    case ESP_RST_BROWNOUT: return "BROWNOUT: cayo la alimentacion";
    case ESP_RST_EXT:      return "boton EN / reinicio externo";
    case ESP_RST_DEEPSLEEP:return "salida de deep sleep";
    default:               return "otro";
  }
}

void informeChip() {
  esp_chip_info_t info;
  esp_chip_info(&info);
  uint8_t mac[6];
  esp_read_mac(mac, ESP_MAC_WIFI_STA);
  Serial.println(F("\n================ CHIP ================"));
  Serial.printf("Modelo: %s  rev %d  nucleos: %d  CPU: %lu MHz\n",
                ESP.getChipModel(), ESP.getChipRevision(), info.cores,
                (unsigned long)ESP.getCpuFreqMHz());
  Serial.printf("Flash: %lu MB   PSRAM: %s\n",
                (unsigned long)(ESP.getFlashChipSize() / (1024 * 1024)),
                psramFound() ? "si" : "no");
  Serial.printf("MAC: %02X:%02X:%02X:%02X:%02X:%02X\n",
                mac[0], mac[1], mac[2], mac[3], mac[4], mac[5]);
  Serial.printf("Ultimo reinicio: %s\n", motivoReinicio(esp_reset_reason()));
  Serial.printf("Memoria libre: %lu bytes\n", (unsigned long)ESP.getFreeHeap());
}

// Devuelve true si el pin sigue a su propia salida en 1 y en 0.
bool pruebaSalida(uint8_t pin, int& leidoAlto, int& leidoBajo) {
  gpio_num_t g = (gpio_num_t)pin;
  gpio_reset_pin(g);
  gpio_set_drive_capability(g, GPIO_DRIVE_CAP_0);   // la corriente más baja
  gpio_set_direction(g, GPIO_MODE_INPUT_OUTPUT);
  gpio_set_level(g, 1);
  delayMicroseconds(200);
  leidoAlto = gpio_get_level(g);
  gpio_set_level(g, 0);
  delayMicroseconds(200);
  leidoBajo = gpio_get_level(g);
  gpio_reset_pin(g);                                // vuelve a entrada sin tirar
  return leidoAlto == 1 && leidoBajo == 0;
}

void pruebaPines() {
  Serial.println(F("\n================ PINES ================"));
  Serial.println(F("GPIO  uso               pullup pulldown  sal1 sal0  resultado"));
  int fallos = 0, avisos = 0;
  for (uint8_t pin : PINES) {
    if (psramFound() && (pin == 16 || pin == 17)) {
      Serial.printf("%4d  %-16s  (lo usa la PSRAM, no se prueba)\n", pin, usoDelPin(pin));
      continue;
    }
    pinMode(pin, INPUT_PULLUP);
    delay(2);
    int pu = digitalRead(pin);
    pinMode(pin, INPUT_PULLDOWN);
    delay(2);
    int pd = digitalRead(pin);
    pinMode(pin, INPUT);

    int alto = -1, bajo = -1;
    bool salidaOk = pruebaSalida(pin, alto, bajo);

    const char* veredicto;
    if (!salidaOk) {
      veredicto = (alto == 0) ? "FALLA: pegado a GND (quemado o en corto)"
                              : "FALLA: pegado a 3V3 (quemado o en corto)";
      fallos++;
    } else if (pu == 1 && pd == 0) {
      veredicto = "OK";
    } else if (pu == 0) {
      veredicto = "AVISO: algo externo lo baja (normal si tiene carga conectada)";
      avisos++;
    } else {
      veredicto = "AVISO: algo externo lo sube (normal si tiene carga conectada)";
      avisos++;
    }
    Serial.printf("%4d  %-16s    %d      %d       %d    %d   %s\n",
                  pin, usoDelPin(pin), pu, pd, alto, bajo, veredicto);
  }
  Serial.printf("Pines con FALLA: %d   con AVISO: %d\n", fallos, avisos);
}

void pruebaAdc() {
  Serial.println(F("\n================ ADC1 ================"));
  const uint8_t adc[] = {32, 33};
  for (uint8_t pin : adc) {
    pinMode(pin, INPUT_PULLUP);
    delay(5);
    int arriba = analogRead(pin);
    pinMode(pin, INPUT_PULLDOWN);
    delay(5);
    int abajo = analogRead(pin);
    pinMode(pin, INPUT);
    bool ok = arriba > 3000 && abajo < 1000;
    Serial.printf("GPIO%d: con pull-up %4d  con pull-down %4d  -> %s\n",
                  pin, arriba, abajo, ok ? "OK" : "revisar (o tiene carga conectada)");
  }
}

void pruebaWifi() {
  Serial.println(F("\n================ WI-FI ================"));
  WiFi.mode(WIFI_STA);
  WiFi.disconnect();
  delay(100);
  int n = WiFi.scanNetworks();
  if (n <= 0) {
    Serial.println(F("No encontro redes: la radio podria estar danada (o no hay redes cerca)."));
  } else {
    int mejor = -1000;
    for (int i = 0; i < n; i++) mejor = max(mejor, (int)WiFi.RSSI(i));
    Serial.printf("Redes encontradas: %d  mejor senal: %d dBm -> radio OK\n", n, mejor);
  }
  WiFi.scanDelete();
  WiFi.mode(WIFI_OFF);
}

void diagnostico() {
  informeChip();
  pruebaPines();
  pruebaAdc();
  pruebaWifi();
  Serial.println(F("\n======== FIN (envia 'r' para repetir) ========"));
}

void setup() {
  Serial.begin(115200);
  delay(1500);
  diagnostico();
}

void loop() {
  if (Serial.available() && Serial.read() == 'r') diagnostico();
}
