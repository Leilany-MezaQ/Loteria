"""Son mariachi original (6/8 con sesquialtera) renderizado con GeneralUser GS."""
import numpy as np, tinysoundfont as tsf, wave, sys, random

SR = 44100
E8 = 0.155            # duracion de una corchea (s)
BAR = 6               # corcheas por compas
random.seed(7)

D_MAJOR = [2, 4, 6, 7, 9, 11, 13]  # D E F# G A B C#  (pc relativos a C)
def diatonic(n, steps):
    """Mueve la nota n 'steps' grados dentro de Re mayor."""
    scale = [m for m in range(24, 110) if m % 12 in {p % 12 for p in D_MAJOR}]
    if n not in scale:
        return n - 3
    return scale[scale.index(n) + steps]

N = {'A3':57,'B3':59,'C#4':61,'D4':62,'E4':64,'F#4':66,'G4':67,'A4':69,'B4':71,'C#5':73,'D5':74,'E5':76,
     'F#5':78,'G5':79,'A5':81,'B5':83,'C#6':85,'D6':86,'R':None}

def ph(s):
    out = []
    for tok in s.split():
        n, d = tok.split(':')
        out.append((N[n], int(d)))
    return out

A = ph("""A4:1 D5:1 F#5:1 A5:2 F#5:1  G5:1 F#5:1 E5:1 D5:3
          C#5:1 E5:1 G5:1 A5:2 G5:1  F#5:1 E5:1 D5:1 C#5:3
          E5:1 F#5:1 G5:1 B5:2 A5:1  A5:2 G5:1 F#5:2 E5:1
          F#5:2 D5:1 E5:2 C#5:1  D5:3 R:3""")
B = ph("""D5:1 G5:1 B5:1 D6:2 B5:1  A5:1 F#5:1 A5:1 D6:3
          C#6:1 B5:1 A5:1 G5:2 E5:1  F#5:3 D5:3
          G5:1 A5:1 B5:1 G5:2 B5:1  A5:2 F#5:1 D5:2 F#5:1
          E5:1 F#5:1 G5:1 E5:2 C#5:1  D5:3 R:3""")
PROG_A = ['D','D','A7','A7','A7','A7','D','D']
PROG_B = ['G','D','A7','D','G','D','A7','D']
CH = {'D':[50,57,62,66], 'G':[43,55,59,62], 'A7':[45,57,61,67]}   # (bajo, voces...)
ROOT = {'D':38, 'G':43, 'A7':45}
FIFTH = {'D':45, 'G':38, 'A7':40}

events = []  # (t, kind, ch, note, vel)
def note(t, ch, n, dur, vel):
    if n is None: return
    events.append((t, 1, ch, n, vel)); events.append((t + dur, 0, ch, n, 0))

def melody(t0, mel, ch, vel, harm=False, octave=0, legato=0.92):
    t = t0
    for n, d in mel:
        if n is not None:
            note(t, ch, n + octave, d * E8 * legato, vel + random.randint(-6, 6))
            if harm: note(t, ch + 1, diatonic(n, -2) + octave, d * E8 * legato, vel - 12)
        t += d * E8

def rhythm(t0, prog, start_bar=0):
    for i, c in enumerate(prog):
        t = t0 + i * BAR * E8
        bar = start_bar + i
        sesqui = bar % 2 == 1          # compas en 3/4
        accents = [0, 2, 4] if sesqui else [0, 3]
        hits = accents + ([1, 5] if not sesqui else [1, 3, 5])
        for h in sorted(set(hits)):
            strong = h in accents
            down = h % 2 == 0 or strong
            notes = CH[c][1:] if down else list(reversed(CH[c][1:]))
            for k, n in enumerate(notes):           # rasgueo
                note(t + h * E8 + k * 0.012, 3, n, E8 * (1.6 if strong else 0.8), 92 if strong else 62)
            note(t + h * E8 + 0.005, 4, n=notes[0] + 12, dur=E8 * 0.7, vel=70 if strong else 45)  # vihuela aguda
        # guitarron
        if sesqui:
            pat = [(0, ROOT[c]), (2, FIFTH[c]), (4, ROOT[c] + 12 if c != 'G' else ROOT[c])]
        else:
            pat = [(0, ROOT[c]), (3, FIFTH[c])]
        for h, n in pat:
            note(t + h * E8, 5, n, E8 * 1.8, 112)

PROGRAMS = {0: 56, 1: 56, 2: 40, 3: 24, 4: 24, 5: 32, 6: 40, 7: 46}
t = 0.0
bar = 0
# Intro: fanfarria de trompetas sobre D-A7-A7-D
intro = ph("A4:2 D5:1 F#5:3  E5:2 G5:1 E5:3  C#5:1 E5:1 A5:1 G5:2 E5:1  D5:6")
rhythm(t, ['D', 'A7', 'A7', 'D'], bar); melody(t, intro, 0, 108, harm=True); t += 4 * BAR * E8; bar += 4
# A: violines
rhythm(t, PROG_A, bar); melody(t, A, 2, 96); melody(t, A, 6, 84, octave=-12); t += 8 * BAR * E8; bar += 8
# A: trompetas + violines
rhythm(t, PROG_A, bar); melody(t, A, 0, 112, harm=True); melody(t, A, 2, 70); t += 8 * BAR * E8; bar += 8
# B: trompetas, arpa arpegiando
rhythm(t, PROG_B, bar); melody(t, B, 0, 112, harm=True)
for i, c in enumerate(PROG_B):
    for k, n in enumerate([CH[c][1] + 12, CH[c][2] + 12, CH[c][3] + 12, CH[c][2] + 24, CH[c][3] + 12, CH[c][1] + 12]):
        note(t + (i * BAR + k) * E8, 7, n, E8 * 1.5, 70)
t += 8 * BAR * E8; bar += 8
# B: violines + trompetas en tutti
rhythm(t, PROG_B, bar); melody(t, B, 2, 100); melody(t, B, 6, 88, octave=-12); melody(t, B, 0, 98, harm=True)
t += 8 * BAR * E8; bar += 8
# Remate: D - A7 (vuelve al inicio)
rhythm(t, ['D', 'A7'], bar)
melody(t, ph("D5:1 F#5:1 A5:1 D6:3  C#6:1 A5:1 G5:1 E5:1 C#5:1 A4:1"), 0, 110, harm=True)
t += 2 * BAR * E8
LOOP = t

s = tsf.Synth(samplerate=SR, gain=-4)
sf = s.sfload(sys.argv[1])
for ch, pg in PROGRAMS.items():
    s.program_select(ch, sf, 0, pg)
pans = {0: 50, 1: 78, 2: 30, 3: 64, 4: 70, 5: 64, 6: 40, 7: 90}
for ch, p in pans.items():
    s.control_change(ch, 10, p)
    s.control_change(ch, 91, 50)  # reverb send

events.sort(key=lambda e: (e[0], e[1]))
total = LOOP + 2.5
chunks, cur = [], 0
for tt, kind, ch, n, v in events + [(total, -1, 0, 0, 0)]:
    smp = int(tt * SR)
    if smp > cur:
        chunks.append(np.frombuffer(s.generate(smp - cur), dtype=np.float32).copy()); cur = smp
    if kind == 1: s.noteon(ch, n, v)
    elif kind == 0: s.noteoff(ch, n)
audio = np.concatenate(chunks).reshape(-1, 2)
L = int(LOOP * SR)
loop = audio[:L].copy()
tail = audio[L:]
loop[:len(tail)] += tail            # la cola de la reverb cae sobre el inicio -> loop sin corte
peak = np.abs(loop).max()
loop = loop / peak * 0.89
pcm = (loop * 32767).astype('<i2')
with wave.open(sys.argv[2], 'wb') as w:
    w.setnchannels(2); w.setsampwidth(2); w.setframerate(SR); w.writeframes(pcm.tobytes())
print(f"loop {LOOP:.1f}s -> {sys.argv[2]}")
