"""
Voces del gritón con Fish Audio.

Genera TODO el guion (54 cartas + frases) en UNA sola llamada a la API, lo corta localmente
en un audio por frase y los copia a:
  - server/public/voice/<clave>.wav            (pantalla TV)
  - android-app/app/src/main/res/raw/voz_<clave>.wav   (app)

Uso (desde la carpeta tools/voz, con tu si.env aqui o en la raiz del repo):
  pip install numpy
  python generar_voces.py                 -> 1 llamada a Fish, corta e instala
  python generar_voces.py --recortar      -> NO llama a Fish: vuelve a cortar guion_completo.wav
  python generar_voces.py --solo 17,linea -> regenera SOLO esas frases (1 llamada por frase)
  python generar_voces.py --voz <ID>      -> usa otra voz (si no, FISH_VOICE_ID del .env)

La API key se lee de FISH_API_KEY en el .env; nunca se escribe en el codigo.
"""
import argparse, json, os, pathlib, struct, sys, urllib.request

try:
    import numpy as np
except ImportError:
    sys.exit("Falta numpy:  pip install numpy")

AQUI = pathlib.Path(__file__).resolve().parent
RAIZ = AQUI.parent.parent
TV_DIR = RAIZ / "server" / "public" / "voice"
APP_DIR = RAIZ / "android-app" / "app" / "src" / "main" / "res" / "raw"
COMPLETO = AQUI / "guion_completo.wav"
OUT_SR = 22050          # suficiente para voz y pesa la mitad
GAP_W = 0.5        # peso de lo largo de la pausa al elegir cortes (lo principal es la duracion esperada)
CIERRE = "... Y ya."    # frase centinela al final para que no se corte la ultima palabra


# ---------------------------------------------------------------- .env y API
def load_env():
    for carpeta in (AQUI, RAIZ, pathlib.Path.cwd()):
        for f in carpeta.glob("*.env"):
            for line in f.read_text(encoding="utf-8-sig").splitlines():
                if "=" in line and not line.strip().startswith("#"):
                    k, v = line.split("=", 1)
                    os.environ.setdefault(k.strip(), v.strip().strip('"'))


def tts(text, voz, speed, model):
    body = json.dumps({"text": text, "reference_id": voz, "format": "wav", "prosody": {"speed": speed}}).encode()
    req = urllib.request.Request(
        "https://api.fish.audio/v1/tts", data=body, method="POST",
        headers={"Authorization": f"Bearer {os.environ['FISH_API_KEY']}", "model": model,
                 "Content-Type": "application/json"})
    with urllib.request.urlopen(req, timeout=900) as r:
        return r.read()


# ---------------------------------------------------------------- WAV (sin confiar en el header)
def read_wav(data: bytes):
    """Lee PCM16 / float32. Ignora los tamaños del header (Fish manda un frame count falso)."""
    if data[:4] != b"RIFF" or data[8:12] != b"WAVE":
        raise ValueError("La respuesta no es WAV: " + data[:200].decode("utf-8", "replace"))
    pos, fmt, audio = 12, None, None
    while pos + 8 <= len(data):
        cid, size = data[pos:pos + 4], struct.unpack("<I", data[pos + 4:pos + 8])[0]
        if cid == b"fmt ":
            fmt = struct.unpack("<HHIIHH", data[pos + 8:pos + 24])
        if cid == b"data":
            audio = data[pos + 8:]                       # hasta el final del archivo
            break
        pos += 8 + size + (size & 1)
    tag, ch, sr, _, _, bits = fmt
    if bits == 16:
        x = np.frombuffer(audio[:len(audio) // 2 * 2], dtype="<i2").astype(np.float32) / 32768
    elif bits == 32 and tag == 3:
        x = np.frombuffer(audio[:len(audio) // 4 * 4], dtype="<f4").astype(np.float32)
    else:
        raise ValueError(f"Formato WAV no soportado ({bits} bits, tag {tag})")
    x = x[: len(x) // ch * ch].reshape(-1, ch).mean(axis=1)
    return x, sr


def write_wav(path, x, sr):
    pcm = (np.clip(x, -1, 1) * 32767).astype("<i2").tobytes()
    hdr = b"RIFF" + struct.pack("<I", 36 + len(pcm)) + b"WAVEfmt " + struct.pack("<IHHIIHH", 16, 1, 1, sr, sr * 2, 2, 16)
    path.write_bytes(hdr + b"data" + struct.pack("<I", len(pcm)) + pcm)


def resample(x, sr, to):
    if sr == to:
        return x
    n = int(len(x) * to / sr)
    return np.interp(np.linspace(0, len(x) - 1, n), np.arange(len(x)), x).astype(np.float32)


# ---------------------------------------------------------------- corte por silencios
def silencios(x, sr, min_ms=90):
    """Huecos de silencio [(inicio_s, fin_s)] usando energia en ventanas de 10 ms."""
    hop = sr // 100
    n = len(x) // hop
    rms = np.sqrt((x[: n * hop].reshape(n, hop) ** 2).mean(axis=1) + 1e-12)
    db = 20 * np.log10(rms)
    quiet = db < max(db.max() - 40, np.percentile(db, 8) + 6)
    gaps, i = [], 0
    while i < n:
        if quiet[i]:
            j = i
            while j < n and quiet[j]:
                j += 1
            if (j - i) * 10 >= min_ms:
                gaps.append((i / 100, j / 100))
            i = j
        else:
            i += 1
    return gaps, n / 100


def cortar(x, sr, textos):
    """
    Elige los cortes entre frases: de todos los silencios, los K-1 que mejor reparten el audio
    segun lo largo de cada texto (programacion dinamica). Asi una pausa dentro de un verso
    no se confunde con el cambio de frase.
    """
    gaps, total = silencios(x, sr)
    ini = gaps[0][1] if gaps and gaps[0][0] == 0 else 0.0
    fin = gaps[-1][0] if gaps and gaps[-1][1] >= total - 0.02 else total
    internos = [g for g in gaps if g[0] > ini and g[1] < fin]
    K = len(textos)
    if len(internos) < K - 1:
        sys.exit(f"Solo encontre {len(internos)} pausas para {K} frases. Revisa guion_completo.wav.")
    w = np.array([len(t) + 6 for t in textos], dtype=float)
    hablado = fin - ini
    esperado = hablado * w / w.sum()
    pts = [ini] + [(a + b) / 2 for a, b in internos] + [fin]
    largo = [0.0] + [min(b - a, 0.8) for a, b in internos] + [0.0]
    G = len(pts)
    INF = 1e18
    cost = np.full((K + 1, G), INF)
    prev = np.zeros((K + 1, G), dtype=int)
    cost[0][0] = 0
    for k in range(1, K + 1):
        e = esperado[k - 1]
        for j in range(1, G):
            if k == K and j != G - 1:
                continue
            best, arg = INF, 0
            for i in range(j):
                if cost[k - 1][i] >= INF:
                    continue
                d = pts[j] - pts[i]
                if d > e * 3:            # tramo demasiado largo: los i anteriores son peores
                    continue
                c = cost[k - 1][i] + ((d - e) / e) ** 2 - GAP_W * largo[j]
                if c < best:
                    best, arg = c, i
            cost[k][j], prev[k][j] = best, arg
    if cost[K][G - 1] >= INF:
        sys.exit("No pude alinear las frases con el audio.")
    cortes, j = [G - 1], G - 1
    for k in range(K, 0, -1):
        j = prev[k][j]
        cortes.append(j)
    cortes.reverse()
    gap_de = {round((a + b) / 2, 4): (a, b) for a, b in internos}
    segs = []
    for k in range(K):
        a, b = pts[cortes[k]], pts[cortes[k + 1]]
        a = gap_de.get(round(a, 4), (a, a))[1]      # empieza donde termina el silencio
        b = gap_de.get(round(b, 4), (b, b))[0]      # acaba donde empieza el silencio
        segs.append((a, b, esperado[k]))
    return segs


def recorte(x, sr, a, b):
    pad_a, pad_b = 0.06, 0.18
    i, j = max(0, int((a - pad_a) * sr)), min(len(x), int((b + pad_b) * sr))
    y = x[i:j].copy()
    f = min(len(y) // 4, int(0.012 * sr))
    if f > 0:
        y[:f] *= np.linspace(0, 1, f)
        y[-f:] *= np.linspace(1, 0, f)
    return y


# ---------------------------------------------------------------- instalar
def instalar(clave, y, sr):
    y = resample(y, sr, OUT_SR)
    TV_DIR.mkdir(parents=True, exist_ok=True)
    APP_DIR.mkdir(parents=True, exist_ok=True)
    write_wav(TV_DIR / f"{clave}.wav", y, OUT_SR)
    write_wav(APP_DIR / f"voz_{clave}.wav", y, OUT_SR)


def manifest():
    claves = sorted(p.stem for p in TV_DIR.glob("*.wav"))
    (TV_DIR / "manifest.json").write_text(json.dumps(claves), encoding="utf-8")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--voz", help="reference_id de la voz en Fish (por defecto FISH_VOICE_ID del .env)")
    ap.add_argument("--recortar", action="store_true", help="no llama a Fish, solo vuelve a cortar guion_completo.wav")
    ap.add_argument("--solo", help="claves a regenerar sueltas, separadas por coma (ej. 17,linea)")
    args = ap.parse_args()

    load_env()
    guion = json.loads((AQUI / "guion.json").read_text(encoding="utf-8"))
    voz = args.voz or os.environ.get("FISH_VOICE_ID")
    speed = float(os.environ.get("FISH_SPEED", "1.2"))
    model = os.environ.get("FISH_MODEL", "s2-pro")
    if not args.recortar:
        if "FISH_API_KEY" not in os.environ:
            sys.exit("No encontre FISH_API_KEY en tu .env")
        if not voz:
            sys.exit("Falta la voz: pon FISH_VOICE_ID en el .env o usa --voz <ID>")

    if args.solo:
        claves = [c.strip() for c in args.solo.split(",") if c.strip()]
        por_clave = {g["id"]: g["texto"] for g in guion}
        for c in claves:
            if c not in por_clave:
                sys.exit(f"No existe la clave {c}")
            x, sr = read_wav(tts(por_clave[c] + "\n\n" + CIERRE, voz, speed, model))
            seg = cortar(x, sr, [por_clave[c], CIERRE])[0]
            instalar(c, recorte(x, sr, seg[0], seg[1]), sr)
            print("listo:", c)
        manifest()
        return

    textos = [g["texto"] for g in guion] + [CIERRE]
    if not args.recortar:
        print(f"Generando {len(guion)} frases en una sola llamada (voz {voz}, velocidad {speed})...")
        COMPLETO.write_bytes(tts("\n\n".join(textos), voz, speed, model))
        print("guardado:", COMPLETO.name)
    elif not COMPLETO.exists():
        sys.exit("No existe guion_completo.wav; corre primero sin --recortar")

    x, sr = read_wav(COMPLETO.read_bytes())
    x = x / max(1e-6, np.abs(x).max()) * 0.95
    segs = cortar(x, sr, textos)
    raros = []
    for g, (a, b, e) in zip(guion, segs):        # el ultimo segmento ("Y ya") se descarta
        instalar(g["id"], recorte(x, sr, a, b), sr)
        d = b - a
        marca = ""
        if not 0.55 < d / e < 1.8:
            marca = "  <-- REVISAR"
            raros.append(g["id"])
        print(f"{g['id']:>10}  {d:5.2f}s (esperado ~{e:4.1f}s)  {g['texto'][:48]}{marca}")
    manifest()
    print(f"\n{len(guion)} audios en server/public/voice y android-app/.../res/raw")
    if raros:
        print("Escucha estas, pueden estar mal cortadas:", ", ".join(raros))
        print("Si estan mal: python generar_voces.py --solo " + ",".join(raros))


if __name__ == "__main__":
    main()
