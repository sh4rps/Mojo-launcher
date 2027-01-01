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

# 2. Motion blur: movement-only directional shader, no feedback smear.
mb = os.path.join(rix, 'motionblur_src/motionblur.c')
if os.path.exists(mb):
    s = rd(mb)
    def _sub(t, o, n):
        assert o in t, 'motion blur source mismatch: ' + o[:60]
        return t.replace(o, n, 1)
    def _span(t, a, b, n):
        i = t.index(a); j = t.index(b, i) + len(b)
        return t[:i] + n + t[j:]
    s = _sub(s, r'''// generator. Right before the real swap the current back buffer is copied into a texture,
// the previous shown frame is blended into it (accumulation blur, mix factor = strength) at
// half resolution, and the result is drawn back into the back buffer. Strength 0 or the
// switch off leaves the frame completely untouched. The GL state touched here is saved and
// restored around every frame, and any GL error switches the effect off until the player
// toggles it again, so the game always keeps rendering.''', r'''// generator. Right before the real swap the current back buffer is copied into a texture
// and compared with the previous raw frame. Only pixels that moved are blurred, along the
// direction found by matching the previous frame. Static pixels (HUD, menus, text, still
// world) stay sharp, and the previous frame is stored raw (no feedback), so the image does
// not smear over time. Strength 0 or the switch off leaves the frame untouched. The GL state
// touched here is saved and restored around every frame, and any GL error switches the effect
// off until the player toggles it again, so the game always keeps rendering.''')
    s = _span(s, r'static const char MB_FS[] =', r'"}\n";', r'''static const char MB_FS[] =
"#version 150\n"
"in vec2 vUv;\n"
"out vec4 oColor;\n"
"uniform sampler2D uCur;\n"
"uniform sampler2D uPrev;\n"
"uniform float uMix;\n"
"uniform vec2 uTexel;\n"
"uniform float uRadius;\n"
"void main() {\n"
"    vec3 c = texture(uCur, vUv).rgb;\n"
"    vec3 p = texture(uPrev, vUv).rgb;\n"
"    float diff = distance(c, p);\n"
"    float motion = smoothstep(0.012, 0.090, diff);\n"
"    if (motion <= 0.001 || uMix <= 0.001) { oColor = vec4(c, 1.0); return; }\n"
"    vec2 dirs[8];\n"
"    dirs[0] = vec2(1.0, 0.0); dirs[1] = vec2(-1.0, 0.0);\n"
"    dirs[2] = vec2(0.0, 1.0); dirs[3] = vec2(0.0, -1.0);\n"
"    dirs[4] = vec2(0.7071, 0.7071); dirs[5] = vec2(-0.7071, 0.7071);\n"
"    dirs[6] = vec2(0.7071, -0.7071); dirs[7] = vec2(-0.7071, -0.7071);\n"
"    vec2 bestDir = vec2(0.0);\n"
"    float bestErr = diff;\n"
"    for (int i = 0; i < 8; i++) {\n"
"        vec3 q = texture(uPrev, vUv + dirs[i] * uRadius * uTexel).rgb;\n"
"        float e = distance(q, c);\n"
"        if (e < bestErr) { bestErr = e; bestDir = dirs[i]; }\n"
"    }\n"
"    vec3 blur = p;\n"
"    if (bestErr < diff) {\n"
"        vec3 sum = vec3(0.0);\n"
"        float wsum = 0.0;\n"
"        for (int j = -3; j <= 3; j++) {\n"
"            float t = float(j) / 3.0;\n"
"            float w = 1.0 - 0.5 * abs(t);\n"
"            sum += texture(uPrev, vUv + bestDir * (uRadius * t) * uTexel).rgb * w;\n"
"            wsum += w;\n"
"        }\n"
"        blur = sum / wsum;\n"
"    }\n"
"    oColor = vec4(mix(c, blur, clamp(uMix * motion, 0.0, 1.0)), 1.0);\n"
"}\n";''')
    s = _sub(s, r'    void (*Uniform1f)(mbi, mbf);', r'''    void (*Uniform1f)(mbi, mbf);
    void (*Uniform2f)(mbi, mbf, mbf);''')
    s = _sub(s, r'    MB_REQ(Uniform1f, "glUniform1f");', r'''    MB_REQ(Uniform1f, "glUniform1f");
    MB_REQ(Uniform2f, "glUniform2f");''')
    s = _sub(s, r'''    mbu acc[2];
    mbu fboAcc[2];''', r'''    mbu prevTex;
    mbu fboPrev;''')
    s = _sub(s, r'''    mbi uCur, uPrev, uMix;
    int slot;''', r'''    mbi uCur, uPrev, uMix, uTexel, uRadius;''')
    s = _sub(s, r'''        if (S.fboAcc[0]) G.DeleteFramebuffers(1, &S.fboAcc[0]);
        if (S.fboAcc[1]) G.DeleteFramebuffers(1, &S.fboAcc[1]);''', r'''        if (S.fboPrev) G.DeleteFramebuffers(1, &S.fboPrev);''')
    s = _sub(s, r'''        if (S.acc[0]) G.DeleteTextures(1, &S.acc[0]);
        if (S.acc[1]) G.DeleteTextures(1, &S.acc[1]);''', r'''        if (S.prevTex) G.DeleteTextures(1, &S.prevTex);''')
    s = _sub(s, r'    S.fboAcc[0] = S.fboAcc[1] = 0;', r'    S.fboPrev = 0;')
    s = _sub(s, r'    S.acc[0] = S.acc[1] = 0;', r'    S.prevTex = 0;')
    s = _sub(s, r'''    for (int i = 0; i < 2; i++) {
        S.acc[i] = make_texture(S.aw, S.ah);
        if (!S.acc[i]) return 0;
        S.fboAcc[i] = make_fbo(S.acc[i]);
        if (!S.fboAcc[i]) return 0;
    }''', r'''    S.prevTex = make_texture(w, h);
    if (!S.prevTex) return 0;
    S.fboPrev = make_fbo(S.prevTex);
    if (!S.fboPrev) return 0;''')
    s = _sub(s, r'''    S.uMix = G.GetUniformLocation(S.prog, "uMix");
    if (S.uCur < 0 || S.uPrev < 0 || S.uMix < 0) {''', r'''    S.uMix = G.GetUniformLocation(S.prog, "uMix");
    S.uTexel = G.GetUniformLocation(S.prog, "uTexel");
    S.uRadius = G.GetUniformLocation(S.prog, "uRadius");
    if (S.uCur < 0 || S.uPrev < 0 || S.uMix < 0 || S.uTexel < 0 || S.uRadius < 0) {''')
    s = _sub(s, r'''    S.have_prev = 0;
    S.slot = 0;
    return 1;''', r'''    S.have_prev = 0;
    return 1;''')
    s = _span(s, r'static void blend_pass', '\n// ---- public controls', r'''static void blend_pass(mbu cur, mbu prev, mbf mix, mbf radius, mbu fbo, int vw, int vh) {
    bind_tex(0, cur);
    bind_tex(1, prev);
    G.UseProgram(S.prog);
    G.Uniform1i(S.uCur, 0);
    G.Uniform1i(S.uPrev, 1);
    G.Uniform1f(S.uMix, mix);
    G.Uniform2f(S.uTexel, vw > 0 ? 1.0f / (mbf) vw : 0.0f, vh > 0 ? 1.0f / (mbf) vh : 0.0f);
    G.Uniform1f(S.uRadius, radius);
    G.BindFramebuffer(MB_FRAMEBUFFER, fbo);
    G.Viewport(0, 0, vw, vh);
    G.DrawArrays(MB_TRIANGLES, 0, 3);
}

static void draw_to_screen(mbu cur, mbu prev, mbf mix, mbf radius) {
    G.BindFramebuffer(MB_FRAMEBUFFER, 0);
    if (SV.has_draw_buffer && G.DrawBuffer) G.DrawBuffer(MB_BACK);
    blend_pass(cur, prev, mix, radius, 0, S.w, S.h);
}

static void store_prev(mbu cur) {
    blend_pass(cur, cur, 0.0f, 1.0f, S.fboPrev, S.w, S.h);
}

static void run_frame(int pct) {
    gl_save();
    clear_errors();
    begin_ops();

    int ok = capture_backbuffer();
    if (ok) {
        if (S.have_prev) {
            mbf mix = ((mbf) pct / 100.0f) * 0.45f;
            mbf radius = 1.5f + ((mbf) pct / 100.0f) * 2.5f;
            draw_to_screen(S.curTex, S.prevTex, mix, radius);
            if (G.GetError() != MB_NO_ERROR) S.failed = 1;
        }
        if (!S.failed) {
            store_prev(S.curTex);
            if (G.GetError() != MB_NO_ERROR) {
                S.failed = 1;
            } else {
                S.have_prev = 1;
            }
        }
    } else {
        S.failed = 1;
    }
    if (S.failed) {
        if (!S.msaa) LOGI("motion blur stopped after a GL error");
    }
    clear_errors();
    gl_restore();
}

// ---- public controls''')
    assert 'smoothstep(0.012, 0.090, diff)' in s and 'store_prev' in s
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
