#include <Wire.h>
#include <LiquidCrystal_I2C.h>
#include <ESP32Servo.h>
#include <Keypad.h>
#include <OneWire.h>
#include <DallasTemperature.h>
#include <TinyGPS++.h>

// Configuración Pantalla LCD 16x2 I2C
LiquidCrystal_I2C lcd(0x27, 16, 2);

// Configuración Sensor DS18B20 (GPIO 4)
#define ONE_WIRE_BUS 4
OneWire oneWire(ONE_WIRE_BUS);
DallasTemperature sensors(&oneWire);

// Configuración GPS NEO-6M (UART Hardware Serial2: RX2=16, TX2=17)
#define RXD2 16
#define TXD2 17
TinyGPSPlus gps;
HardwareSerial gpsSerial(2);

// Configuración Servomotor (GPIO 18)
Servo myservo;
const int servoPin = 18;

// Configuración LEDs y Buzzer
const int ledVerde = 2;
const int ledRojo = 15;
const int buzzer = 19;

// Configuración Teclado Matricial 4x4
const byte ROWS = 4;
const byte COLS = 4;
char keys[ROWS][COLS] = {
        {'1','2','3','A'},
        {'4','5','6','B'},
        {'7','8','9','C'},
        {'*','0','#','D'}
};

byte rowPins[ROWS] = {13, 14, 27, 26};
byte colPins[COLS] = {25, 33, 32, 23};
Keypad keypad = Keypad(makeKeymap(keys), rowPins, colPins, ROWS, COLS);

// Variables del sistema
String claveCorrecta = "1234";
String claveIngresada = "";

// Variables de tiempo y estado
unsigned long ultimaLecturaTemp = 0;
const long intervaloTemp = 1000;
float tempC = 5.0; // Valor fijo de prueba (modificable)

unsigned long ultimoRefrescoPantalla = 0;
const long intervaloPantalla = 5000; // Alterna vista LCD cada 5 segundos
bool mostrarPaginaGPS = false;

// Coordenadas actuales
double latitud = 0.0;
double longitud = 0.0;
bool gpsValido = false;

// Función auxiliar para refrescar la línea de clave sin parpadeo
void actualizarLineaClave() {
    if (!mostrarPaginaGPS && tempC >= 2.0 && tempC <= 8.0) {
        lcd.setCursor(0, 1);
        lcd.print("Clave: ");
        lcd.print(claveIngresada);
        for (int i = claveIngresada.length(); i < 9; i++) {
            lcd.print(" ");
        }
    }
}

void setup() {
    Serial.begin(115200); // Terminal de la Laptop
    gpsSerial.begin(9600, SERIAL_8N1, RXD2, TXD2); // Comunicación con el GPS

    pinMode(ledVerde, OUTPUT);
    pinMode(ledRojo, OUTPUT);
    pinMode(buzzer, OUTPUT);

    myservo.attach(servoPin);
    myservo.write(0); // Posición cerrado (0°)

    sensors.begin();

    lcd.init();
    lcd.backlight();
    lcd.setCursor(0, 0);
    lcd.print("Estuche Insulina");
    lcd.setCursor(0, 1);
    lcd.print("GPS + Temp Init");
    delay(1500);
    lcd.clear();
}

void loop() {
    unsigned long tiempoActual = millis();

    // 1. Leer permanentemente el puerto Serial del GPS
    while (gpsSerial.available() > 0) {
        gps.encode(gpsSerial.read());
    }

    // Actualización de coordenadas
    if (gps.location.isValid()) {
        latitud = gps.location.lat();
        longitud = gps.location.lng();
        gpsValido = true;
    } else {
        // Coordenadas de prueba en Arequipa si el GPS no tiene fijación aún
        latitud = -16.4090;
        longitud = -71.5375;
        gpsValido = false;
    }

    // 2. Refresco periódico de Temperatura y salida Terminal cada 1 segundo
    if (tiempoActual - ultimaLecturaTemp >= intervaloTemp) {
        ultimaLecturaTemp = tiempoActual;

        // Para pruebas mantenemos 5.0 °C (puedes reemplazar por sensors.getTempCByIndex(0))
        tempC = 5.0;

        // Imprimir datos completos en la terminal de la Laptop
        Serial.println("==========================================");
        Serial.print("Temp: "); Serial.print(tempC, 1); Serial.println(" °C");

        if (gpsValido) {
            Serial.print("GPS: "); Serial.print(latitud, 6); Serial.print(", "); Serial.println(longitud, 6);
        } else {
            Serial.println("GPS: Buscando satelites... (Usando coords de prueba)");
        }

        // Enlace a Google Maps para probar ubicación
        Serial.print("Google Maps: https://www.google.com/maps?q=");
        Serial.print(latitud, 6);
        Serial.print(",");
        Serial.println(longitud, 6);
        Serial.println("==========================================");

        // Si estamos en la página de Temperatura, actualizamos la línea 1
        if (!mostrarPaginaGPS) {
            lcd.setCursor(0, 0);
            lcd.print("Temp: ");
            lcd.print(tempC, 1);
            lcd.print((char)223);
            lcd.print("C   ");

            if (tempC < 2.0 || tempC > 8.0) {
                lcd.setCursor(0, 1);
                lcd.print("ALERTA TEMP!   ");
                digitalWrite(ledRojo, HIGH);
                digitalWrite(ledVerde, LOW);
                tone(buzzer, 1000, 100);
            } else {
                digitalWrite(ledRojo, LOW);
                actualizarLineaClave();
            }
        }
    }

    // 3. Alternar Vistas en el LCD cada 5 segundos
    if (tiempoActual - ultimoRefrescoPantalla >= intervaloPantalla) {
        ultimoRefrescoPantalla = tiempoActual;
        mostrarPaginaGPS = !mostrarPaginaGPS; // Alterna entre vista GPS y vista Temp

        lcd.clear();
        if (mostrarPaginaGPS) {
            // VISTA GPS
            lcd.setCursor(0, 0);
            lcd.print("Lat:");
            lcd.print(latitud, 4);

            lcd.setCursor(0, 1);
            lcd.print("Lon:");
            lcd.print(longitud, 4);
        } else {
            // VISTA TEMPERATURA Y CLAVE
            lcd.setCursor(0, 0);
            lcd.print("Temp: ");
            lcd.print(tempC, 1);
            lcd.print((char)223);
            lcd.print("C");

            actualizarLineaClave();
        }
    }

    // 4. Lectura del Teclado Matricial
    char key = keypad.getKey();
    if (key) {
        tone(buzzer, 1500, 50);

        if (key == '#') {
            claveIngresada = "";
            actualizarLineaClave();
        } else if (key == '*') {
            if (tempC >= 2.0 && tempC <= 8.0) {
                if (claveIngresada == claveCorrecta) {
                    digitalWrite(ledVerde, HIGH);
                    tone(buzzer, 2000, 400);
                    myservo.write(90);

                    lcd.clear();
                    lcd.setCursor(0, 0);
                    lcd.print("ACCESO CONCEDIDO");
                    lcd.setCursor(0, 1);
                    lcd.print("Abriendo seguro");

                    delay(4000);

                    myservo.write(0);
                    digitalWrite(ledVerde, LOW);
                    lcd.clear();

                    // Reinicia el ciclo de pantalla
                    mostrarPaginaGPS = false;
                    ultimoRefrescoPantalla = millis();
                } else {
                    digitalWrite(ledRojo, HIGH);
                    tone(buzzer, 500, 800);

                    lcd.clear();
                    lcd.setCursor(0, 0);
                    lcd.print("CLAVE INCORRECTA");

                    delay(2000);
                    digitalWrite(ledRojo, LOW);
                    lcd.clear();

                    mostrarPaginaGPS = false;
                    ultimoRefrescoPantalla = millis();
                }
            }
            claveIngresada = "";
            actualizarLineaClave();
        } else {
            if (claveIngresada.length() < 4) {
                claveIngresada += key;
                actualizarLineaClave();
            }
        }
    }
}