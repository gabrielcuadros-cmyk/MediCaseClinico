#include "cerradura.h"

#include <ESP32Servo.h>
#include <Keypad.h>
#include <Preferences.h>

#include "interfaz.h"

namespace cerradura {

namespace {

// --- Teclado (mismo mapa y pines que el original) ---
char mapaTeclas[TECLADO_FILAS][TECLADO_COLUMNAS] = {
    {'1', '2', '3', 'A'},
    {'4', '5', '6', 'B'},
    {'7', '8', '9', 'C'},
    {'*', '0', '#', 'D'}};
byte pinesFilas[TECLADO_FILAS] = TECLADO_PINES_FILAS;
byte pinesColumnas[TECLADO_COLUMNAS] = TECLADO_PINES_COLUMNAS;
Keypad teclado(makeKeymap(mapaTeclas), pinesFilas, pinesColumnas, TECLADO_FILAS, TECLADO_COLUMNAS);

Servo servo;

/**
 * El servo se conecta una sola vez y queda con señal fija. Soltarlo (detach) tras
 * cada movimiento liberaba su canal PWM: los pitidos del zumbador (tone() del
 * núcleo, con su propio reparto de canales) podían quedárselo y, al volver a
 * conectarlo, el servo ya no recibía pulsos. Solo se movía la primera vez.
 */
void conectarServo() {
  // attach() devuelve el canal PWM, y el primero es el 0: solo attached() dice si falló.
  int canal = servo.attach(PIN_SERVO);
  if (!servo.attached()) {
    Serial.println("[servo] ERROR: no se pudo conectar el servo (sin canal PWM)");
  } else {
    Serial.printf("[servo] Conectado en GPIO %u (canal PWM %d)\n", static_cast<unsigned>(PIN_SERVO), canal);
  }
}

void moverServo(int angulo) {
  if (!servo.attached()) conectarServo();  // no debería pasar; por si falló al iniciar
  servo.write(angulo);
  Serial.printf("[servo] %s (%d grados)\n", angulo == SERVO_ANGULO_ABIERTO ? "Abriendo" : "Cerrando", angulo);
}

// Memoria NVS: sobrevive a apagar el estuche.
Preferences nvs;
constexpr const char* NVS_ESPACIO  = "medicase";
constexpr const char* NVS_PIN      = "pin";
constexpr const char* NVS_SEGURO   = "seguro";
constexpr const char* NVS_INTENTOS = "intentos";

char pinGuardado[PIN_LONGITUD + 1];
bool seguro = SEGURO_FABRICA;
uint8_t intentos = 0;

char clave[PIN_LONGITUD + 1] = {0};
uint8_t largoClave = 0;
uint32_t pulsaciones = 0;

bool abierto = false;
uint32_t inicioApertura = 0;
bool mostrandoIncorrecta = false;
uint32_t inicioIncorrecta = 0;
bool bloqueado = false;
uint32_t inicioBloqueo = 0;

// --- Cola de eventos (pequeña: el loop la vacía en cada vuelta) ---
constexpr uint8_t COLA_EVENTOS = 8;
Evento cola[COLA_EVENTOS];
uint8_t colaInicio = 0;
uint8_t colaCantidad = 0;

void encolar(const Evento& evento) {
  if (colaCantidad == COLA_EVENTOS) return;  // no debería pasar: se vacía en cada loop()
  cola[(colaInicio + colaCantidad) % COLA_EVENTOS] = evento;
  colaCantidad++;
}

void encolarAcceso(protocolo::TipoAcceso tipo, bool pinCorrecto) {
  Evento evento{};
  evento.tipo = Evento::Tipo::ACCESO;
  evento.acceso = tipo;
  evento.intentosFallidos = intentos;
  evento.pinCorrecto = pinCorrecto;
  encolar(evento);
}

void encolarCierre() {
  Evento evento{};
  evento.tipo = Evento::Tipo::CIERRE;
  encolar(evento);
}

bool esPinValido(const char* pin) {
  if (strlen(pin) != PIN_LONGITUD) return false;
  for (uint8_t i = 0; i < PIN_LONGITUD; i++) {
    if (!isdigit(static_cast<unsigned char>(pin[i]))) return false;
  }
  return true;
}

void borrarClave() {
  memset(clave, 0, sizeof(clave));
  largoClave = 0;
}

void fijarIntentos(uint8_t valor) {
  if (intentos == valor) return;
  intentos = valor;
  // Se guarda para que apagar y encender el estuche no se salte el bloqueo.
  nvs.putUChar(NVS_INTENTOS, intentos);
}

void abrir(uint32_t ahora) {
  moverServo(SERVO_ANGULO_ABIERTO);
  abierto = true;
  inicioApertura = ahora;
  interfaz::pitar(2000, 400);
  encolarCierre();
}

void cerrar() {
  moverServo(SERVO_ANGULO_CERRADO);
  abierto = false;
  encolarCierre();
}

void vigilarBloqueo(uint32_t ahora) {
  if (bloqueado && ahora - inicioBloqueo >= BLOQUEO_MS) bloqueado = false;
}

/** Un PIN equivocado, tecleado o recibido por MQTT (§10.1): suma un intento y puede bloquear. */
void registrarFallo(uint32_t ahora) {
  fijarIntentos(intentos < 255 ? intentos + 1 : 255);
  encolarAcceso(protocolo::TipoAcceso::DENEGADO, false);

  if (intentos >= INTENTOS_PARA_BLOQUEO) {
    bloqueado = true;
    inicioBloqueo = ahora;
    encolarAcceso(protocolo::TipoAcceso::BLOQUEO, false);
  }
}

/** PIN actual de una orden remota. Bloqueado no se compara: así no se puede probar PIN tras PIN. */
ResultadoOrden comprobarPinRemoto(const char* pinActual, uint32_t ahora) {
  vigilarBloqueo(ahora);
  if (bloqueado) return ResultadoOrden::BLOQUEADO;
  if (strcmp(pinActual, pinGuardado) != 0) {
    registrarFallo(ahora);
    return ResultadoOrden::PIN_INCORRECTO;
  }
  fijarIntentos(0);
  return ResultadoOrden::OK;
}

/** Tecla '*': comprobar lo tecleado. */
void confirmar(uint32_t ahora) {
  bool pinCorrecto = largoClave == PIN_LONGITUD && strcmp(clave, pinGuardado) == 0;
  borrarClave();

  // Con el seguro desactivado se abre sin PIN (el protocolo lo cuenta como concedido).
  if (pinCorrecto || !seguro) {
    fijarIntentos(0);
    encolarAcceso(protocolo::TipoAcceso::CONCEDIDO, pinCorrecto);
    abrir(ahora);
    return;
  }

  mostrandoIncorrecta = true;
  inicioIncorrecta = ahora;
  interfaz::pitar(500, 800);
  registrarFallo(ahora);
}

void atenderTecla(char tecla, uint32_t ahora) {
  if (tecla >= '0' && tecla <= '9') {
    if (largoClave < PIN_LONGITUD) {
      clave[largoClave++] = tecla;
      clave[largoClave] = '\0';
    }
    interfaz::pitar(1500, 50);
    pulsaciones++;
  } else if (tecla == '#') {
    borrarClave();
    interfaz::pitar(1500, 50);
    pulsaciones++;
  } else if (tecla == '*') {
    pulsaciones++;
    confirmar(ahora);
  }
  // 'A'–'D': se ignoran (el PIN es de 4 dígitos).
}

}  // namespace

void iniciar(uint32_t ahora) {
  conectarServo();
  moverServo(SERVO_ANGULO_CERRADO);

  nvs.begin(NVS_ESPACIO, false);
  strncpy(pinGuardado, PIN_FABRICA, PIN_LONGITUD);
  pinGuardado[PIN_LONGITUD] = '\0';
  if (nvs.isKey(NVS_PIN)) {
    String guardado = nvs.getString(NVS_PIN, PIN_FABRICA);
    if (esPinValido(guardado.c_str())) {
      strncpy(pinGuardado, guardado.c_str(), PIN_LONGITUD);
      pinGuardado[PIN_LONGITUD] = '\0';
    }
  }
  seguro = nvs.getBool(NVS_SEGURO, SEGURO_FABRICA);
  intentos = nvs.getUChar(NVS_INTENTOS, 0);

  // Si se apagó estando bloqueado, el bloqueo vuelve a empezar al encender.
  if (intentos >= INTENTOS_PARA_BLOQUEO) {
    bloqueado = true;
    inicioBloqueo = ahora;
  }
}

void actualizar(uint32_t ahora) {
  if (abierto && ahora - inicioApertura >= APERTURA_MS) cerrar();
  if (mostrandoIncorrecta && ahora - inicioIncorrecta >= MENSAJE_CLAVE_INCORRECTA_MS) {
    mostrandoIncorrecta = false;
  }
  vigilarBloqueo(ahora);

  char tecla = teclado.getKey();
  if (!tecla) return;
  // Mientras abre, muestra "CLAVE INCORRECTA" o está bloqueado, el teclado no
  // responde (en el original lo impedía el delay()).
  if (abierto || mostrandoIncorrecta || bloqueado) return;
  atenderTecla(tecla, ahora);
}

Estado estado(uint32_t ahora) {
  Estado e{};
  if (mostrandoIncorrecta) {
    e.modo = Modo::CLAVE_INCORRECTA;
  } else if (bloqueado) {
    e.modo = Modo::BLOQUEADO;
  } else if (abierto) {
    e.modo = Modo::ABIERTO;
  } else {
    e.modo = Modo::REPOSO;
  }
  memcpy(e.clave, clave, sizeof(clave));
  e.pulsaciones = pulsaciones;
  e.intentosFallidos = intentos;
  uint32_t transcurrido = ahora - inicioBloqueo;
  e.bloqueoRestanteMs = bloqueado && transcurrido < BLOQUEO_MS ? BLOQUEO_MS - transcurrido : 0;
  return e;
}

ResultadoOrden cambiarPin(const char* pinActual, const char* pinNuevo, uint32_t ahora) {
  // protocolo ya lo validó; se repite por si algún día llega de otro sitio.
  if (!esPinValido(pinNuevo)) return ResultadoOrden::VALOR_INVALIDO;
  ResultadoOrden resultado = comprobarPinRemoto(pinActual, ahora);
  if (resultado != ResultadoOrden::OK) return resultado;

  strncpy(pinGuardado, pinNuevo, PIN_LONGITUD);
  pinGuardado[PIN_LONGITUD] = '\0';
  if (nvs.putString(NVS_PIN, pinGuardado) == 0) {
    // Sigue valiendo hasta apagar el estuche; al encender volvería el anterior.
    Serial.println("[cerradura] Aviso: no se pudo guardar el PIN nuevo en la memoria NVS");
  }
  borrarClave();  // lo que hubiera a medio teclear era para el PIN anterior
  return ResultadoOrden::OK;
}

ResultadoOrden fijarSeguro(bool activar, const char* pinActual, uint32_t ahora) {
  ResultadoOrden resultado = comprobarPinRemoto(pinActual, ahora);
  if (resultado != ResultadoOrden::OK) return resultado;

  seguro = activar;
  if (nvs.putBool(NVS_SEGURO, seguro) == 0) {
    Serial.println("[cerradura] Aviso: no se pudo guardar el seguro en la memoria NVS");
  }
  encolarCierre();  // §10.3: el sketch publica cierre con el seguro nuevo
  return ResultadoOrden::OK;
}

bool estaAbierto() { return abierto; }
bool seguroActivo() { return seguro; }

bool tomarEvento(Evento& evento) {
  if (colaCantidad == 0) return false;
  evento = cola[colaInicio];
  colaInicio = (colaInicio + 1) % COLA_EVENTOS;
  colaCantidad--;
  return true;
}

}  // namespace cerradura
