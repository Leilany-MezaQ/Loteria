"""
Busca voces de gritón en Fish Audio y genera una muestra corta de cada una para que elijas.

Uso (en tools/voz, con tu si.env aqui o en la raiz del repo):
  python buscar_voces.py                  -> busca, toma las 6 mas usadas y genera muestras
  python buscar_voces.py --max 10         -> mas candidatas
  python buscar_voces.py --ids ID1,ID2    -> solo prueba esas voces (no busca)

Deja los audios en tools/voz/muestras/ y la lista en muestras/voces.txt.
Escoge la que te guste y corre:  python generar_voces.py --voz <ID>
Cada muestra es una frase corta: cuesta muy poco.
"""
import argparse, json, os, pathlib, re, sys, urllib.parse, urllib.request

AQUI = pathlib.Path(__file__).resolve().parent
RAIZ = AQUI.parent.parent
OUT = AQUI / "muestras"
BUSQUEDAS = ["loteria", "mexicano", "locutor mexicano", "ranchero", "narrador mexicano", "señor mexicano", "charro", "feria"]
MUESTRA = ("¡Se va y se corre con... el gallo! El que le cantó a San Pedro, no le volverá a cantar. "
           "¡La rosa! ¡Lotería!\n\n... Y ya.")


def load_env():
    for carpeta in (AQUI, RAIZ, pathlib.Path.cwd()):
        for f in carpeta.glob("*.env"):
            for line in f.read_text(encoding="utf-8-sig").splitlines():
                if "=" in line and not line.strip().startswith("#"):
                    k, v = line.split("=", 1)
                    os.environ.setdefault(k.strip(), v.strip().strip('"'))


def api(path, body=None):
    headers = {"Authorization": f"Bearer {os.environ['FISH_API_KEY']}"}
    data = None
    if body is not None:
        data = json.dumps(body).encode()
        headers.update({"Content-Type": "application/json", "model": os.environ.get("FISH_MODEL", "s2-pro")})
    req = urllib.request.Request("https://api.fish.audio" + path, data=data, headers=headers,
                                 method="POST" if body is not None else "GET")
    with urllib.request.urlopen(req, timeout=120) as r:
        return r.read()


def buscar(maximo):
    vistas = {}
    for q in BUSQUEDAS:
        params = urllib.parse.urlencode({"title": q, "page_size": 20, "sort_by": "task_count"})
        try:
            items = json.loads(api(f"/model?{params}")).get("items", [])
        except Exception as e:
            print(f"  (busqueda '{q}' fallo: {e})")
            continue
        for it in items:
            langs = [str(l).lower() for l in it.get("languages", [])]
            if langs and not any(l.startswith("es") for l in langs):
                continue
            vistas[it["_id"]] = it
        print(f"  '{q}': {len(items)} resultados")
    orden = sorted(vistas.values(), key=lambda it: it.get("task_count", 0), reverse=True)
    return orden[:maximo]


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--max", type=int, default=6)
    ap.add_argument("--ids", help="IDs de voces separados por coma (salta la busqueda)")
    args = ap.parse_args()
    load_env()
    if "FISH_API_KEY" not in os.environ:
        sys.exit("No encontre FISH_API_KEY en tu .env")

    if args.ids:
        voces = [{"_id": i.strip(), "title": i.strip()} for i in args.ids.split(",") if i.strip()]
    else:
        print("Buscando voces en español...")
        voces = buscar(args.max)
        if not voces:
            sys.exit("No encontre voces. Prueba con --ids y pega IDs de https://fish.audio")

    OUT.mkdir(exist_ok=True)
    speed = float(os.environ.get("FISH_SPEED", "1.2"))
    lista = []
    for n, v in enumerate(voces, 1):
        nombre = re.sub(r"[^A-Za-z0-9]+", "_", v.get("title", ""))[:30].strip("_") or "voz"
        archivo = OUT / f"{n:02d}_{nombre}.wav"
        try:
            audio = api("/v1/tts", {"text": MUESTRA, "reference_id": v["_id"], "format": "wav", "prosody": {"speed": speed}})
            archivo.write_bytes(audio)
            estado = "ok"
        except Exception as e:
            estado = f"error: {e}"
        linea = f"{n:02d}  {v['_id']}  {v.get('title', '')}  (usos: {v.get('task_count', '?')})  -> {estado}"
        print(linea)
        lista.append(linea + f"\n    https://fish.audio/m/{v['_id']}/")
    (OUT / "voces.txt").write_text("\n".join(lista), encoding="utf-8")
    print(f"\nEscucha las muestras en {OUT}")
    print("Cuando elijas:  python generar_voces.py --voz <ID>")


if __name__ == "__main__":
    main()
