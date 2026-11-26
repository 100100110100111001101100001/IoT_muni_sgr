# Firmware ESP32-S 30P — Control de Acceso

Firmware del prototipo de control de acceso del condominio sobre la placa
**ESP32-S 30P Expansive Board** (compatible NodeMCU V3).

## Conexión Wi-Fi (hotspot del teléfono)

La placa se conecta al punto de acceso del celular en modo **STA**.

1. Copia `secrets.example.h` a `secrets.h`.
2. Completa tus credenciales:

   ```cpp
   #define WIFI_SSID     "redmi 15"
   #define WIFI_PASSWORD "TU_CLAVE"
   ```

   > `secrets.h` está en `.gitignore`: la contraseña **no** se publica en GitHub.
   > En este equipo ya quedó creado con el SSID `redmi 15`.

3. En el celular, activa el hotspot en **2.4 GHz** (el ESP32 no soporta 5 GHz).
   En Android suele estar en *Punto de acceso → Banda de AP → 2.4 GHz*.
4. El SSID distingue mayúsculas/minúsculas: debe coincidir exactamente con
   `WIFI_SSID`.

Al conectar, el monitor Serie muestra la IP asignada por el teléfono
(por ejemplo `192.168.43.100`). Desde otro dispositivo en la misma red puedes
probar:

```
http://<IP_ESP32>/estado
```

## Red propia de la placa (AP) y funcionamiento sin internet

La placa levanta siempre su propio punto de acceso, además de intentar unirse al
hotspot del teléfono:

- SSID: `ESP32-ACCESO`
- Clave: `acceso2026`
- IP: `http://192.168.4.1`

Si el teléfono no tiene internet o el hotspot no está disponible, conéctate a
`ESP32-ACCESO` y la app podrá hablar con la placa por REST igualmente (red local).

## Conexión con la app móvil (REST)

La pantalla **Control de Acceso** consume la API REST de la placa:

| Llamada de la app | Endpoint de la placa |
|---|---|
| Estado y barrera (cada 6 s) | `GET /estado` |
| Simular lectura RFID | `GET /uid?uid=...` |
| Botón Abrir barrera (servo) | `GET /abrir` |
| Botón Cerrar barrera (servo) | `GET /cerrar` |

La IP se configura en
`app/src/main/java/com/example/ejemplo1/network/Esp32Api.kt`
(`BASE_URL = "http://192.168.4.1"`). Si la placa se une al hotspot, cámbiala por
la IP que muestre el monitor Serie. Si la placa no responde, la app cae
automáticamente a **modo simulación local** y lo indica en pantalla.

## Librerías necesarias (Arduino IDE)

- Placa **ESP32 by Espressif Systems** (Gestor de placas).
- `MFRC522` (lector RFID).
- `Adafruit NeoPixel` (aro LED de 12 LEDs).
- `ESP32Servo` (servo motor).
- `WiFi` y `WebServer` vienen incluidas con el core ESP32.

## Conexiones sugeridas

| Componente        | Pin ESP32-S |
|-------------------|-------------|
| RC522 SS (SDA)    | GPIO 5      |
| RC522 RST         | GPIO 4      |
| RC522 SCK         | GPIO 18     |
| RC522 MISO        | GPIO 19     |
| RC522 MOSI        | GPIO 23     |
| Aro LED NeoPixel  | GPIO 13     |
| Servo barrera     | GPIO 14     |

Alimenta el servo y el aro LED con una fuente externa de 5 V y une las tierras
con la del ESP32.

## Endpoints HTTP

| Ruta                  | Acción |
|-----------------------|--------|
| `GET /estado`         | JSON con Wi-Fi, IP, RSSI, barrera y última lectura |
| `GET /abrir`          | Apertura manual de barrera (LED azul) |
| `GET /cerrar`         | Cierre manual de barrera |
| `GET /uid?uid=AA:BB`  | Simula una lectura RFID y aplica la validación |

## LED y barrera

- **Verde**: acceso permitido (barrera sube y baja sola a los 10 s).
- **Rojo**: acceso denegado.
- **Azul**: apertura manual desde la app.

## Flasheo

1. Arduino IDE → Herramientas → Placa → **ESP32 Dev Module**.
2. Abre `esp32_acceso.ino`.
3. Selecciona el puerto y presiona **Subir**.
4. Abre el Monitor Serie a **115200 baudios** para ver la IP asignada.
