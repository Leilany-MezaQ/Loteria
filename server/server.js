// Servidor de Loteria: WebSocket (telefonos + TV) y archivos estaticos de la TV.
// Reglas: tabla 4x4 por jugador, el servidor canta cartas, el jugador marca y grita "Loteria"
// al completar una figura. Se juegan 1er, 2do y 3er lugar; puntos por cada carta marcada + bono por lugar.
const http = require('http');
const fs = require('fs');
const path = require('path');
const os = require('os');
const { WebSocketServer } = require('ws');
const { NAMES, VERSES } = require('./cards');

const PORT = Number(process.env.PORT || 8080);
const DRAW_MS = Number(process.env.DRAW_MS || 5000);      // ms entre cartas
const FIRST_MS = Number(process.env.FIRST_MS || 5500);    // tiempo para la animacion de reparto
const PAUSE_MS = Number(process.env.PAUSE_MS || 4800);    // pausa al cantar Loteria (celebracion)
const MIN_PLAYERS = Number(process.env.MIN_PLAYERS || 3);
const MAX_PLAYERS = 6;
const TOTAL_CARDS = 54;
const BOARD_SIZE = 16;     // tabla 4x4
const AVATARS = 12;
const MARK_POINTS = 10;
const PLACE_BONUS = [300, 200, 100];

// ---------- figuras ganadoras (indices de la tabla 4x4) ----------
const PATTERNS = [];
for (let r = 0; r < 4; r++) PATTERNS.push([`Fila ${r + 1}`, [0, 1, 2, 3].map(c => r * 4 + c)]);
for (let c = 0; c < 4; c++) PATTERNS.push([`Columna ${c + 1}`, [0, 1, 2, 3].map(r => r * 4 + c)]);
PATTERNS.push(['Diagonal', [0, 5, 10, 15]], ['Diagonal', [3, 6, 9, 12]]);
PATTERNS.push(['Cuatro esquinas', [0, 3, 12, 15]], ['Centro', [5, 6, 9, 10]]);
PATTERNS.push(['Tabla llena', [...Array(16).keys()]]);

// ---------- HTTP estatico ----------
const PUBLIC = path.join(__dirname, 'public');
const MIME = { '.html': 'text/html; charset=utf-8', '.js': 'text/javascript', '.css': 'text/css',
  '.png': 'image/png', '.wav': 'audio/wav', '.svg': 'image/svg+xml' };
const server = http.createServer((req, res) => {
  let p;
  try { p = decodeURIComponent((req.url || '/').split('?')[0]); } catch { res.writeHead(400); return res.end(); }
  if (p === '/') p = '/index.html';
  const file = path.normalize(path.join(PUBLIC, p));
  if (!file.startsWith(PUBLIC + path.sep)) { res.writeHead(403); return res.end(); }
  fs.readFile(file, (err, data) => {
    if (err) { res.writeHead(404); return res.end('No encontrado'); }
    res.writeHead(200, { 'Content-Type': MIME[path.extname(file)] || 'application/octet-stream' });
    res.end(data);
  });
});

// ---------- estado ----------
const wss = new WebSocketServer({ server, maxPayload: 4096 });
const players = new Map(); // ws -> {id, name, avatar, board, marks:Set, score, place}
const tvs = new Set();
let phase = 'lobby'; // lobby | playing | finished
let called = [];
let deck = [];
let timer = null;
let nextId = 1;
let placesNeeded = 3;
let nextPlace = 1;

const shuffle = a => { a = a.slice(); for (let i = a.length - 1; i > 0; i--) { const j = Math.floor(Math.random() * (i + 1)); [a[i], a[j]] = [a[j], a[i]]; } return a; };
const allCards = () => Array.from({ length: TOTAL_CARDS }, (_, i) => i + 1);
const send = (ws, o) => { if (ws.readyState === 1) ws.send(JSON.stringify(o)); };
const broadcast = o => { for (const ws of players.keys()) send(ws, o); for (const ws of tvs) send(ws, o); };
const cleanName = n => String(n || '').replace(/[\u0000-\u001f<>]/g, '').trim().slice(0, 12) || 'Jugador';

function hostId() {
  let min = Infinity; for (const p of players.values()) min = Math.min(min, p.id);
  return min === Infinity ? -1 : min;
}
function publicPlayers() {
  const h = hostId();
  return [...players.values()].map(p => ({ id: p.id, name: p.name, avatar: p.avatar, host: p.id === h, score: p.score, place: p.place }));
}
function lobbyMsg() {
  return { t: 'lobby', state: phase, players: publicPlayers(), min: MIN_PLAYERS, max: MAX_PLAYERS };
}
function sendLobby() { broadcast(lobbyMsg()); }
function sendScores() { broadcast({ t: 'scores', players: publicPlayers() }); }

function pickAvatar(wanted, self) {
  const used = new Set([...players.values()].filter(p => p !== self).map(p => p.avatar));
  const w = Number(wanted);
  if (Number.isInteger(w) && w >= 0 && w < AVATARS && !used.has(w)) return w;
  if (self && !used.has(self.avatar)) return self.avatar;
  for (let i = 0; i < AVATARS; i++) if (!used.has(i)) return i;
  return 0;
}

function ranking() {
  return publicPlayers().sort((a, b) => {
    const pa = a.place || 99, pb = b.place || 99;
    return pa !== pb ? pa - pb : b.score - a.score;
  });
}

function resetToLobby() {
  clearTimeout(timer); timer = null;
  phase = 'lobby'; called = []; deck = []; nextPlace = 1;
  for (const p of players.values()) { p.board = []; p.marks = new Set(); p.score = 0; p.place = 0; }
  sendLobby();
}

function startGame() {
  phase = 'playing'; called = []; deck = shuffle(allCards()); nextPlace = 1;
  placesNeeded = Math.min(3, players.size);
  for (const p of players.values()) { p.score = 0; p.place = 0; p.marks = new Set(); p.board = shuffle(allCards()).slice(0, BOARD_SIZE); }
  const pub = publicPlayers();
  for (const [ws, p] of players) send(ws, { t: 'start', board: p.board, players: pub, firstMs: FIRST_MS, places: placesNeeded });
  for (const ws of tvs) send(ws, { t: 'start', players: pub, firstMs: FIRST_MS, places: placesNeeded });
  timer = setTimeout(draw, FIRST_MS);
}

function finish(reason) {
  phase = 'finished'; clearTimeout(timer); timer = null;
  broadcast({ t: 'final', reason, ranking: ranking() });
}

function draw() {
  if (phase !== 'playing') return;
  if (deck.length === 0) return finish('deck');
  const card = deck.pop();
  called.push(card);
  broadcast({ t: 'card', card, name: NAMES[card - 1], verse: VERSES[card - 1], n: called.length, ms: DRAW_MS });
  timer = setTimeout(draw, DRAW_MS);
}

function checkWin(p) {
  for (const [name, idx] of PATTERNS) if (idx.every(i => p.marks.has(p.board[i]))) return name;
  return null;
}

// ---------- conexiones ----------
wss.on('connection', ws => {
  ws.isAlive = true;
  ws.on('pong', () => { ws.isAlive = true; });

  ws.on('message', raw => {
    let m; try { m = JSON.parse(raw); } catch { return; }
    if (!m || typeof m !== 'object') return;
    const p = players.get(ws);

    if (m.t === 'join') {
      if (m.role === 'tv') {
        tvs.add(ws);
        send(ws, lobbyMsg());
        if (phase !== 'lobby') send(ws, { t: 'sync', phase, called, players: publicPlayers(), ranking: phase === 'finished' ? ranking() : null });
        return;
      }
      if (p) return;
      if (phase !== 'lobby') { send(ws, { t: 'error', msg: 'Hay una partida en curso. Espera a que termine.' }); return ws.close(); }
      if (players.size >= MAX_PLAYERS) { send(ws, { t: 'error', msg: 'La sala esta llena (maximo 6).' }); return ws.close(); }
      const np = { id: nextId++, name: cleanName(m.name), avatar: 0, board: [], marks: new Set(), score: 0, place: 0 };
      np.avatar = pickAvatar(m.avatar, null);
      players.set(ws, np);
      send(ws, { t: 'welcome', id: np.id, avatars: AVATARS });
      sendLobby();
      return;
    }

    if (!p) return;

    switch (m.t) {
      case 'profile':
        if (phase !== 'lobby') return;
        if (m.name !== undefined) p.name = cleanName(m.name);
        if (m.avatar !== undefined) p.avatar = pickAvatar(m.avatar, p);
        sendLobby();
        break;

      case 'start':
        if (phase !== 'lobby' || p.id !== hostId()) return;
        if (players.size >= MIN_PLAYERS) startGame();
        else send(ws, { t: 'toast', msg: `Se necesitan al menos ${MIN_PLAYERS} jugadores.` });
        break;

      case 'mark': {
        const c = Number(m.card);
        if (phase !== 'playing' || p.place || p.marks.has(c)) return;
        if (!called.includes(c) || !p.board.includes(c)) return;
        p.marks.add(c);
        p.score += MARK_POINTS;
        broadcast({ t: 'scores', players: publicPlayers(), who: p.id, delta: MARK_POINTS });
        break;
      }

      case 'loteria': {
        if (phase !== 'playing' || p.place) return;
        const pattern = checkWin(p);
        if (!pattern) {
          send(ws, { t: 'toast', msg: 'Todavia no tienes una figura completa.' });
          for (const tv of tvs) send(tv, { t: 'toast', msg: `${p.name} grito Loteria... y no era.` });
          return;
        }
        p.place = nextPlace++;
        const bonus = PLACE_BONUS[p.place - 1] || 0;
        p.score += bonus;
        clearTimeout(timer);
        broadcast({ t: 'claim', id: p.id, name: p.name, avatar: p.avatar, place: p.place, pattern, bonus,
          score: p.score, board: p.board, marks: [...p.marks], players: publicPlayers() });
        const remaining = [...players.values()].filter(x => !x.place).length;
        if (p.place >= placesNeeded || remaining === 0) timer = setTimeout(() => finish('podium'), PAUSE_MS);
        else timer = setTimeout(draw, PAUSE_MS);
        break;
      }

      case 'reset':
        if (phase === 'finished' && p.id === hostId()) resetToLobby();
        break;
    }
  });

  ws.on('close', () => {
    tvs.delete(ws);
    if (!players.has(ws)) return;
    players.delete(ws);
    if (players.size === 0) return resetToLobby();
    if (phase === 'playing') {
      if (players.size < 2 && MIN_PLAYERS > 1) return resetToLobby();
      placesNeeded = Math.min(placesNeeded, players.size);
      const remaining = [...players.values()].filter(x => !x.place).length;
      if (remaining === 0 || nextPlace > placesNeeded) return finish('podium');
    }
    sendLobby();
  });
});

setInterval(() => {
  for (const ws of wss.clients) {
    if (!ws.isAlive) { ws.terminate(); continue; }
    ws.isAlive = false; ws.ping();
  }
}, 15000);

server.listen(PORT, '0.0.0.0', () => {
  console.log('\n=== LOTERIA SERVER ===');
  for (const list of Object.values(os.networkInterfaces()))
    for (const i of list || []) if (i.family === 'IPv4' && !i.internal) {
      console.log(`Telefonos -> IP: ${i.address}   (puerto ${PORT})`);
      console.log(`TV        -> abre en el navegador: http://${i.address}:${PORT}`);
    }
  console.log(`Carta cada ${DRAW_MS / 1000}s | minimo ${MIN_PLAYERS} jugadores, maximo ${MAX_PLAYERS}\n`);
});
