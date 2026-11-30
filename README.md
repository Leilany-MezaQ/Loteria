# Lotería - Práctica 2 (App teléfono - Servidor - TV) con WebSockets

```
 [Teléfono 1..6]  --WebSocket-->  [Servidor Node :8080]  --WebSocket-->  [TV (navegador)]
   app Android                     reparte tablas, canta                   gritón con voz, carta 3D,
   (Kotlin + Compose)              cartas, valida Lotería,                 marcador, celebración y podio
                                   lleva puntos y lugares
```

## Reglas implementadas

- 3 a 6 jugadores. Cada uno recibe una **tabla 4x4** distinta (animación de reparto: las cartas salen del mazo y se voltean).
- El servidor canta una carta cada 5 s. **El Gritón** (personaje animado arriba de la pantalla) dice el verso y el nombre en voz alta (voz del teléfono y de la TV).
- Tocas la carta de tu tabla cuando ya salió: cae una **piedrita** animada y ganas **+10 puntos**.
  Si la carta no ha salido, la carta tiembla y no se marca.
- Figuras válidas: **fila, columna, diagonal, cuatro esquinas, centro (2x2) o tabla llena**.
  Cuando completas una, la figura brilla en dorado y el botón **¡LOTERÍA!** late.
- Al gritar Lotería el servidor valida. Si es válida, todos ven la celebración y se asigna lugar:
  - **1er lugar: +300**, **2do lugar: +200**, **3er lugar: +100**.
  - El juego sigue hasta tener 1º, 2º y 3º (o hasta que se acaben las 54 cartas). Quien ya tiene lugar queda en espera.
- Al final: **podio animado** y tabla de puntos. El anfitrión regresa a todos a la sala.
- En el **lobby** cada jugador cambia su **nombre** y **avatar** (12 avatares hechos con tus cartas; no se repiten).

---

## Paso 1. Servidor + TV (en la laptop)

Requiere **Node.js 18 o superior** (https://nodejs.org). Abre una terminal en la carpeta `server`:

```bash
cd server
npm install
npm start
```

La consola imprime algo como:

```
Telefonos -> IP: 192.168.1.20   (puerto 8080)
TV        -> abre en el navegador: http://192.168.1.20:8080
```

- **TV**: abre esa URL en el navegador de la TV (o conecta la laptop a la TV por HDMI y ábrela ahí).
  Haz clic en **"Toca aquí para activar sonido y voz"** (los navegadores no dejan sonar audio sin un clic).
- **Firewall de Windows**: la primera vez acepta "Permitir acceso" para Node.js en redes privadas, o en PowerShell como administrador:

```powershell
netsh advfirewall firewall add rule name="Loteria" dir=in action=allow protocol=TCP localport=8080
```

Variables opcionales:

| Variable      | Default | Para qué                                        |
|---------------|---------|-------------------------------------------------|
| `PORT`        | 8080    | Puerto                                          |
| `DRAW_MS`     | 5000    | Milisegundos entre cartas                       |
| `MIN_PLAYERS` | 3       | Mínimo para iniciar (pon 1 para probar solo)    |
| `FIRST_MS`    | 5500    | Tiempo de la animación de reparto               |
| `PAUSE_MS`    | 4800    | Pausa de la celebración cuando alguien gana     |

Para probar con **un solo teléfono**:

```bash
# Linux / macOS
MIN_PLAYERS=1 DRAW_MS=3000 npm start
```

```powershell
# Windows PowerShell
$env:MIN_PLAYERS=1; $env:DRAW_MS=3000; npm start
```

## Paso 2. App Android (Android Studio)

1. Android Studio -> **File > Open** -> selecciona la carpeta **`android-app`** (no la raíz del zip).
2. Espera el **Gradle Sync** (descarga dependencias). Si sugiere actualizar AGP/Gradle, puedes aceptar.
3. Conecta un teléfono (Ajustes > Opciones de desarrollador > **Depuración USB**) y pulsa **Run ▶**.
4. Para los demás teléfonos: **Build > Build App Bundle(s) / APK(s) > Build APK(s)** y pasa el archivo
   `android-app/app/build/outputs/apk/debug/app-debug.apk` (WhatsApp, cable, Drive) e instálalo, o repite Run con cada teléfono.
5. **Todos los teléfonos, la laptop y la TV en la misma red Wi-Fi.**
6. En la app: escribe tu nombre y la IP que imprimió el servidor -> **JUGAR**.
   (En el emulador usa `10.0.2.2` como IP.)
7. En la sala cambia tu nombre/avatar. El primero en entrar es el **anfitrión**: con 3 a 6 jugadores pulsa **EMPEZAR**.

Si el gritón no habla en el teléfono: Ajustes > Accesibilidad (o Sistema) > **Salida de texto a voz**, elige
"Servicios de voz de Google" e instala el idioma **Español**. Hay botón para silenciar voz y música dentro del juego.

## Jugar desde redes distintas (opcional)

Por defecto todos deben estar en la misma red (la IP 192.168.x.x es privada). Opciones:

1. **Hotspot**: un celular comparte datos; laptop y teléfonos se conectan a él (misma red, sin cambios).
2. **Túnel** (cada quien en su red/datos). Con el servidor corriendo, en otra terminal:

```bash
cloudflared tunnel --url http://localhost:8080
```

   Da una URL tipo `https://algo.trycloudflare.com`: ábrela en la TV y escríbela en la app
   (en el campo "IP o URL del servidor"). La app usa `wss://` automáticamente. ngrok funciona igual.
3. **Nube** (Render / Railway / Fly.io): sube la carpeta `server` y usa la URL que te den.

## Estructura

```
server/server.js            lógica del juego (tablas, figuras, puntos, lugares) + WebSocket + hosting de la TV
server/cards.js             nombres y versos de las 54 cartas
server/public/index.html    pantalla TV (gritón con voz, marcador, celebración, podio)
server/public/cards|avatars|sfx   imágenes de cartas, avatares y efectos de sonido
android-app/app/src/main/java/com/loteria/app/
   MainActivity.kt          activity, audio según pantalla
   Audio.kt                 música, efectos (SoundPool) y voz del gritón (TextToSpeech)
   GameViewModel.kt         cliente WebSocket (OkHttp) + estado del juego
   Screens.kt               conexión, sala (nombre/avatar), juego (reparto, tabla), celebración, podio
   Components.kt            gritón dibujado, botón 3D de Lotería, piedrita, puntos, confeti, cartas 3D
   Cards.kt                 cartas, avatares y figuras ganadoras
```

## Protocolo (JSON por WebSocket)

Cliente -> servidor: `join{role,name,avatar}`, `profile{name?,avatar?}`, `start`, `mark{card}`, `loteria`, `reset`

Servidor -> cliente:

| Mensaje   | Contenido                                                        |
|-----------|------------------------------------------------------------------|
| `welcome` | `{id}`                                                           |
| `lobby`   | `{state, players[{id,name,avatar,host,score,place}], min, max}`  |
| `start`   | `{board[16], players, firstMs, places}`                          |
| `card`    | `{card, name, verse, n, ms}`                                     |
| `scores`  | `{players, who, delta}` (cada carta marcada)                     |
| `claim`   | `{id, name, avatar, place, pattern, bonus, score, players}`      |
| `final`   | `{reason: podium/deck, ranking}`                                 |
| `toast` / `error` | `{msg}`                                                  |

El servidor es la autoridad: solo cuenta marcas de cartas que ya salieron y que están en la tabla del jugador,
ignora marcas repetidas y valida la figura antes de dar un lugar.
