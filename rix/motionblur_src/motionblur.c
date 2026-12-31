// RixLauncher2 built-in motion blur - native GL engine.
//
// Linked into the bundled libglfw.so and hooked from glfwSwapBuffers, like the frame
// generator. Right before the real swap the current back buffer is copied into a texture,
// the previous shown frame is blended into it (accumulation blur, mix factor = strength) at
// half resolution, and the result is drawn back into the back buffer. Strength 0 or the
// switch off leaves the frame completely untouched. The GL state touched here is saved and
// restored around every frame, and any GL error switches the effect off until the player
// toggles it again, so the game always keeps rendering.

#include "motionblur.h"

#include <android/log.h>
#include <jni.h>
#include <stdatomic.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#define LOG_TAG "RixMotionBlur"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

typedef unsigned int mbu;
typedef int mbi;
typedef float mbf;
typedef unsigned char mbb;

// ---- GL constants (no GL headers, same style as the frame generator) ----------------------
#define MB_NO_ERROR 0u
#define MB_TRIANGLES 0x0004u
#define MB_LINEAR 0x2601u
#define MB_TEXTURE_2D 0x0DE1u
#define MB_UNSIGNED_BYTE 0x1401u
#define MB_COLOR_BUFFER_BIT 0x00004000u
#define MB_BACK 0x0405u
#define MB_TEXTURE_MAG_FILTER 0x2800u
#define MB_TEXTURE_MIN_FILTER 0x2801u
#define MB_TEXTURE_WRAP_S 0x2802u
#define MB_TEXTURE_WRAP_T 0x2803u
#define MB_CLAMP_TO_EDGE 0x812Fu
#define MB_RGBA 0x1908u
#define MB_RGBA8 0x8058u
#define MB_FRAGMENT_SHADER 0x8B30u
#define MB_VERTEX_SHADER 0x8B31u
#define MB_COMPILE_STATUS 0x8B81u
#define MB_LINK_STATUS 0x8B82u
#define MB_FRAMEBUFFER 0x8D40u
#define MB_READ_FRAMEBUFFER 0x8CA8u
#define MB_DRAW_FRAMEBUFFER 0x8CA9u
#define MB_COLOR_ATTACHMENT0 0x8CE0u
#define MB_FRAMEBUFFER_COMPLETE 0x8CD5u
#define MB_TEXTURE0 0x84C0u
#define MB_ARRAY_BUFFER 0x8892u
#define MB_STATIC_DRAW 0x88E4u
#define MB_CURRENT_PROGRAM 0x8B8Du
#define MB_VERTEX_ARRAY_BINDING 0x85B5u
#define MB_ARRAY_BUFFER_BINDING 0x8894u
#define MB_ACTIVE_TEXTURE 0x84E0u
#define MB_TEXTURE_BINDING_2D 0x8069u
#define MB_VIEWPORT 0x0BA2u
#define MB_SCISSOR_BOX 0x0C10u
#define MB_COLOR_WRITEMASK 0x0C23u
#define MB_DRAW_FRAMEBUFFER_BINDING 0x8CA6u
#define MB_READ_FRAMEBUFFER_BINDING 0x8CAAu
#define MB_DRAW_BUFFER 0x0C01u
#define MB_READ_BUFFER 0x0C02u
#define MB_SAMPLER_BINDING 0x8919u
#define MB_SAMPLES 0x80A9u
#define MB_MAX_TEXTURE_SIZE 0x0D33u
#define MB_NEAREST 0x2600u
#define MB_FLOAT 0x1406u

static const mbu kCaps[] = {
    0x0BE2u, // GL_BLEND
    0x0B71u, // GL_DEPTH_TEST
    0x0B44u, // GL_CULL_FACE
    0x0C11u, // GL_SCISSOR_TEST
    0x0B90u, // GL_STENCIL_TEST
    0x0BD0u, // GL_DITHER
    0x8037u, // GL_POLYGON_OFFSET_FILL
    0x8DB9u, // GL_FRAMEBUFFER_SRGB
    0x8C89u, // GL_RASTERIZER_DISCARD
    0x809Eu, // GL_SAMPLE_ALPHA_TO_COVERAGE
    0x80A0u, // GL_SAMPLE_COVERAGE
    0x0BF2u, // GL_COLOR_LOGIC_OP
};
#define MB_CAP_COUNT ((int) (sizeof(kCaps) / sizeof(kCaps[0])))

static const char MB_VS[] =
"#version 150\n"
"in vec2 aPos;\n"
"out vec2 vUv;\n"
"void main() {\n"
"    vUv = aPos * 0.5 + 0.5;\n"
"    gl_Position = vec4(aPos, 0.0, 1.0);\n"
"}\n";

static const char MB_FS[] =
"#version 150\n"
"in vec2 vUv;\n"
"out vec4 oColor;\n"
"uniform sampler2D uCur;\n"
"uniform sampler2D uPrev;\n"
"uniform float uMix;\n"
"void main() {\n"
"    vec4 c = texture(uCur, vUv);\n"
"    vec4 p = texture(uPrev, vUv);\n"
"    oColor = vec4(mix(c.rgb, p.rgb, uMix), 1.0);\n"
"}\n";

// ---- GL entry points of the active renderer ------------------------------------------------
typedef struct {
    mbu (*GetError)(void);
    void (*GetIntegerv)(mbu, mbi*);
    void (*GetBooleanv)(mbu, mbb*);
    mbb (*IsEnabled)(mbu);
    void (*Enable)(mbu);
    void (*Disable)(mbu);
    void (*Viewport)(mbi, mbi, mbi, mbi);
    void (*Scissor)(mbi, mbi, mbi, mbi);
    void (*ColorMask)(mbb, mbb, mbb, mbb);
    void (*ActiveTexture)(mbu);
    void (*BindTexture)(mbu, mbu);
    void (*GenTextures)(mbi, mbu*);
    void (*DeleteTextures)(mbi, const mbu*);
    void (*TexImage2D)(mbu, mbi, mbi, mbi, mbi, mbi, mbu, mbu, const void*);
    void (*TexParameteri)(mbu, mbu, mbi);
    void (*CopyTexSubImage2D)(mbu, mbi, mbi, mbi, mbi, mbi, mbi, mbi);
    void (*GenFramebuffers)(mbi, mbu*);
    void (*DeleteFramebuffers)(mbi, const mbu*);
    void (*BindFramebuffer)(mbu, mbu);
    void (*FramebufferTexture2D)(mbu, mbu, mbu, mbu, mbi);
    mbu (*CheckFramebufferStatus)(mbu);
    void (*DrawBuffer)(mbu);
    void (*ReadBuffer)(mbu);
    void (*BlitFramebuffer)(mbi, mbi, mbi, mbi, mbi, mbi, mbi, mbi, mbu, mbu);
    mbu (*CreateShader)(mbu);
    void (*DeleteShader)(mbu);
    void (*ShaderSource)(mbu, mbi, const char* const*, const mbi*);
    void (*CompileShader)(mbu);
    void (*GetShaderiv)(mbu, mbu, mbi*);
    void (*GetShaderInfoLog)(mbu, mbi, mbi*, char*);
    mbu (*CreateProgram)(void);
    void (*DeleteProgram)(mbu);
    void (*AttachShader)(mbu, mbu);
    void (*BindAttribLocation)(mbu, mbu, const char*);
    void (*LinkProgram)(mbu);
    void (*GetProgramiv)(mbu, mbu, mbi*);
    void (*GetProgramInfoLog)(mbu, mbi, mbi*, char*);
    void (*UseProgram)(mbu);
    mbi (*GetUniformLocation)(mbu, const char*);
    void (*Uniform1i)(mbi, mbi);
    void (*Uniform1f)(mbi, mbf);
    void (*GenVertexArrays)(mbi, mbu*);
    void (*BindVertexArray)(mbu);
    void (*DeleteVertexArrays)(mbi, const mbu*);
    void (*GenBuffers)(mbi, mbu*);
    void (*BindBuffer)(mbu, mbu);
    void (*BufferData)(mbu, intptr_t, const void*, mbu);
    void (*EnableVertexAttribArray)(mbu);
    void (*VertexAttribPointer)(mbu, mbi, mbu, mbb, mbi, const void*);
    void (*DrawArrays)(mbu, mbi, mbi);
    void (*BindSampler)(mbu, mbu);
} MbGl;

static MbGl G;
static int g_gl_loaded;

static void clear_errors(void) {
    if (!G.GetError) return;
    for (int i = 0; i < 32; i++) {
        if (G.GetError() == MB_NO_ERROR) break;
    }
}

static int load_gl(void* (*resolve)(const char*)) {
    memset(&G, 0, sizeof(G));
#define MB_REQ(field, name)                                                     \
    do {                                                                        \
        G.field = (void*) resolve(name);                                        \
        if (!G.field) {                                                         \
            LOGE("renderer does not provide %s", name);                         \
            return 0;                                                           \
        }                                                                       \
    } while (0)
#define MB_OPT(field, name) G.field = (void*) resolve(name)

    MB_REQ(GetError, "glGetError");
    MB_REQ(GetIntegerv, "glGetIntegerv");
    MB_REQ(GetBooleanv, "glGetBooleanv");
    MB_REQ(IsEnabled, "glIsEnabled");
    MB_REQ(Enable, "glEnable");
    MB_REQ(Disable, "glDisable");
    MB_REQ(Viewport, "glViewport");
    MB_REQ(Scissor, "glScissor");
    MB_REQ(ColorMask, "glColorMask");
    MB_REQ(ActiveTexture, "glActiveTexture");
    MB_REQ(BindTexture, "glBindTexture");
    MB_REQ(GenTextures, "glGenTextures");
    MB_REQ(TexImage2D, "glTexImage2D");
    MB_REQ(TexParameteri, "glTexParameteri");
    MB_REQ(CopyTexSubImage2D, "glCopyTexSubImage2D");
    MB_REQ(GenFramebuffers, "glGenFramebuffers");
    MB_REQ(BindFramebuffer, "glBindFramebuffer");
    MB_REQ(FramebufferTexture2D, "glFramebufferTexture2D");
    MB_REQ(CheckFramebufferStatus, "glCheckFramebufferStatus");
    MB_REQ(CreateShader, "glCreateShader");
    MB_REQ(ShaderSource, "glShaderSource");
    MB_REQ(CompileShader, "glCompileShader");
    MB_REQ(GetShaderiv, "glGetShaderiv");
    MB_REQ(CreateProgram, "glCreateProgram");
    MB_REQ(AttachShader, "glAttachShader");
    MB_REQ(BindAttribLocation, "glBindAttribLocation");
    MB_REQ(LinkProgram, "glLinkProgram");
    MB_REQ(GetProgramiv, "glGetProgramiv");
    MB_REQ(UseProgram, "glUseProgram");
    MB_REQ(GetUniformLocation, "glGetUniformLocation");
    MB_REQ(Uniform1i, "glUniform1i");
    MB_REQ(Uniform1f, "glUniform1f");
    MB_REQ(GenVertexArrays, "glGenVertexArrays");
    MB_REQ(BindVertexArray, "glBindVertexArray");
    MB_REQ(GenBuffers, "glGenBuffers");
    MB_REQ(BindBuffer, "glBindBuffer");
    MB_REQ(BufferData, "glBufferData");
    MB_REQ(EnableVertexAttribArray, "glEnableVertexAttribArray");
    MB_REQ(VertexAttribPointer, "glVertexAttribPointer");
    MB_REQ(DrawArrays, "glDrawArrays");

    MB_OPT(DeleteTextures, "glDeleteTextures");
    MB_OPT(DeleteFramebuffers, "glDeleteFramebuffers");
    MB_OPT(DeleteShader, "glDeleteShader");
    MB_OPT(DeleteProgram, "glDeleteProgram");
    MB_OPT(DeleteVertexArrays, "glDeleteVertexArrays");
    MB_OPT(GetShaderInfoLog, "glGetShaderInfoLog");
    MB_OPT(GetProgramInfoLog, "glGetProgramInfoLog");
    MB_OPT(DrawBuffer, "glDrawBuffer");
    MB_OPT(ReadBuffer, "glReadBuffer");
    MB_OPT(BlitFramebuffer, "glBlitFramebuffer");
    MB_OPT(BindSampler, "glBindSampler");
#undef MB_REQ
#undef MB_OPT
    return 1;
}

// ---- GL state save / restore ----------------------------------------------------------------
typedef struct {
    int valid;
    mbi program, vao, array_buffer, active_texture, draw_fbo, read_fbo;
    mbi tex[2];
    mbi sampler[2];
    mbi viewport[4];
    mbi scissor[4];
    mbb colormask[4];
    mbi draw_buffer, read_buffer;
    mbi cap[MB_CAP_COUNT];
    int has_draw_buffer;
} MbSaved;

static MbSaved SV;

static mbi query_int(mbu name, mbi fallback) {
    mbi v = fallback;
    clear_errors();
    G.GetIntegerv(name, &v);
    if (G.GetError() != MB_NO_ERROR) return fallback;
    return v;
}

static void gl_save(void) {
    memset(&SV, 0, sizeof(SV));
    clear_errors();
    SV.program = query_int(MB_CURRENT_PROGRAM, 0);
    SV.vao = query_int(MB_VERTEX_ARRAY_BINDING, 0);
    SV.array_buffer = query_int(MB_ARRAY_BUFFER_BINDING, 0);
    SV.active_texture = query_int(MB_ACTIVE_TEXTURE, (mbi) MB_TEXTURE0);
    for (int i = 0; i < 2; i++) {
        G.ActiveTexture(MB_TEXTURE0 + (mbu) i);
        SV.tex[i] = query_int(MB_TEXTURE_BINDING_2D, 0);
        SV.sampler[i] = G.BindSampler ? query_int(MB_SAMPLER_BINDING, -1) : -1;
    }
    G.ActiveTexture((mbu) SV.active_texture);
    clear_errors();
    memset(SV.viewport, 0, sizeof(SV.viewport));
    memset(SV.scissor, 0, sizeof(SV.scissor));
    memset(SV.colormask, 0, sizeof(SV.colormask));
    G.GetIntegerv(MB_VIEWPORT, SV.viewport);
    G.GetIntegerv(MB_SCISSOR_BOX, SV.scissor);
    G.GetBooleanv(MB_COLOR_WRITEMASK, SV.colormask);
    SV.draw_fbo = query_int(MB_DRAW_FRAMEBUFFER_BINDING, 0);
    SV.read_fbo = query_int(MB_READ_FRAMEBUFFER_BINDING, -1);
    SV.draw_buffer = query_int(MB_DRAW_BUFFER, -1);
    SV.read_buffer = query_int(MB_READ_BUFFER, -1);
    SV.has_draw_buffer = SV.draw_buffer >= 0;
    for (int k = 0; k < MB_CAP_COUNT; k++) {
        clear_errors();
        mbb on = G.IsEnabled(kCaps[k]);
        if (G.GetError() != MB_NO_ERROR) SV.cap[k] = -1;
        else SV.cap[k] = on ? 1 : 0;
    }
    clear_errors();
    SV.valid = 1;
}

static void gl_restore(void) {
    if (!SV.valid) return;
    G.BindFramebuffer(MB_FRAMEBUFFER, (mbu) SV.draw_fbo);
    if (SV.read_fbo >= 0 && SV.read_fbo != SV.draw_fbo) {
        clear_errors();
        G.BindFramebuffer(MB_READ_FRAMEBUFFER, (mbu) SV.read_fbo);
    }
    if (SV.draw_buffer >= 0 && G.DrawBuffer) G.DrawBuffer((mbu) SV.draw_buffer);
    if (SV.read_buffer >= 0 && G.ReadBuffer) G.ReadBuffer((mbu) SV.read_buffer);
    G.UseProgram((mbu) SV.program);
    G.BindVertexArray((mbu) SV.vao);
    G.BindBuffer(MB_ARRAY_BUFFER, (mbu) SV.array_buffer);
    if (G.BindSampler) {
        for (int i = 0; i < 2; i++) {
            if (SV.sampler[i] >= 0) G.BindSampler((mbu) i, (mbu) SV.sampler[i]);
        }
    }
    for (int i = 0; i < 2; i++) {
        G.ActiveTexture(MB_TEXTURE0 + (mbu) i);
        G.BindTexture(MB_TEXTURE_2D, (mbu) SV.tex[i]);
    }
    G.ActiveTexture((mbu) SV.active_texture);
    G.Viewport(SV.viewport[0], SV.viewport[1], SV.viewport[2], SV.viewport[3]);
    G.Scissor(SV.scissor[0], SV.scissor[1], SV.scissor[2], SV.scissor[3]);
    G.ColorMask(SV.colormask[0] ? 1 : 0, SV.colormask[1] ? 1 : 0,
                SV.colormask[2] ? 1 : 0, SV.colormask[3] ? 1 : 0);
    for (int k = 0; k < MB_CAP_COUNT; k++) {
        if (SV.cap[k] == 1) G.Enable(kCaps[k]);
        else if (SV.cap[k] == 0) G.Disable(kCaps[k]);
    }
    clear_errors();
    SV.valid = 0;
}

// ---- engine state ---------------------------------------------------------------------------
typedef struct {
    int built;
    int failed;
    int w, h;
    int aw, ah;
    int msaa;
    mbu curTex;
    mbu fboCur;
    mbu acc[2];
    mbu fboAcc[2];
    mbu vao;
    mbu vbo;
    mbu prog;
    mbi uCur, uPrev, uMix;
    int slot;
    int have_prev;
} MbState;

static MbState S;
static void* g_ctx = NULL;
static _Atomic int g_enabled;
static _Atomic int g_strength_pct = 50;
static _Atomic int g_reset_request;

static mbu make_texture(int w, int h) {
    mbu t = 0;
    G.GenTextures(1, &t);
    if (!t) return 0;
    G.ActiveTexture(MB_TEXTURE0);
    G.BindTexture(MB_TEXTURE_2D, t);
    G.TexImage2D(MB_TEXTURE_2D, 0, (mbi) MB_RGBA8, w, h, 0, MB_RGBA, MB_UNSIGNED_BYTE, NULL);
    G.TexParameteri(MB_TEXTURE_2D, MB_TEXTURE_MIN_FILTER, (mbi) MB_LINEAR);
    G.TexParameteri(MB_TEXTURE_2D, MB_TEXTURE_MAG_FILTER, (mbi) MB_LINEAR);
    G.TexParameteri(MB_TEXTURE_2D, MB_TEXTURE_WRAP_S, (mbi) MB_CLAMP_TO_EDGE);
    G.TexParameteri(MB_TEXTURE_2D, MB_TEXTURE_WRAP_T, (mbi) MB_CLAMP_TO_EDGE);
    if (G.GetError() != MB_NO_ERROR) return 0;
    return t;
}

static mbu make_fbo(mbu tex) {
    mbu f = 0;
    G.GenFramebuffers(1, &f);
    if (!f) return 0;
    G.BindFramebuffer(MB_FRAMEBUFFER, f);
    G.FramebufferTexture2D(MB_FRAMEBUFFER, MB_COLOR_ATTACHMENT0, MB_TEXTURE_2D, tex, 0);
    mbu status = G.CheckFramebufferStatus(MB_FRAMEBUFFER);
    if (status != MB_FRAMEBUFFER_COMPLETE) {
        LOGE("framebuffer incomplete: 0x%x", status);
        return 0;
    }
    return f;
}

static mbu compile_shader(mbu type, const char* src) {
    mbu sh = G.CreateShader(type);
    if (!sh) return 0;
    G.ShaderSource(sh, 1, &src, NULL);
    G.CompileShader(sh);
    mbi ok = 0;
    G.GetShaderiv(sh, MB_COMPILE_STATUS, &ok);
    if (!ok) {
        if (G.GetShaderInfoLog) {
            char log[512];
            mbi n = 0;
            log[0] = 0;
            G.GetShaderInfoLog(sh, (mbi) sizeof(log) - 1, &n, log);
            log[sizeof(log) - 1] = 0;
            LOGE("shader compile failed: %s", log);
        }
        if (G.DeleteShader) G.DeleteShader(sh);
        return 0;
    }
    return sh;
}

static void destroy_objects(void) {
    if (G.DeleteFramebuffers) {
        if (S.fboCur) G.DeleteFramebuffers(1, &S.fboCur);
        if (S.fboAcc[0]) G.DeleteFramebuffers(1, &S.fboAcc[0]);
        if (S.fboAcc[1]) G.DeleteFramebuffers(1, &S.fboAcc[1]);
    }
    if (G.DeleteTextures) {
        if (S.curTex) G.DeleteTextures(1, &S.curTex);
        if (S.acc[0]) G.DeleteTextures(1, &S.acc[0]);
        if (S.acc[1]) G.DeleteTextures(1, &S.acc[1]);
    }
    if (G.DeleteProgram && S.prog) G.DeleteProgram(S.prog);
    if (G.DeleteVertexArrays && S.vao) G.DeleteVertexArrays(1, &S.vao);
    S.fboCur = 0;
    S.fboAcc[0] = S.fboAcc[1] = 0;
    S.curTex = 0;
    S.acc[0] = S.acc[1] = 0;
    S.prog = 0;
    S.vao = 0;
    S.vbo = 0;
    S.built = 0;
    S.have_prev = 0;
}

static int init_objects(int w, int h) {
    if (S.built || S.vao || S.curTex || S.prog) destroy_objects();
    G.BindFramebuffer(MB_FRAMEBUFFER, 0);
    S.w = w;
    S.h = h;
    S.aw = (w / 2 > 0) ? (w / 2) : 1;
    S.ah = (h / 2 > 0) ? (h / 2) : 1;

    mbi max_tex = query_int(MB_MAX_TEXTURE_SIZE, 0);
    if (max_tex > 0 && (w > max_tex || h > max_tex)) {
        LOGE("window %dx%d is larger than GL_MAX_TEXTURE_SIZE %d", w, h, max_tex);
        return 0;
    }
    S.msaa = query_int(MB_SAMPLES, 0) > 0;
    if (S.msaa && !G.BlitFramebuffer) {
        LOGE("multisampled window but no glBlitFramebuffer");
        return 0;
    }

    S.curTex = make_texture(w, h);
    if (!S.curTex) return 0;
    if (S.msaa) {
        S.fboCur = make_fbo(S.curTex);
        if (!S.fboCur) return 0;
    }
    for (int i = 0; i < 2; i++) {
        S.acc[i] = make_texture(S.aw, S.ah);
        if (!S.acc[i]) return 0;
        S.fboAcc[i] = make_fbo(S.acc[i]);
        if (!S.fboAcc[i]) return 0;
    }

    mbu vs = compile_shader(MB_VERTEX_SHADER, MB_VS);
    if (!vs) return 0;
    mbu fs = compile_shader(MB_FRAGMENT_SHADER, MB_FS);
    if (!fs) {
        if (G.DeleteShader) G.DeleteShader(vs);
        return 0;
    }
    S.prog = G.CreateProgram();
    if (!S.prog) {
        if (G.DeleteShader) { G.DeleteShader(vs); G.DeleteShader(fs); }
        return 0;
    }
    G.AttachShader(S.prog, vs);
    G.AttachShader(S.prog, fs);
    G.BindAttribLocation(S.prog, 0, "aPos");
    G.LinkProgram(S.prog);
    if (G.DeleteShader) { G.DeleteShader(vs); G.DeleteShader(fs); }
    mbi linked = 0;
    G.GetProgramiv(S.prog, MB_LINK_STATUS, &linked);
    if (!linked) {
        if (G.GetProgramInfoLog) {
            char log[512];
            mbi n = 0;
            log[0] = 0;
            G.GetProgramInfoLog(S.prog, (mbi) sizeof(log) - 1, &n, log);
            log[sizeof(log) - 1] = 0;
            LOGE("program link failed: %s", log);
        }
        return 0;
    }
    S.uCur = G.GetUniformLocation(S.prog, "uCur");
    S.uPrev = G.GetUniformLocation(S.prog, "uPrev");
    S.uMix = G.GetUniformLocation(S.prog, "uMix");
    if (S.uCur < 0 || S.uPrev < 0 || S.uMix < 0) {
        LOGE("uniform location missing");
        return 0;
    }

    static const mbf tri[6] = { -1.0f, -1.0f, 3.0f, -1.0f, -1.0f, 3.0f };
    G.GenVertexArrays(1, &S.vao);
    if (!S.vao) return 0;
    G.BindVertexArray(S.vao);
    G.GenBuffers(1, &S.vbo);
    if (!S.vbo) return 0;
    G.BindBuffer(MB_ARRAY_BUFFER, S.vbo);
    G.BufferData(MB_ARRAY_BUFFER, (intptr_t) sizeof(tri), tri, MB_STATIC_DRAW);
    G.EnableVertexAttribArray(0);
    G.VertexAttribPointer(0, 2, MB_FLOAT, 0, 0, (const void*) (intptr_t) 0);
    if (G.GetError() != MB_NO_ERROR) {
        LOGE("GL error during setup");
        return 0;
    }
    S.built = 1;
    S.have_prev = 0;
    S.slot = 0;
    return 1;
}

static void begin_ops(void) {
    for (int k = 0; k < MB_CAP_COUNT; k++) {
        if (SV.cap[k] >= 0) G.Disable(kCaps[k]);
    }
    G.ColorMask(1, 1, 1, 1);
    G.Scissor(0, 0, S.w, S.h);
    G.BindVertexArray(S.vao);
    G.BindBuffer(MB_ARRAY_BUFFER, S.vbo);
    if (G.BindSampler) {
        G.BindSampler(0, 0);
        G.BindSampler(1, 0);
    }
}

static void bind_tex(mbi unit, mbu tex) {
    G.ActiveTexture(MB_TEXTURE0 + (mbu) unit);
    G.BindTexture(MB_TEXTURE_2D, tex);
}

static int capture_backbuffer(void) {
    G.BindFramebuffer(MB_FRAMEBUFFER, 0);
    if (!S.msaa) {
        if (SV.read_buffer >= 0 && G.ReadBuffer) G.ReadBuffer(MB_BACK);
        G.ActiveTexture(MB_TEXTURE0);
        G.BindTexture(MB_TEXTURE_2D, S.curTex);
        G.CopyTexSubImage2D(MB_TEXTURE_2D, 0, 0, 0, 0, 0, S.w, S.h);
        return G.GetError() == MB_NO_ERROR;
    }
    G.BindFramebuffer(MB_READ_FRAMEBUFFER, 0);
    G.BindFramebuffer(MB_DRAW_FRAMEBUFFER, S.fboCur);
    G.BlitFramebuffer(0, 0, S.w, S.h, 0, 0, S.w, S.h, MB_COLOR_BUFFER_BIT, MB_NEAREST);
    G.BindFramebuffer(MB_FRAMEBUFFER, 0);
    return G.GetError() == MB_NO_ERROR;
}

static void blend_pass(mbu cur, mbu prev, mbf mix, mbu fbo, int vw, int vh) {
    bind_tex(0, cur);
    bind_tex(1, prev);
    G.UseProgram(S.prog);
    G.Uniform1i(S.uCur, 0);
    G.Uniform1i(S.uPrev, 1);
    G.Uniform1f(S.uMix, mix);
    G.BindFramebuffer(MB_FRAMEBUFFER, fbo);
    G.Viewport(0, 0, vw, vh);
    G.DrawArrays(MB_TRIANGLES, 0, 3);
}

static void draw_to_screen(mbu tex) {
    bind_tex(0, tex);
    bind_tex(1, tex);
    G.UseProgram(S.prog);
    G.Uniform1i(S.uCur, 0);
    G.Uniform1i(S.uPrev, 1);
    G.Uniform1f(S.uMix, 0.0f);
    G.BindFramebuffer(MB_FRAMEBUFFER, 0);
    if (SV.has_draw_buffer && G.DrawBuffer) G.DrawBuffer(MB_BACK);
    G.Viewport(0, 0, S.w, S.h);
    G.DrawArrays(MB_TRIANGLES, 0, 3);
}

static void run_frame(int pct) {
    gl_save();
    clear_errors();
    begin_ops();

    int ok = capture_backbuffer();
    if (ok) {
        int dst = S.have_prev ? (1 - S.slot) : 0;
        mbf mix = S.have_prev ? ((mbf) pct / 100.0f) * 0.85f : 0.0f;
        mbu prev = S.have_prev ? S.acc[S.slot] : S.curTex;
        blend_pass(S.curTex, prev, mix, S.fboAcc[dst], S.aw, S.ah);
        if (G.GetError() == MB_NO_ERROR) {
            draw_to_screen(S.acc[dst]);
            if (G.GetError() == MB_NO_ERROR) {
                S.slot = dst;
                S.have_prev = 1;
            } else {
                S.failed = 1;
            }
        } else {
            S.failed = 1;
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

// ---- public controls ------------------------------------------------------------------------
void rix_mb_set_enabled(bool enabled) {
    int value = enabled ? 1 : 0;
    atomic_store(&g_enabled, value);
    atomic_store(&g_reset_request, 1);
    S.failed = 0;
}

bool rix_mb_is_enabled(void) {
    return atomic_load(&g_enabled) != 0;
}

void rix_mb_set_strength(float strength) {
    if (strength < 0.0f) strength = 0.0f;
    if (strength > 1.0f) strength = 1.0f;
    atomic_store(&g_strength_pct, (int) (strength * 100.0f + 0.5f));
}

void rix_mb_pre_swap(int width, int height, void* context, void* (*resolve)(const char*)) {
    if (!atomic_load(&g_enabled)) {
        S.have_prev = 0;
        return;
    }
    int pct = atomic_load(&g_strength_pct);
    if (pct <= 0) {
        S.have_prev = 0;
        return;
    }
    if (width < 64 || height < 64 || context == NULL || resolve == NULL) return;
    if (atomic_exchange(&g_reset_request, 0)) S.have_prev = 0;
    if (context != g_ctx) {
        g_ctx = context;
        S.built = 0;
        S.failed = 0;
        S.have_prev = 0;
    }
    if (S.failed) return;
    if (!g_gl_loaded) {
        if (!load_gl(resolve)) {
            S.failed = 1;
            return;
        }
        g_gl_loaded = 1;
    }
    if (!S.built || S.w != width || S.h != height) {
        if (!init_objects(width, height)) {
            destroy_objects();
            S.failed = 1;
            LOGE("motion blur could not start on this renderer");
            return;
        }
        LOGI("motion blur ready: window %dx%d", width, height);
    }
    run_frame(pct);
}

// ---- JNI bridge for RixMotionBlur.java -------------------------------------------------------
JNIEXPORT void JNICALL
Java_net_kdt_pojavlaunch_game_RixMotionBlur_nativeSetEnabled(JNIEnv* env, jclass clazz, jboolean enabled) {
    (void) env;
    (void) clazz;
    rix_mb_set_enabled(enabled == JNI_TRUE);
}

JNIEXPORT void JNICALL
Java_net_kdt_pojavlaunch_game_RixMotionBlur_nativeSetStrength(JNIEnv* env, jclass clazz, jfloat strength) {
    (void) env;
    (void) clazz;
    rix_mb_set_strength((float) strength);
}

JNIEXPORT jboolean JNICALL
Java_net_kdt_pojavlaunch_game_RixMotionBlur_nativeIsEnabled(JNIEnv* env, jclass clazz) {
    (void) env;
    (void) clazz;
    return rix_mb_is_enabled() ? JNI_TRUE : JNI_FALSE;
}
