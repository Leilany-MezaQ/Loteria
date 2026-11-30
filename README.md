# Lotería - Práctica 2 (App teléfono - Servidor - TV) con WebSockets

```
 [Teléfono 1..6]  --WebSocket-->  [Servidor Node :8080]  --WebSocket-->  [TV (navegador)]
   app Android                     reparte tablas, canta                   gritón con voz, carta 3D,
   (Kotlin + Compose)              cartas, valida Lotería,                 marcador, celebración y podio
                                   lleva puntos y podio
```

## Reglas implementadas

- 3 a 6 jugadores. Cada uno recibe una **tabla 4x4** distinta (animación de reparto: las cartas salen del mazo y se voltean).
- El servidor canta una carta cada 5 s. **El Gritón** (personaje animado arriba de la pantalla) dice el verso y el nombre en voz alta (voz del teléfono y de la TV).
- Tocas la carta de tu tabla cuando ya salió: cae una **piedrita** animada y ganas **+10 puntos**.
  Si la carta no ha salido, la carta tiembla y no se marca.
- Cada jugador puede cantar **¡LOTERÍA!** dos veces por partida:
  - **Una LÍNEA** (fila, columna, diagonal, cuatro esquinas o centro 2x2): bono **+150 / +100 / +60...** según quién la cante primero.
  - **Una TABLA LLENA** (las 16 cartas): bono **+400 / +300 / +200...** según el orden.
  - Cantar **no te saca del juego**: después de tu línea sigues marcando para ir por la tabla llena.
  - Si gritas sin figura (o repites línea) el servidor lo rechaza y el gritón te dice "todavía no, compadre".
- La partida termina cuando se acaban las 54 cartas o cuando todos llenaron su tabla.
  **El podio (1º, 2º, 3º) se decide por puntos.** Empate: gana quien llenó la tabla antes.
- Al final: **podio animado** y tabla de puntos. El anfitrión regresa a todos a la sala.
- En el **lobby** cada jugador cambia su **nombre**, elige uno de **12 avatares** de cabeza grande (no se repiten)
  o **sube una foto** de su galería (se recorta cuadrada y se ve en todos los teléfonos y en la TV).
- Música de fondo: son mariachi original (trompetas, violines, vihuela y guitarrón), generada con `tools/musica_mariachi.py`.

## Voz del gritón (Fish Audio)

Las 54 cartas y las frases del juego (`tools/voz/guion.json`) se generan con tu voz de Fish Audio en **una sola llamada**
y se cortan solas en un audio por frase. Si todavía no las generas, la app y la TV usan la voz del sistema.

```cmd
cd tools\voz
pip install numpy
python generar_voces.py
```

Antes, copia tu `si.env` a `tools\voz` o a la raíz del repo (el script busca `*.env` en ambos lugares).


- La voz sale de `FISH_VOICE_ID` en tu `.env` (o `--voz <ID>`). La key nunca va en el código ni en git (`*.env` está en `.gitignore`).
- Al terminar imprime la duración de cada frase y marca las sospechosas. `--solo 17,linea` regenera solo esas.
- `--recortar` vuelve a cortar `guion_completo.wav` sin gastar créditos.
- Los audios quedan en `server/public/voice/` (TV) y `android-app/app/src/main/res/raw/voz_*.wav` (app). Recompila la app después.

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
server/public/cards|avatars|sfx|voice   cartas, avatares, efectos y voces del gritón
tools/                      generadores: voz (Fish Audio), música y avatares
android-app/app/src/main/java/com/loteria/app/
   MainActivity.kt          activity, audio según pantalla
   Audio.kt                 música, efectos (SoundPool) y voz del gritón (audios Fish o TextToSpeech)
   Photo.kt                 foto de galería -> avatar JPEG 160x160
   GameViewModel.kt         cliente WebSocket (OkHttp) + estado del juego
   Screens.kt               conexión, sala (nombre/avatar), juego (reparto, tabla), celebración, podio
   Components.kt            gritón dibujado, botón 3D de Lotería, piedrita, puntos, confeti, cartas 3D
   Cards.kt                 cartas, avatares y figuras ganadoras
```

## Protocolo (JSON por WebSocket)

Cliente -> servidor: `join{role,name,avatar,photo?}`, `profile{name?,avatar?,photo?}`, `start`, `mark{card}`, `loteria`, `reset`

Servidor -> cliente:

| Mensaje   | Contenido                                                        |
|-----------|------------------------------------------------------------------|
| `welcome` | `{id}`                                                           |
| `lobby`   | `{state, players[{id,name,avatar,photo,host,score,line,full,place}], min, max}` |
| `photo`   | `{id, photo}` (data URL JPEG; vacío = quitó la foto)              |
| `start`   | `{board[16], players, firstMs}`                                  |
| `card`    | `{card, name, verse, n, ms}`                                     |
| `scores`  | `{players, who, delta}` (cada carta marcada)                     |
| `claim`   | `{id, name, avatar, photo, kind: line/full, order, pattern, bonus, score, players}` |
| `final`   | `{reason: deck/all, ranking}` (place = lugar por puntos)          |
| `toast` / `error` | `{msg}`                                                  |

El servidor es la autoridad: solo cuenta marcas de cartas que ya salieron y que están en la tabla del jugador,
ignora marcas repetidas y valida la figura (y que no la hayas cantado ya) antes de dar el bono.
