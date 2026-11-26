/*
 * Control de Acceso IoT — ESP32-S 30P Expansive Board
 * Condominio SGR · Aplicaciones Móviles para IoT (TI2042)
 *
 * Se conecta al punto de acceso del teléfono (red "redmi 15") y publica un
 * servidor HTTP para supervisar/accionar el prototipo:
 *   GET /estado   -> JSON con Wi-Fi, IP, RSSI, estado de barrera y última lectura
 *   GET /abrir    -> apertura manual de barrera (desde la app)
 *   GET /cerrar   -> cierre manual de barrera (desde la app)
 *   GET /uid?uid=AA:BB:CC:DD -> simula/registra una lectura RFID
 *
 * Hardware: lector RFID RC522, aro LED de 12 LEDs (NeoPixel), servo motor.
 *
 * IMPORTANTE: las credenciales Wi-Fi están en "secrets.h" (no se sube al repo).
 * Copia secrets.example.h a secrets.h y coloca tu SSID y contraseña.
 * El ESP32 solo trabaja en 2.4 GHz: activa esa banda en el hotspot del celular.
 */

#include <WiFi.h>
#include <WebServer.h>
#include <SPI.h>
#include <MFRC522.h>
#include <ESP32Servo.h>
#include <Adafruit_NeoPixel.h>

#include "secrets.h"

// ---------------- Pines (ajústalos a tu placa) ----------------
#define PIN_RC522_SS   5
#define PIN_RC522_RST  4
#define PIN_LED_RING   13
#define PIN_SERVO      14
#define NUM_LEDS       12

#define SERVO_CERRADO  0
#define SERVO_ABIERTO  90
#define AUTO_CLOSE_MS  10000UL

// Punto de acceso propio de la placa: permite controlarla aunque el hotspot
// del teléfono no tenga internet o el ESP32 no logre unirse a la red.
const char* AP_SSID = "ESP32-ACCESO";
const char* AP_PASS = "acceso2026";

const char* FW_VERSION = "v1.4.2-esp32s";

MFRC522 rfid(PIN_RC522_SS, PIN_RC522_RST);
WebServer server(80);
Servo barrera;
Adafruit_NeoPixel ring(NUM_LEDS, PIN_LED_RING, NEO_GRB + NEO_KHZ800);

// ---------------- Estado global ----------------
bool barreraAbierta = false;
unsigned long autoCloseAt = 0;
String ultimoUid = "";
String ultimoResultado = "Sin lecturas";

// Sensores autorizados (UID del RC522: HEX sin separadores). activo=false => denegado.
struct SensorAutorizado {
  const char* uid;
  bool activo;
  const char* usuario;
};

SensorAutorizado autorizados[] = {
  {"A1B2C34D", true,  "Daniel Restrepo"},
  {"E5F6078A", true,  "Sofia Munoz"},
  {"44556677", true,  "Camila Rojas"},
  {"55667788", false, "Jorge Cortes"},
  {"9F8E7D6C", false, "Daniel Restrepo"},
  {"11223344", false, "Sofia Munoz"}
};
const int TOTAL_AUTORIZADOS = sizeof(autorizados) / sizeof(autorizados[0]);

// ---------------- LED / barrera ----------------
void setLed(uint8_t r, uint8_t g, uint8_t b) {
  for (int i = 0; i < NUM_LEDS; i++) {
    ring.setPixelColor(i, ring.Color(r, g, b));
  }
  ring.show();
}

void abrirBarrera(bool manual) {
  barrera.write(SERVO_ABIERTO);
  barreraAbierta = true;
  if (manual) {
    autoCloseAt = 0;
    setLed(0, 0, 255);       // azul: control manual desde la app
  } else {
    autoCloseAt = millis() + AUTO_CLOSE_MS;  // cierre automático a los 10 s
    setLed(0, 255, 0);       // verde: acceso permitido
  }
}

void cerrarBarrera() {
  barrera.write(SERVO_CERRADO);
  barreraAbierta = false;
  autoCloseAt = 0;
  setLed(0, 0, 0);
}

// ---------------- Lógica RFID ----------------
String normalizarUid(String uid) {
  uid.replace(":", "");
  uid.replace(" ", "");
  uid.toUpperCase();
  return uid;
}

void procesarUid(String uid) {
  uid = normalizarUid(uid);
  ultimoUid = uid;

  bool permitido = false;
  String usuario = "Desconocido";

  for (int i = 0; i < TOTAL_AUTORIZADOS; i++) {
    if (uid.equalsIgnoreCase(autorizados[i].uid)) {
      permitido = autorizados[i].activo;
      usuario = autorizados[i].usuario;
      break;
    }
  }

  if (permitido) {
    ultimoResultado = "PERMITIDO";
    abrirBarrera(false);
    Serial.printf("[RFID] UID %s -> PERMITIDO (%s)\n", uid.c_str(), usuario.c_str());
  } else {
    ultimoResultado = "DENEGADO";
    setLed(255, 0, 0);       // rojo: acceso denegado
    Serial.printf("[RFID] UID %s -> DENEGADO\n", uid.c_str());
  }
}

// ---------------- Wi-Fi ----------------
void conectarWiFi() {
  // AP + STA simultáneo: la placa crea su propia red "ESP32-ACCESO" y, si
  // puede, también se une al hotspot del teléfono.
  WiFi.mode(WIFI_AP_STA);
  WiFi.setSleep(false);
  WiFi.setHostname("esp32-acceso");

  WiFi.softAP(AP_SSID, AP_PASS);
  Serial.printf("[WiFi] Red propia: %s (clave %s) -> http://%s/\n",
                AP_SSID, AP_PASS, WiFi.softAPIP().toString().c_str());

  WiFi.begin(WIFI_SSID, WIFI_PASSWORD);

  Serial.printf("[WiFi] Conectando a \"%s\"", WIFI_SSID);
  unsigned long inicio = millis();
  while (WiFi.status() != WL_CONNECTED && millis() - inicio < 20000UL) {
    delay(500);
    Serial.print(".");
  }
  Serial.println();

  if (WiFi.status() == WL_CONNECTED) {
    Serial.printf("[WiFi] Conectado. IP: %s  RSSI: %d dBm\n",
                  WiFi.localIP().toString().c_str(), WiFi.RSSI());
  } else {
    Serial.println("[WiFi] No se pudo conectar. Verifica SSID/clave y que el hotspot sea 2.4 GHz.");
  }
}

// ---------------- HTTP ----------------
void handleRoot() {
  server.send(200, "text/plain",
    "Control de Acceso SGR - ESP32-S 30P\n"
    "GET /estado\nGET /abrir\nGET /cerrar\nGET /uid?uid=AA:BB:CC:DD\n");
}

void handleEstado() {
  String ip = (WiFi.status() == WL_CONNECTED) ? WiFi.localIP().toString() : "0.0.0.0";
  String json = "{";
  json += "\"success\":true";
  json += ",\"placa\":\"ESP32-S 30P Expansive Board\"";
  json += ",\"firmware\":\"" + String(FW_VERSION) + "\"";
  json += ",\"wifi\":\"" + String(WIFI_SSID) + "\"";
  json += ",\"ip\":\"" + ip + "\"";
  json += ",\"apSsid\":\"" + String(AP_SSID) + "\"";
  json += ",\"apIp\":\"" + WiFi.softAPIP().toString() + "\"";
  json += ",\"rssi\":" + String(WiFi.RSSI());
  json += ",\"barrera\":\"";
  json += barreraAbierta ? "ABIERTA" : "CERRADA";
  json += "\",\"ultimoUid\":\"" + ultimoUid + "\"";
  json += ",\"ultimoResultado\":\"" + ultimoResultado + "\"";
  json += "}";
  server.send(200, "application/json", json);
}

void handleAbrir() {
  abrirBarrera(true);
  ultimoResultado = "APERTURA_MANUAL";
  server.send(200, "application/json", "{\"success\":true,\"barrera\":\"ABIERTA\"}");
}

void handleCerrar() {
  cerrarBarrera();
  ultimoResultado = "CIERRE_MANUAL";
  server.send(200, "application/json", "{\"success\":true,\"barrera\":\"CERRADA\"}");
}

void handleUid() {
  if (!server.hasArg("uid")) {
    server.send(200, "application/json", "{\"success\":false,\"mensaje\":\"Falta uid\"}");
    return;
  }
  procesarUid(server.arg("uid"));
  String json = "{\"success\":true,\"uid\":\"" + ultimoUid +
                "\",\"resultado\":\"" + ultimoResultado + "\"}";
  server.send(200, "application/json", json);
}

// ---------------- Arduino ----------------
void setup() {
  Serial.begin(115200);
  delay(200);

  ring.begin();
  ring.setBrightness(80);
  setLed(0, 0, 0);

  barrera.attach(PIN_SERVO);
  cerrarBarrera();

  SPI.begin();
  rfid.PCD_Init();

  conectarWiFi();

  server.on("/", handleRoot);
  server.on("/estado", handleEstado);
  server.on("/abrir", handleAbrir);
  server.on("/cerrar", handleCerrar);
  server.on("/uid", handleUid);
  server.begin();
  Serial.println("[HTTP] Servidor iniciado en puerto 80");
}

void loop() {
  server.handleClient();

  // Si el hotspot aún no estaba encendido, reintenta la conexión cada 10 s.
  static unsigned long ultimoIntentoWiFi = 0;
  if (WiFi.status() != WL_CONNECTED && millis() - ultimoIntentoWiFi > 10000UL) {
    ultimoIntentoWiFi = millis();
    Serial.println("[WiFi] Reconectando...");
    WiFi.disconnect();
    WiFi.begin(WIFI_SSID, WIFI_PASSWORD);
  }

  if (barreraAbierta && autoCloseAt > 0 && millis() >= autoCloseAt) {
    cerrarBarrera();
    Serial.println("[Barrera] Cierre automático (10 s)");
  }

  if (!rfid.PICC_IsNewCardPresent() || !rfid.PICC_ReadCardSerial()) {
    return;
  }

  String uid = "";
  for (byte i = 0; i < rfid.uid.size; i++) {
    if (rfid.uid.uidByte[i] < 0x10) uid += "0";
    uid += String(rfid.uid.uidByte[i], HEX);
  }
  procesarUid(uid);

  rfid.PICC_HaltA();
  rfid.PCD_StopCrypto1();
}
