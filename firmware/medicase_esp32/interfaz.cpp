#include "interfaz.h"

#include <LiquidCrystal_I2C.h>
#include <Wire.h>

#include "config.h"

namespace interfaz {

namespace {

LiquidCrystal_I2C lcd(LCD_DIRECCION_I2C, LCD_COLUMNAS, LCD_FILAS);

// Lo que hay escrito ahora en cada fila: solo se reescribe lo que cambia,
// así la pantalla no parpadea (el original usaba lcd.clear()).
char lineas[LCD_FILAS][LCD_COLUMNAS + 1];

uint32_t inicioEncendido = 0;

uint32_t ultimaReescritura = 0;
uint32_t ultimoReinicioLcd = 0;
cerradura::Modo modoServo = cerradura::Modo::REPOSO;
uint32_t cambioModoServo = 0;
bool reinicioPendiente = false;
bool lcdRespondia = true;

bool mostrarPaginaGps = false;
uint32_t inicioPagina = 0;
cerradura::Modo modoAnterior = cerradura::Modo::REPOSO;
uint32_t pulsacionesAnteriores = 0;

bool alarma = false;
bool pitarAlarmaYa = false;
uint32_t inicioAlarma = 0;
uint32_t ultimoPitidoAlarma = 0;
uint32_t ultimoPitidoTemperatura = 0;

// "°" en la LCD (carácter 223 del HD44780). Va aparte porque "\xDF" seguido de
// "C" se leería como un solo código hexadecimal.
constexpr const char* GRADO = "\xDF";

void escribirLinea(uint8_t fila, const char* texto) {
  char relleno[LCD_COLUMNAS + 1];
  snprintf(relleno, sizeof(relleno), "%-16.16s", texto);
  if (strcmp(relleno, lineas[fila]) == 0) return;
  lcd.setCursor(0, fila);
  lcd.print(relleno);
  strcpy(lineas[fila], relleno);
}

/** Olvida lo escrito: la próxima pasada reescribe las dos filas completas. */
void olvidarLineas() {
  for (uint8_t fila = 0; fila < LCD_FILAS; fila++) lineas[fila][0] = '\0';
}

/** true si la LCD contesta en el bus I2C (si no, es un cable o la alimentación). */
bool lcdResponde() {
  Wire.beginTransmission(LCD_DIRECCION_I2C);
  uint8_t error = Wire.endTransmission();
  if (error != 0 && lcdRespondia) {
    Serial.printf("[lcd] No responde por I2C (error %u): revisa SDA=21, SCL=22, VCC=5V y GND\n", error);
  } else if (error == 0 && !lcdRespondia) {
    Serial.println("[lcd] Vuelve a responder");
  }
  lcdRespondia = (error == 0);
  return lcdRespondia;
}

/**
 * Vuelve a inicializar el HD44780. Si un pico de ruido le hizo perder la
 * sincronía de 4 bits, todo lo que se escribe después sale como símbolos raros
 * hasta que se reinicia. Se reescribe enseguida, así que no se nota.
 */
void reiniciarLcd(uint32_t ahora) {
  ultimoReinicioLcd = ahora;
  if (!lcdResponde()) return;
  lcd.init();
  Wire.setClock(LCD_I2C_HZ);
  lcd.backlight();
  olvidarLineas();
}

/** Reescritura periódica y reinicios (también tras cada movimiento del servo). */
void vigilarLcd(uint32_t ahora, const Vista& v) {
  if (v.cerradura.modo != modoServo) {
    // Abrir y volver al reposo mueven el servo: su consumo puede ensuciar la LCD.
    modoServo = v.cerradura.modo;
    cambioModoServo = ahora;
    reinicioPendiente = true;
  }
  if ((reinicioPendiente && ahora - cambioModoServo >= LCD_REINICIO_TRAS_SERVO_MS) ||
      ahora - ultimoReinicioLcd >= LCD_REINICIAR_MS) {
    reinicioPendiente = false;
    reiniciarLcd(ahora);
    ultimaReescritura = ahora;
  } else if (ahora - ultimaReescritura >= LCD_REESCRIBIR_MS) {
    olvidarLineas();
    ultimaReescritura = ahora;
  }
}

bool temperaturaFueraDeRango(const Vista& v) {
  return v.hayTemperatura &&
         (v.temperatura < TEMP_MIN_SEGURA_C || v.temperatura > TEMP_MAX_SEGURA_C);
}

/** Aviso para la segunda fila cuando la temperatura no está bien, o nullptr si lo está. */
const char* avisoTemperatura(const Vista& v) {
  if (!v.hayTemperatura) return "SIN LECTURA TEMP";
  if (temperaturaFueraDeRango(v)) return "TEMP FUERA RANGO";
  return nullptr;
}

void lineaTemperatura(const Vista& v, char* buf, size_t tam) {
  if (v.hayTemperatura) {
    snprintf(buf, tam, "Temp: %.1f%sC", v.temperatura, GRADO);
  } else {
    snprintf(buf, tam, "Temp: --");
  }
}

/** Página de temperatura y clave (la de reposo del original). */
void paginaTemperatura(const Vista& v) {
  char fila0[32];
  char fila1[32];
  lineaTemperatura(v, fila0, sizeof(fila0));

  const cerradura::Estado& c = v.cerradura;
  if (c.clave[0] != '\0') {
    snprintf(fila1, sizeof(fila1), "Clave: %s", c.clave);
  } else if (!v.hayTemperatura) {
    snprintf(fila1, sizeof(fila1), "SIN LECTURA TEMP");
  } else if (temperaturaFueraDeRango(v)) {
    snprintf(fila1, sizeof(fila1), "ALERTA TEMP!");
  } else {
    snprintf(fila1, sizeof(fila1), "Clave: ");
  }
  escribirLinea(0, fila0);
  escribirLinea(1, fila1);
}

/** Página del GPS. Sin fix no se inventan coordenadas. */
void paginaGps(const Vista& v) {
  char fila0[32];
  char fila1[32];
  if (v.hayFix) {
    snprintf(fila0, sizeof(fila0), "Lat:%.4f", v.latitud);
    snprintf(fila1, sizeof(fila1), "Lon:%.4f", v.longitud);
  } else {
    snprintf(fila0, sizeof(fila0), "Sin senal GPS");
    snprintf(fila1, sizeof(fila1), "Buscando satel.");
  }
  escribirLinea(0, fila0);
  escribirLinea(1, fila1);
}

void actualizarPantalla(uint32_t ahora, const Vista& v) {
  const cerradura::Estado& c = v.cerradura;

  // Al teclear, o al terminar de abrir/rechazar/bloquear, se vuelve a la
  // página de la clave y el reloj de páginas empieza de nuevo (como el original).
  bool volvioAReposo = c.modo == cerradura::Modo::REPOSO && modoAnterior != cerradura::Modo::REPOSO;
  if (c.pulsaciones != pulsacionesAnteriores || volvioAReposo) {
    mostrarPaginaGps = false;
    inicioPagina = ahora;
  }
  pulsacionesAnteriores = c.pulsaciones;
  modoAnterior = c.modo;

  switch (c.modo) {
    case cerradura::Modo::ABIERTO: {
      const char* aviso = avisoTemperatura(v);
      escribirLinea(0, "ACCESO CONCEDIDO");
      escribirLinea(1, aviso != nullptr ? aviso : "Abriendo seguro");
      return;
    }
    case cerradura::Modo::CLAVE_INCORRECTA:
      escribirLinea(0, "CLAVE INCORRECTA");
      escribirLinea(1, "");
      return;
    case cerradura::Modo::BLOQUEADO: {
      char fila1[32];
      unsigned segundos = static_cast<unsigned>((c.bloqueoRestanteMs + 999) / 1000);
      snprintf(fila1, sizeof(fila1), "Espera %u s", segundos);
      escribirLinea(0, "BLOQUEADO");
      escribirLinea(1, fila1);
      return;
    }
    case cerradura::Modo::REPOSO:
      break;
  }

  if (ahora - inicioPagina >= PAGINA_LCD_MS) {
    mostrarPaginaGps = !mostrarPaginaGps;
    inicioPagina = ahora;
  }
  if (mostrarPaginaGps) {
    paginaGps(v);
  } else {
    paginaTemperatura(v);
  }
}

void actualizarLeds(uint32_t ahora, const Vista& v) {
  cerradura::Modo modo = v.cerradura.modo;
  bool faseAlarma = alarma && (ahora - inicioAlarma) % ALARMA_PERIODO_MS < ALARMA_PITIDO_MS;
  // Abierto = solo verde, para que nadie dude de que se abrió. El aviso de
  // temperatura sigue en la LCD y el zumbador, y el rojo vuelve al cerrarse.
  bool rojo = modo != cerradura::Modo::ABIERTO &&
              (modo == cerradura::Modo::CLAVE_INCORRECTA || modo == cerradura::Modo::BLOQUEADO ||
               temperaturaFueraDeRango(v) || faseAlarma);
  digitalWrite(PIN_LED_VERDE, modo == cerradura::Modo::ABIERTO ? HIGH : LOW);
  digitalWrite(PIN_LED_ROJO, rojo ? HIGH : LOW);
}

void actualizarSonidos(uint32_t ahora, const Vista& v) {
  if (alarma) {
    if (pitarAlarmaYa || ahora - ultimoPitidoAlarma >= ALARMA_PERIODO_MS) {
      pitarAlarmaYa = false;
      ultimoPitidoAlarma = ahora;
      pitar(ALARMA_FRECUENCIA_HZ, ALARMA_PITIDO_MS);
    }
    return;  // la alarma tapa el pitido de temperatura
  }
  if (temperaturaFueraDeRango(v) && ahora - ultimoPitidoTemperatura >= PITIDO_ALERTA_TEMP_MS) {
    ultimoPitidoTemperatura = ahora;
    pitar(1000, 100);
  }
}

}  // namespace

void iniciar(uint32_t ahora) {
  pinMode(PIN_LED_VERDE, OUTPUT);
  pinMode(PIN_LED_ROJO, OUTPUT);
  pinMode(PIN_ZUMBADOR, OUTPUT);
  digitalWrite(PIN_LED_VERDE, LOW);
  digitalWrite(PIN_LED_ROJO, LOW);

  lcd.init();
  Wire.setClock(LCD_I2C_HZ);
  lcd.backlight();
  olvidarLineas();
  lcdResponde();
  escribirLinea(0, "Estuche Insulina");
  escribirLinea(1, "GPS + Temp Init");
  inicioEncendido = ahora;
  ultimoReinicioLcd = ahora;
  ultimaReescritura = ahora;
}

bool enPantallaInicio(uint32_t ahora) { return ahora - inicioEncendido < PANTALLA_INICIO_MS; }

void actualizar(uint32_t ahora, const Vista& vista) {
  if (enPantallaInicio(ahora)) return;
  vigilarLcd(ahora, vista);
  actualizarPantalla(ahora, vista);
  actualizarLeds(ahora, vista);
  actualizarSonidos(ahora, vista);
}

void pitar(unsigned frecuenciaHz, uint32_t duracionMs) {
  tone(PIN_ZUMBADOR, frecuenciaHz, duracionMs);
}

void fijarAlarma(bool encendida) {
  if (encendida == alarma) return;
  alarma = encendida;
  if (encendida) {
    inicioAlarma = millis();
    pitarAlarmaYa = true;
  } else {
    noTone(PIN_ZUMBADOR);
  }
}

bool alarmaEncendida() { return alarma; }

}  // namespace interfaz
