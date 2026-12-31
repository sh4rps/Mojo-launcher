"""RixLauncher2: final polish after perf_motion.py (orange theme, motion blur smoothing, FPS fix).

usage: final_polish.py <aerix-source-dir> <rix-dir>
"""
import os, re, sys

src = sys.argv[1]
rix = sys.argv[2]

def rd(p):
    with open(p, 'r', encoding='utf-8', errors='ignore') as f:
        return f.read()

def wr(p, s):
    with open(p, 'w', encoding='utf-8') as f:
        f.write(s)

# 1. Forced 100 FPS+ GC pref must be a String, not a Boolean.
p = os.path.join(src, 'app_pojavlauncher/src/main/java/net/kdt/pojavlaunch/game/RixFpsBoost.kt')
if os.path.exists(p):
    s = rd(p)
    s = s.replace('putBoolean(AerixPerfTuner.PREF_GC_MODE, "pause")',
                  'putString(AerixPerfTuner.PREF_GC_MODE, "pause")')
    wr(p, s)

# 2. Motion blur: full-resolution accumulation + lighter, smoother blend.
mb = os.path.join(rix, 'motionblur_src/motionblur.c')
if os.path.exists(mb):
    s = rd(mb)
    s = s.replace('    S.aw = (w / 2 > 0) ? (w / 2) : 1;\n    S.ah = (h / 2 > 0) ? (h / 2) : 1;',
                  '    S.aw = (w > 0) ? w : 1;\n    S.ah = (h > 0) ? h : 1;')
    s = s.replace('((mbf) pct / 100.0f) * 0.85f', '((mbf) pct / 100.0f) * 0.45f')
    wr(mb, s)

# 3. Orange theme: recolour the blue/cyan palette in every generated source file.
colour_map = {
    '0x5519B5FF': '0x55FF8A00',
    '0x9919B5FF': '0x99FF8A00',
    '0xFF19B5FF': '0xFFFF8A00',
    '0xFF2AA9FF': '0xFFFF8A00',
    '0xFF2CE1FF': '0xFFFF9E33',
    '0xFF4FD8FF': '0xFFFFA333',
    '0xFF6FE4FF': '0xFFFFB366',
    '0x6633C8FF': '0x66FF8A00',
    '0xCC33C8FF': '0xCCFF8A00',
    '0xFF37DCEC': '0xFFFF9E33',
    '0xFF7F8CFF': '0xFFFFB366',
    '0xFF5B7BFF': '0xFFFF9E33',
    '0xFF91E9FF': '0xFFFFA333',
    '0xFF8DEFE0': '0xFFFF8A00',
    '0x668DEFE0': '0x66FF8A00',
    '0x5539C8C1': '0x55FF8A00',
    '0xFFC1B5FF': '0xFFFFB366',
    '0xFFC7DAFF': '0xFFFFE0C0',
    '0xFF8BA6D9': '0xFFFFC099',
    '0xFF7A71F5': '0xFFFF8A00',
    '0xFF070D16': '0xFF140C05',
    '0xFF0A1730': '0xFF2A1604',
    '0xFF040A18': '0xFF0C0602',
    '0xFF0B163A': '0xFF2A1604',
    '0xFF152454': '0xFF3A1E05',
    '0xFF0A1430': '0xFF221205',
    '0xFF224EA8': '0xFF8A4A00',
    '0xFF040A1C': '0xFF0D0703',
    '0xFF031024': '0xFF1A0D02',
    '0xFFE8FBFF': '0xFFFFF1E0',
    '0xFF07131D': '0xFF140C05',
    '0xFF06201D': '0xFF1A0D02',
}
keys = sorted(colour_map.keys(), key=len, reverse=True)
pat = re.compile('|'.join(re.escape(k) for k in keys), re.IGNORECASE)

def recolour_text(text):
    def repl(m):
        return colour_map[m.group(0).upper().replace('0X', '0x') if m.group(0).upper() in {k.upper() for k in colour_map} else m.group(0)]
    # case-insensitive map lookup
    def repl2(m):
        tok = m.group(0)
        for k, v in colour_map.items():
            if tok.lower() == k.lower():
                return v
        return tok
    return pat.sub(repl2, text)

for root, _, files in os.walk(src):
    for fn in files:
        if fn.endswith(('.kt', '.java', '.xml', '.gradle', '.properties')):
            p = os.path.join(root, fn)
            try:
                s = rd(p)
            except Exception:
                continue
            ns = recolour_text(s)
            if ns != s:
                wr(p, ns)

print('final polish applied')
