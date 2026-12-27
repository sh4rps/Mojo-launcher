// DLSS 5 Frame Generation (RixLauncher) - native GL engine (v2: light and clean).
//
// What it does
// ------------
// The real game frame N is captured from the back buffer right before the normal swap. A
// dense optical flow is estimated on the GPU between frame N-1 and frame N (Lucas-Kanade on a
// three-level luma pyramid, once in each direction, smoothed with a 3x3 Gaussian). After
// frame N has been presented, an in-between frame (t = 0.5) is composed by warping both real
// frames along the flow (prev forward, current backward) and drawn into the back buffer, then
// presented with one more swap.
//
// Why it stays sharp and does not shimmer
// ---------------------------------------
// * Flow and derivatives are stored in half-float render targets (RG16F / RGBA16F) when the
//   renderer supports them. The old RGBA8 storage quantised the flow by ~1.5 full-res pixels
//   per step, which was visible as noise; RGBA8 is only a fallback now.
// * The flow field is smoothed once before the composite, which removes per-frame jitter.
// * The composite uses three smooth confidence weights: a forward/backward round-trip test, a
//   photometric test (both warped samples must agree, so occlusions and UI changes are not
//   blended), and the exact current-frame pixel as the base. No hard thresholds, so there is
//   no patchwork between blended and non-blended areas.
//
// Why it is cheap
// ---------------
// * Flow resolution is smaller (w/8, 48..160 px wide), fewer solve iterations, one smoothing
//   pass; the whole flow stage is a handful of passes on ~160x72 targets.
// * The GL state is saved once before the frame and restored once after the generated frame.
// * The adaptive gate (framegen.c) keeps the effect completely idle when the game already
//   runs close to the display refresh rate, so a 100+ FPS game is not slowed down.
//
// Safety
// ------
// All GL entry points are resolved through the active renderer (OpenLTW, Zink/Mesa, ...) and
// every feature is checked before use. The complete GL state touched here is saved before and
// restored after, so the game's own state cache stays valid. Any GL error stops the effect
// until the user toggles it again; the normal swap always happens.

#include "framegen_internal.h"
#include "framegen_shaders.h"

#include <android/log.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#define LOG_TAG "RixFrameGen"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

typedef unsigned int fgu;
typedef int fgi;
typedef float fgf;
typedef unsigned char fgb;

// ---- GL constants (kept local: no GL headers, no libGLESv2 link dependency) ----------------
#define FG_NO_ERROR 0u
#define FG_TRIANGLES 0x0004u
#define FG_NEAREST 0x2600u
#define FG_LINEAR 0x2601u
#define FG_TEXTURE_2D 0x0DE1u
#define FG_UNSIGNED_BYTE 0x1401u
#define FG_FLOAT 0x1406u
#define FG_COLOR_BUFFER_BIT 0x00004000u
#define FG_BACK 0x0405u
#define FG_TEXTURE_MAG_FILTER 0x2800u
#define FG_TEXTURE_MIN_FILTER 0x2801u
#define FG_TEXTURE_WRAP_S 0x2802u
#define FG_TEXTURE_WRAP_T 0x2803u
#define FG_CLAMP_TO_EDGE 0x812Fu
#define FG_RGBA 0x1908u
#define FG_RGBA8 0x8058u
#define FG_RGBA16F 0x881Au
#define FG_RG 0x8227u
#define FG_RG16F 0x822Fu
#define FG_FRAGMENT_SHADER 0x8B30u
#define FG_VERTEX_SHADER 0x8B31u
#define FG_COMPILE_STATUS 0x8B81u
#define FG_LINK_STATUS 0x8B82u
#define FG_FRAMEBUFFER 0x8D40u
#define FG_READ_FRAMEBUFFER 0x8CA8u
#define FG_DRAW_FRAMEBUFFER 0x8CA9u
#define FG_COLOR_ATTACHMENT0 0x8CE0u
#define FG_FRAMEBUFFER_COMPLETE 0x8CD5u
#define FG_TEXTURE0 0x84C0u
#define FG_ARRAY_BUFFER 0x8892u
#define FG_STATIC_DRAW 0x88E4u
#define FG_CURRENT_PROGRAM 0x8B8Du
#define FG_VERTEX_ARRAY_BINDING 0x85B5u
#define FG_ARRAY_BUFFER_BINDING 0x8894u
#define FG_ACTIVE_TEXTURE 0x84E0u
#define FG_TEXTURE_BINDING_2D 0x8069u
#define FG_VIEWPORT 0x0BA2u
#define FG_SCISSOR_BOX 0x0C10u
#define FG_COLOR_WRITEMASK 0x0C23u
#define FG_DRAW_FRAMEBUFFER_BINDING 0x8CA6u
#define FG_READ_FRAMEBUFFER_BINDING 0x8CAAu
#define FG_DRAW_BUFFER 0x0C01u
#define FG_READ_BUFFER 0x0C02u
#define FG_SAMPLER_BINDING 0x8919u
#define FG_SAMPLES 0x80A9u
#define FG_MAX_TEXTURE_SIZE 0x0D33u

// ---- tuning constants ----------------------------------------------------------------------
#define FG_LEVELS 3
// Flow range (level texels) for levels 0 (1/8 frame), 1, 2; iterations per level.
static const int kFlowMax[FG_LEVELS] = { 12, 20, 28 };
static const int kIterations[FG_LEVELS] = { 2, 3, 4 };
static const fgf kStep[FG_LEVELS] = { 0.5f, 0.75f, 1.0f };
#define FG_LAMBDA 0.0004f
#define FG_TAU 2.0f        // round-trip tolerance, full-res pixels
#define FG_PHOTO 0.12f     // photometric tolerance (RGB distance)

// Capabilities we switch off while our passes run (saved and restored around each entry point).
static const fgu kCaps[] = {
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
#define FG_CAP_COUNT ((int) (sizeof(kCaps) / sizeof(kCaps[0])))

// ---- GL entry points of the active renderer ------------------------------------------------
typedef struct {
    fgu (*GetError)(void);
    void (*GetIntegerv)(fgu, fgi*);
    void (*GetBooleanv)(fgu, fgb*);
    fgb (*IsEnabled)(fgu);
    void (*Enable)(fgu);
    void (*Disable)(fgu);
    void (*ClearColor)(fgf, fgf, fgf, fgf);
    void (*Clear)(fgu);
    void (*Viewport)(fgi, fgi, fgi, fgi);
    void (*Scissor)(fgi, fgi, fgi, fgi);
    void (*ColorMask)(fgb, fgb, fgb, fgb);
    void (*ActiveTexture)(fgu);
    void (*BindTexture)(fgu, fgu);
    void (*GenTextures)(fgi, fgu*);
    void (*DeleteTextures)(fgi, const fgu*);
    void (*TexImage2D)(fgu, fgi, fgi, fgi, fgi, fgi, fgu, fgu, const void*);
    void (*TexParameteri)(fgu, fgu, fgi);
    void (*CopyTexSubImage2D)(fgu, fgi, fgi, fgi, fgi, fgi, fgi, fgi);
    void (*GenFramebuffers)(fgi, fgu*);
    void (*DeleteFramebuffers)(fgi, const fgu*);
    void (*BindFramebuffer)(fgu, fgu);
    void (*FramebufferTexture2D)(fgu, fgu, fgu, fgu, fgi);
    fgu (*CheckFramebufferStatus)(fgu);
    void (*DrawBuffers)(fgi, const fgu*);
    void (*DrawBuffer)(fgu);
    void (*ReadBuffer)(fgu);
    void (*BlitFramebuffer)(fgi, fgi, fgi, fgi, fgi, fgi, fgi, fgi, fgu, fgu);
    fgu (*CreateShader)(fgu);
    void (*DeleteShader)(fgu);
    void (*ShaderSource)(fgu, fgi, const char* const*, const fgi*);
    void (*CompileShader)(fgu);
    void (*GetShaderiv)(fgu, fgu, fgi*);
    void (*GetShaderInfoLog)(fgu, fgi, fgi*, char*);
    fgu (*CreateProgram)(void);
    void (*DeleteProgram)(fgu);
    void (*AttachShader)(fgu, fgu);
    void (*BindAttribLocation)(fgu, fgu, const char*);
    void (*BindFragDataLocation)(fgu, fgu, const char*);
    void (*LinkProgram)(fgu);
    void (*GetProgramiv)(fgu, fgu, fgi*);
    void (*GetProgramInfoLog)(fgu, fgi, fgi*, char*);
    void (*UseProgram)(fgu);
    fgi (*GetUniformLocation)(fgu, const char*);
    void (*Uniform1i)(fgi, fgi);
    void (*Uniform1f)(fgi, fgf);
    void (*Uniform2f)(fgi, fgf, fgf);
    void (*GenVertexArrays)(fgi, fgu*);
    void (*BindVertexArray)(fgu);
    void (*DeleteVertexArrays)(fgi, const fgu*);
    void (*GenBuffers)(fgi, fgu*);
    void (*BindBuffer)(fgu, fgu);
    void (*BufferData)(fgu, intptr_t, const void*, fgu);
    void (*EnableVertexAttribArray)(fgu);
    void (*VertexAttribPointer)(fgu, fgi, fgu, fgb, fgi, const void*);
    void (*DrawArrays)(fgu, fgi, fgi);
    void (*BindSampler)(fgu, fgu);
} FgGl;

static FgGl G;
static int g_gl_loaded;

static void clear_errors(void) {
    if (!G.GetError) return;
    for (int i = 0; i < 32; i++) {
        if (G.GetError() == FG_NO_ERROR) break;
    }
}

static int load_gl(void* (*resolve)(const char*)) {
    memset(&G, 0, sizeof(G));
#define FG_REQ(field, name)                                                     \
    do {                                                                        \
        G.field = (void*) resolve(name);                                        \
        if (!G.field) {                                                         \
            LOGE("renderer does not provide %s", name);                         \
            return 0;                                                           \
        }                                                                       \
    } while (0)
#define FG_OPT(field, name) G.field = (void*) resolve(name)

    FG_REQ(GetError, "glGetError");
    FG_REQ(GetIntegerv, "glGetIntegerv");
    FG_REQ(GetBooleanv, "glGetBooleanv");
    FG_REQ(IsEnabled, "glIsEnabled");
    FG_REQ(Enable, "glEnable");
    FG_REQ(Disable, "glDisable");
    FG_REQ(ClearColor, "glClearColor");
    FG_REQ(Clear, "glClear");
    FG_REQ(Viewport, "glViewport");
    FG_REQ(Scissor, "glScissor");
    FG_REQ(ColorMask, "glColorMask");
    FG_REQ(ActiveTexture, "glActiveTexture");
    FG_REQ(BindTexture, "glBindTexture");
    FG_REQ(GenTextures, "glGenTextures");
    FG_REQ(TexImage2D, "glTexImage2D");
    FG_REQ(TexParameteri, "glTexParameteri");
    FG_REQ(CopyTexSubImage2D, "glCopyTexSubImage2D");
    FG_REQ(GenFramebuffers, "glGenFramebuffers");
    FG_REQ(BindFramebuffer, "glBindFramebuffer");
    FG_REQ(FramebufferTexture2D, "glFramebufferTexture2D");
    FG_REQ(CheckFramebufferStatus, "glCheckFramebufferStatus");
    FG_REQ(CreateShader, "glCreateShader");
    FG_REQ(ShaderSource, "glShaderSource");
    FG_REQ(CompileShader, "glCompileShader");
    FG_REQ(GetShaderiv, "glGetShaderiv");
    FG_REQ(CreateProgram, "glCreateProgram");
    FG_REQ(AttachShader, "glAttachShader");
    FG_REQ(BindAttribLocation, "glBindAttribLocation");
    FG_REQ(LinkProgram, "glLinkProgram");
    FG_REQ(GetProgramiv, "glGetProgramiv");
    FG_REQ(UseProgram, "glUseProgram");
    FG_REQ(GetUniformLocation, "glGetUniformLocation");
    FG_REQ(Uniform1i, "glUniform1i");
    FG_REQ(Uniform1f, "glUniform1f");
    FG_REQ(Uniform2f, "glUniform2f");
    FG_REQ(GenVertexArrays, "glGenVertexArrays");
    FG_REQ(BindVertexArray, "glBindVertexArray");
    FG_REQ(GenBuffers, "glGenBuffers");
    FG_REQ(BindBuffer, "glBindBuffer");
    FG_REQ(BufferData, "glBufferData");
    FG_REQ(EnableVertexAttribArray, "glEnableVertexAttribArray");
    FG_REQ(VertexAttribPointer, "glVertexAttribPointer");
    FG_REQ(DrawArrays, "glDrawArrays");

    FG_OPT(DeleteTextures, "glDeleteTextures");
    FG_OPT(DeleteFramebuffers, "glDeleteFramebuffers");
    FG_OPT(DeleteShader, "glDeleteShader");
    FG_OPT(DeleteProgram, "glDeleteProgram");
    FG_OPT(DeleteVertexArrays, "glDeleteVertexArrays");
    FG_OPT(GetShaderInfoLog, "glGetShaderInfoLog");
    FG_OPT(GetProgramInfoLog, "glGetProgramInfoLog");
    FG_OPT(DrawBuffers, "glDrawBuffers");
    FG_OPT(DrawBuffer, "glDrawBuffer");
    FG_OPT(ReadBuffer, "glReadBuffer");
    FG_OPT(BlitFramebuffer, "glBlitFramebuffer");
    FG_OPT(BindFragDataLocation, "glBindFragDataLocation");
    FG_OPT(BindSampler, "glBindSampler");
#undef FG_REQ
#undef FG_OPT
    return 1;
}

// ---- GL state save / restore ----------------------------------------------------------------
typedef struct {
    int valid;
    fgi program, vao, array_buffer, active_texture, draw_fbo, read_fbo;
    fgi tex[4];
    fgi sampler[4];
    fgi viewport[4];
    fgi scissor[4];
    fgb colormask[4];
    fgi draw_buffer, read_buffer;
    fgi cap[FG_CAP_COUNT];
    int has_draw_buffer;
} FgSaved;

static FgSaved SV;

static fgi query_int(fgu name, fgi fallback) {
    fgi v = fallback;
    clear_errors();
    G.GetIntegerv(name, &v);
    if (G.GetError() != FG_NO_ERROR) return fallback;
    return v;
}

static void gl_save(void) {
    memset(&SV, 0, sizeof(SV));
    clear_errors();
    SV.program = query_int(FG_CURRENT_PROGRAM, 0);
    SV.vao = query_int(FG_VERTEX_ARRAY_BINDING, 0);
    SV.array_buffer = query_int(FG_ARRAY_BUFFER_BINDING, 0);
    SV.active_texture = query_int(FG_ACTIVE_TEXTURE, (fgi) FG_TEXTURE0);
    for (int i = 0; i < 4; i++) {
        G.ActiveTexture(FG_TEXTURE0 + (fgu) i);
        SV.tex[i] = query_int(FG_TEXTURE_BINDING_2D, 0);
        SV.sampler[i] = G.BindSampler ? query_int(FG_SAMPLER_BINDING, -1) : -1;
    }
    G.ActiveTexture((fgu) SV.active_texture);
    clear_errors();
    memset(SV.viewport, 0, sizeof(SV.viewport));
    memset(SV.scissor, 0, sizeof(SV.scissor));
    memset(SV.colormask, 0, sizeof(SV.colormask));
    G.GetIntegerv(FG_VIEWPORT, SV.viewport);
    G.GetIntegerv(FG_SCISSOR_BOX, SV.scissor);
    G.GetBooleanv(FG_COLOR_WRITEMASK, SV.colormask);
    SV.draw_fbo = query_int(FG_DRAW_FRAMEBUFFER_BINDING, 0);
    SV.read_fbo = query_int(FG_READ_FRAMEBUFFER_BINDING, -1);
    SV.draw_buffer = query_int(FG_DRAW_BUFFER, -1);
    SV.read_buffer = query_int(FG_READ_BUFFER, -1);
    SV.has_draw_buffer = SV.draw_buffer >= 0;
    for (int k = 0; k < FG_CAP_COUNT; k++) {
        clear_errors();
        fgb on = G.IsEnabled(kCaps[k]);
        if (G.GetError() != FG_NO_ERROR) SV.cap[k] = -1;
        else SV.cap[k] = on ? 1 : 0;
    }
    clear_errors();
    SV.valid = 1;
}

static void gl_restore(void) {
    if (!SV.valid) return;
    G.BindFramebuffer(FG_FRAMEBUFFER, (fgu) SV.draw_fbo);
    if (SV.read_fbo >= 0 && SV.read_fbo != SV.draw_fbo) {
        clear_errors();
        G.BindFramebuffer(FG_READ_FRAMEBUFFER, (fgu) SV.read_fbo);
    }
    if (SV.draw_buffer >= 0 && G.DrawBuffer) G.DrawBuffer((fgu) SV.draw_buffer);
    if (SV.read_buffer >= 0 && G.ReadBuffer) G.ReadBuffer((fgu) SV.read_buffer);
    G.UseProgram((fgu) SV.program);
    G.BindVertexArray((fgu) SV.vao);
    G.BindBuffer(FG_ARRAY_BUFFER, (fgu) SV.array_buffer);
    if (G.BindSampler) {
        for (int i = 0; i < 4; i++) {
            if (SV.sampler[i] >= 0) G.BindSampler((fgu) i, (fgu) SV.sampler[i]);
        }
    }
    for (int i = 0; i < 4; i++) {
        G.ActiveTexture(FG_TEXTURE0 + (fgu) i);
        G.BindTexture(FG_TEXTURE_2D, (fgu) SV.tex[i]);
    }
    G.ActiveTexture((fgu) SV.active_texture);
    G.Viewport(SV.viewport[0], SV.viewport[1], SV.viewport[2], SV.viewport[3]);
    G.Scissor(SV.scissor[0], SV.scissor[1], SV.scissor[2], SV.scissor[3]);
    G.ColorMask(SV.colormask[0] ? 1 : 0, SV.colormask[1] ? 1 : 0,
                SV.colormask[2] ? 1 : 0, SV.colormask[3] ? 1 : 0);
    for (int k = 0; k < FG_CAP_COUNT; k++) {
        if (SV.cap[k] == 1) G.Enable(kCaps[k]);
        else if (SV.cap[k] == 0) G.Disable(kCaps[k]);
    }
    clear_errors();
    SV.valid = 0;
}

void fg_gl_restore(void) {
    if (g_gl_loaded) gl_restore();
}

// ---- engine state ---------------------------------------------------------------------------
typedef struct {
    int built;
    int w, h;
    int fw, fh;              // flow level 0 size
    int lw[FG_LEVELS];       // level sizes, 0 = finest
    int lh[FG_LEVELS];
    int msaa;
    int float_mode;          // half-float render targets available
    int flow_valid;

    fgu frame[2];
    fgu fboFrame[2];
    fgu luma[2][FG_LEVELS];
    fgu fboLuma[2][FG_LEVELS];
    fgu flow[2][FG_LEVELS];
    fgu fboFlow[2][FG_LEVELS];
    fgu flowTmp[2][FG_LEVELS];
    fgu fboFlowTmp[2][FG_LEVELS];
    fgu deriv;
    fgu fboDeriv;

    fgu flowP, flowQ;        // final (smoothed) flow fields for the composite pass

    fgu vao, vbo;

    fgu pDown, pDeriv, pSolve, pUp, pSmooth, pComp;
    fgi dSrc, dTexel;
    fgi dvSrc, dvRef, dvFlow, dvSize, dvMax;
    fgi sDeriv, sFlow, sSize, sMax, sStep, sLambda;
    fgi smFlow, smSize, smMax;
    fgi uCoarse, uCoarseMax, uFineMax;
    fgi cPrev, cCur, cP, cQ, cRes, cScale, cTau, cPhoto;
} FgState;

static FgState S;

// ---- object creation helpers -----------------------------------------------------------------
static fgu make_texture(int w, int h, fgu internal, fgu format, fgu type) {
    fgu t = 0;
    G.GenTextures(1, &t);
    if (!t) return 0;
    G.ActiveTexture(FG_TEXTURE0);
    G.BindTexture(FG_TEXTURE_2D, t);
    G.TexImage2D(FG_TEXTURE_2D, 0, (fgi) internal, w, h, 0, format, type, NULL);
    G.TexParameteri(FG_TEXTURE_2D, FG_TEXTURE_MIN_FILTER, (fgi) FG_LINEAR);
    G.TexParameteri(FG_TEXTURE_2D, FG_TEXTURE_MAG_FILTER, (fgi) FG_LINEAR);
    G.TexParameteri(FG_TEXTURE_2D, FG_TEXTURE_WRAP_S, (fgi) FG_CLAMP_TO_EDGE);
    G.TexParameteri(FG_TEXTURE_2D, FG_TEXTURE_WRAP_T, (fgi) FG_CLAMP_TO_EDGE);
    if (G.GetError() != FG_NO_ERROR) return 0;
    return t;
}

static fgu make_fbo(fgu tex) {
    fgu f = 0;
    G.GenFramebuffers(1, &f);
    if (!f) return 0;
    G.BindFramebuffer(FG_FRAMEBUFFER, f);
    G.FramebufferTexture2D(FG_FRAMEBUFFER, FG_COLOR_ATTACHMENT0, FG_TEXTURE_2D, tex, 0);
    fgu status = G.CheckFramebufferStatus(FG_FRAMEBUFFER);
    if (status != FG_FRAMEBUFFER_COMPLETE) {
        LOGE("framebuffer incomplete: 0x%x", status);
        return 0;
    }
    return f;
}

static int make_target(int w, int h, fgu* tex, fgu* fbo) {
    *tex = make_texture(w, h, FG_RGBA8, FG_RGBA, FG_UNSIGNED_BYTE);
    if (!*tex) return 0;
    *fbo = make_fbo(*tex);
    if (!*fbo) return 0;
    return 1;
}

// Target for flow / derivative data: half-float when the renderer can draw to it.
static int make_data_target(int w, int h, int flow, fgu* tex, fgu* fbo) {
    if (S.float_mode) {
        if (flow) *tex = make_texture(w, h, FG_RG16F, FG_RG, FG_FLOAT);
        else *tex = make_texture(w, h, FG_RGBA16F, FG_RGBA, FG_FLOAT);
    } else {
        *tex = make_texture(w, h, FG_RGBA8, FG_RGBA, FG_UNSIGNED_BYTE);
    }
    if (!*tex) return 0;
    *fbo = make_fbo(*tex);
    if (!*fbo) return 0;
    return 1;
}

static int probe_format(fgu internal, fgu format, fgu type) {
    int ok = 0;
    fgu t = 0, f = 0;
    clear_errors();
    G.GenTextures(1, &t);
    if (t) {
        G.ActiveTexture(FG_TEXTURE0);
        G.BindTexture(FG_TEXTURE_2D, t);
        G.TexImage2D(FG_TEXTURE_2D, 0, (fgi) internal, 8, 8, 0, format, type, NULL);
        G.TexParameteri(FG_TEXTURE_2D, FG_TEXTURE_MIN_FILTER, (fgi) FG_LINEAR);
        G.TexParameteri(FG_TEXTURE_2D, FG_TEXTURE_MAG_FILTER, (fgi) FG_LINEAR);
        G.TexParameteri(FG_TEXTURE_2D, FG_TEXTURE_WRAP_S, (fgi) FG_CLAMP_TO_EDGE);
        G.TexParameteri(FG_TEXTURE_2D, FG_TEXTURE_WRAP_T, (fgi) FG_CLAMP_TO_EDGE);
        G.GenFramebuffers(1, &f);
        if (f) {
            G.BindFramebuffer(FG_FRAMEBUFFER, f);
            G.FramebufferTexture2D(FG_FRAMEBUFFER, FG_COLOR_ATTACHMENT0, FG_TEXTURE_2D, t, 0);
            ok = G.CheckFramebufferStatus(FG_FRAMEBUFFER) == FG_FRAMEBUFFER_COMPLETE &&
                 G.GetError() == FG_NO_ERROR;
        }
        G.BindFramebuffer(FG_FRAMEBUFFER, 0);
        if (f && G.DeleteFramebuffers) G.DeleteFramebuffers(1, &f);
        if (G.DeleteTextures) G.DeleteTextures(1, &t);
    }
    clear_errors();
    return ok;
}

static fgu compile_shader(fgu type, const char* src) {
    fgu sh = G.CreateShader(type);
    if (!sh) return 0;
    G.ShaderSource(sh, 1, &src, NULL);
    G.CompileShader(sh);
    fgi ok = 0;
    G.GetShaderiv(sh, FG_COMPILE_STATUS, &ok);
    if (!ok) {
        if (G.GetShaderInfoLog) {
            char log[1024];
            fgi n = 0;
            log[0] = 0;
            G.GetShaderInfoLog(sh, (fgi) sizeof(log) - 1, &n, log);
            log[sizeof(log) - 1] = 0;
            LOGE("shader compile failed: %s", log);
        } else {
            LOGE("shader compile failed (type 0x%x)", type);
        }
        if (G.DeleteShader) G.DeleteShader(sh);
        return 0;
    }
    return sh;
}

// Links a fragment shader built from `head` (version + encoding macros) and `fs_src`.
static fgu link_program(const char* head, const char* fs_src) {
    fgu vs = compile_shader(FG_VERTEX_SHADER, FG_VS);
    if (!vs) return 0;
    size_t hlen = strlen(head), blen = strlen(fs_src);
    char* full = (char*) malloc(hlen + blen + 1);
    if (!full) {
        if (G.DeleteShader) G.DeleteShader(vs);
        return 0;
    }
    memcpy(full, head, hlen);
    memcpy(full + hlen, fs_src, blen + 1);
    fgu fs = compile_shader(FG_FRAGMENT_SHADER, full);
    free(full);
    if (!fs) {
        if (G.DeleteShader) G.DeleteShader(vs);
        return 0;
    }
    fgu p = G.CreateProgram();
    if (!p) {
        if (G.DeleteShader) { G.DeleteShader(vs); G.DeleteShader(fs); }
        return 0;
    }
    G.AttachShader(p, vs);
    G.AttachShader(p, fs);
    G.BindAttribLocation(p, 0, "aPos");
    if (G.BindFragDataLocation) G.BindFragDataLocation(p, 0, "oColor");
    G.LinkProgram(p);
    if (G.DeleteShader) { G.DeleteShader(vs); G.DeleteShader(fs); }
    fgi ok = 0;
    G.GetProgramiv(p, FG_LINK_STATUS, &ok);
    if (!ok) {
        if (G.GetProgramInfoLog) {
            char log[1024];
            fgi n = 0;
            log[0] = 0;
            G.GetProgramInfoLog(p, (fgi) sizeof(log) - 1, &n, log);
            log[sizeof(log) - 1] = 0;
            LOGE("program link failed: %s", log);
        } else {
            LOGE("program link failed");
        }
        if (G.DeleteProgram) G.DeleteProgram(p);
        return 0;
    }
    return p;
}

// Builds the Lucas-Kanade solve shader with the 25 Gaussian taps written out (no loops, so
// every GLSL translator can compile it).
static char* build_solve_source(void) {
    static const int gw[5] = { 1, 4, 6, 4, 1 };
    char taps[8192];
    size_t used = 0;
    taps[0] = 0;
    for (int j = -2; j <= 2; j++) {
        for (int i = -2; i <= 2; i++) {
            fgf w = (fgf) (gw[i + 2] * gw[j + 2]) / 256.0f;
            int n = snprintf(taps + used, sizeof(taps) - used,
                             "    v = FG_DEC_DERIV(uDeriv, vUv + vec2(%d.0, %d.0) * tx);\n"
                             "    gxx += %.8ff * v.x * v.x; gxy += %.8ff * v.x * v.y; "
                             "gyy += %.8ff * v.y * v.y; bx += %.8ff * v.x * v.z; by += %.8ff * v.y * v.z;\n",
                             i, j, w, w, w, w, w);
            if (n < 0 || used + (size_t) n >= sizeof(taps)) return NULL;
            used += (size_t) n;
        }
    }
    size_t len = strlen(FG_FS_SOLVE_HEAD) + used + strlen(FG_FS_SOLVE_TAIL) + 1;
    char* src = (char*) malloc(len);
    if (!src) return NULL;
    snprintf(src, len, "%s%s%s", FG_FS_SOLVE_HEAD, taps, FG_FS_SOLVE_TAIL);
    return src;
}

static int setup_geometry(void) {
    static const fgf tri[6] = { -1.0f, -1.0f, 3.0f, -1.0f, -1.0f, 3.0f };
    G.GenVertexArrays(1, &S.vao);
    if (!S.vao) return 0;
    G.BindVertexArray(S.vao);
    G.GenBuffers(1, &S.vbo);
    if (!S.vbo) return 0;
    G.BindBuffer(FG_ARRAY_BUFFER, S.vbo);
    G.BufferData(FG_ARRAY_BUFFER, (intptr_t) sizeof(tri), tri, FG_STATIC_DRAW);
    G.EnableVertexAttribArray(0);
    G.VertexAttribPointer(0, 2, FG_FLOAT, 0, 0, (const void*) (intptr_t) 0);
    return G.GetError() == FG_NO_ERROR;
}

static int setup_programs(void) {
    const char* head = S.float_mode ? FG_HEAD_FLOAT : FG_HEAD_8BIT;
    S.pDown = link_program(head, FG_FS_DOWN);
    if (!S.pDown) return 0;
    S.pDeriv = link_program(head, FG_FS_DERIV);
    if (!S.pDeriv) return 0;
    S.pUp = link_program(head, FG_FS_UP);
    if (!S.pUp) return 0;
    S.pSmooth = link_program(head, FG_FS_SMOOTH);
    if (!S.pSmooth) return 0;
    S.pComp = link_program(head, FG_FS_COMP);
    if (!S.pComp) return 0;
    char* solve_src = build_solve_source();
    if (!solve_src) return 0;
    S.pSolve = link_program(head, solve_src);
    free(solve_src);
    if (!S.pSolve) return 0;

    S.dSrc = G.GetUniformLocation(S.pDown, "uSrc");
    S.dTexel = G.GetUniformLocation(S.pDown, "uDstTexel");
    S.dvSrc = G.GetUniformLocation(S.pDeriv, "uSrcLuma");
    S.dvRef = G.GetUniformLocation(S.pDeriv, "uRefLuma");
    S.dvFlow = G.GetUniformLocation(S.pDeriv, "uFlow");
    S.dvSize = G.GetUniformLocation(S.pDeriv, "uSize");
    S.dvMax = G.GetUniformLocation(S.pDeriv, "uFlowMax");
    S.sDeriv = G.GetUniformLocation(S.pSolve, "uDeriv");
    S.sFlow = G.GetUniformLocation(S.pSolve, "uFlow");
    S.sSize = G.GetUniformLocation(S.pSolve, "uSize");
    S.sMax = G.GetUniformLocation(S.pSolve, "uFlowMax");
    S.sStep = G.GetUniformLocation(S.pSolve, "uStep");
    S.sLambda = G.GetUniformLocation(S.pSolve, "uLambda");
    S.smFlow = G.GetUniformLocation(S.pSmooth, "uFlow");
    S.smSize = G.GetUniformLocation(S.pSmooth, "uSize");
    S.smMax = G.GetUniformLocation(S.pSmooth, "uFlowMax");
    S.uCoarse = G.GetUniformLocation(S.pUp, "uCoarse");
    S.uCoarseMax = G.GetUniformLocation(S.pUp, "uCoarseMax");
    S.uFineMax = G.GetUniformLocation(S.pUp, "uFineMax");
    S.cPrev = G.GetUniformLocation(S.pComp, "uPrev");
    S.cCur = G.GetUniformLocation(S.pComp, "uCur");
    S.cP = G.GetUniformLocation(S.pComp, "uFlowP");
    S.cQ = G.GetUniformLocation(S.pComp, "uFlowQ");
    S.cRes = G.GetUniformLocation(S.pComp, "uRes");
    S.cScale = G.GetUniformLocation(S.pComp, "uFlowScale");
    S.cTau = G.GetUniformLocation(S.pComp, "uTau");
    S.cPhoto = G.GetUniformLocation(S.pComp, "uPhoto");
    if (S.dSrc < 0 || S.dTexel < 0 || S.dvSrc < 0 || S.dvRef < 0 || S.dvFlow < 0 ||
        S.dvSize < 0 || S.dvMax < 0 || S.sDeriv < 0 || S.sFlow < 0 || S.sSize < 0 ||
        S.sMax < 0 || S.sStep < 0 || S.sLambda < 0 || S.smFlow < 0 || S.smSize < 0 ||
        S.smMax < 0 || S.uCoarse < 0 || S.uCoarseMax < 0 ||
        S.uFineMax < 0 || S.cPrev < 0 || S.cCur < 0 || S.cP < 0 || S.cQ < 0 || S.cRes < 0 ||
        S.cScale < 0 || S.cTau < 0 || S.cPhoto < 0) {
        LOGE("uniform location missing");
        return 0;
    }
    return 1;
}

static int build_targets(void) {
    int w = S.w, h = S.h;
    int fw = w / 8;
    if (fw < 48) fw = 48;
    if (fw > 160) fw = 160;
    fw &= ~7;
    int fh = (int) ((double) h * ((double) fw / (double) w) + 0.5);
    if (fh < 24) fh = 24;
    if (fh > 160) fh = 160;
    fh &= ~7;
    S.fw = fw;
    S.fh = fh;
    S.lw[0] = fw;
    S.lh[0] = fh;
    S.lw[1] = fw / 2;
    S.lh[1] = fh / 2;
    S.lw[2] = fw / 4;
    S.lh[2] = fh / 4;
    if (S.lw[2] < 1 || S.lh[2] < 1) return 0;

    for (int i = 0; i < 2; i++) {
        if (!make_target(w, h, &S.frame[i], &S.fboFrame[i])) return 0;
        for (int l = 0; l < FG_LEVELS; l++) {
            if (!make_target(S.lw[l], S.lh[l], &S.luma[i][l], &S.fboLuma[i][l])) return 0;
            if (!make_data_target(S.lw[l], S.lh[l], 1, &S.flow[i][l], &S.fboFlow[i][l])) return 0;
            if (!make_data_target(S.lw[l], S.lh[l], 1, &S.flowTmp[i][l], &S.fboFlowTmp[i][l])) return 0;
        }
    }
    if (!make_data_target(fw, fh, 0, &S.deriv, &S.fboDeriv)) return 0;
    return 1;
}

static void destroy_targets(void) {
    for (int i = 0; i < 2; i++) {
        if (S.fboFrame[i] && G.DeleteFramebuffers) G.DeleteFramebuffers(1, &S.fboFrame[i]);
        if (S.frame[i] && G.DeleteTextures) G.DeleteTextures(1, &S.frame[i]);
        S.fboFrame[i] = 0;
        S.frame[i] = 0;
        for (int l = 0; l < FG_LEVELS; l++) {
            if (S.fboLuma[i][l] && G.DeleteFramebuffers) G.DeleteFramebuffers(1, &S.fboLuma[i][l]);
            if (S.luma[i][l] && G.DeleteTextures) G.DeleteTextures(1, &S.luma[i][l]);
            if (S.fboFlow[i][l] && G.DeleteFramebuffers) G.DeleteFramebuffers(1, &S.fboFlow[i][l]);
            if (S.flow[i][l] && G.DeleteTextures) G.DeleteTextures(1, &S.flow[i][l]);
            if (S.fboFlowTmp[i][l] && G.DeleteFramebuffers) G.DeleteFramebuffers(1, &S.fboFlowTmp[i][l]);
            if (S.flowTmp[i][l] && G.DeleteTextures) G.DeleteTextures(1, &S.flowTmp[i][l]);
            S.fboLuma[i][l] = 0;
            S.luma[i][l] = 0;
            S.fboFlow[i][l] = 0;
            S.flow[i][l] = 0;
            S.fboFlowTmp[i][l] = 0;
            S.flowTmp[i][l] = 0;
        }
    }
    if (S.fboDeriv && G.DeleteFramebuffers) G.DeleteFramebuffers(1, &S.fboDeriv);
    if (S.deriv && G.DeleteTextures) G.DeleteTextures(1, &S.deriv);
    S.fboDeriv = 0;
    S.deriv = 0;
}

static void destroy_objects(void) {
    destroy_targets();
    if (G.DeleteProgram) {
        if (S.pDown) G.DeleteProgram(S.pDown);
        if (S.pDeriv) G.DeleteProgram(S.pDeriv);
        if (S.pSolve) G.DeleteProgram(S.pSolve);
        if (S.pUp) G.DeleteProgram(S.pUp);
        if (S.pSmooth) G.DeleteProgram(S.pSmooth);
        if (S.pComp) G.DeleteProgram(S.pComp);
    }
    S.pDown = S.pDeriv = S.pSolve = S.pUp = S.pSmooth = S.pComp = 0;
    if (S.vbo) {
        // glDeleteBuffers is not in the required set; leaking one 24-byte buffer per resize is fine.
        S.vbo = 0;
    }
    if (S.vao && G.DeleteVertexArrays) G.DeleteVertexArrays(1, &S.vao);
    S.vao = 0;
    S.built = 0;
    S.flow_valid = 0;
}

// ---- passes --------------------------------------------------------------------------------
static void bind_tex(fgi unit, fgu tex) {
    G.ActiveTexture(FG_TEXTURE0 + (fgu) unit);
    G.BindTexture(FG_TEXTURE_2D, tex);
}

static void begin_ops(void) {
    for (int k = 0; k < FG_CAP_COUNT; k++) {
        if (SV.cap[k] >= 0) G.Disable(kCaps[k]);
    }
    G.ColorMask(1, 1, 1, 1);
    G.BindVertexArray(S.vao);
    G.BindBuffer(FG_ARRAY_BUFFER, S.vbo);
    if (G.BindSampler) {
        for (fgu u = 0; u < 4; u++) G.BindSampler(u, 0);
    }
}

static void downsample(fgu src, fgu fbo, int dw, int dh) {
    bind_tex(0, src);
    G.UseProgram(S.pDown);
    G.Uniform1i(S.dSrc, 0);
    G.Uniform2f(S.dTexel, 1.0f / (fgf) dw, 1.0f / (fgf) dh);
    G.BindFramebuffer(FG_FRAMEBUFFER, fbo);
    G.Viewport(0, 0, dw, dh);
    G.DrawArrays(FG_TRIANGLES, 0, 3);
}

// Copies the back buffer into a capture texture.
static int capture_frame(int slot) {
    G.BindFramebuffer(FG_FRAMEBUFFER, 0);
    if (SV.read_buffer >= 0 && G.ReadBuffer) G.ReadBuffer(FG_BACK);
    if (!S.msaa) {
        G.ActiveTexture(FG_TEXTURE0);
        G.BindTexture(FG_TEXTURE_2D, S.frame[slot]);
        G.CopyTexSubImage2D(FG_TEXTURE_2D, 0, 0, 0, 0, 0, S.w, S.h);
        return 1;
    }
    if (!G.BlitFramebuffer) return 0;
    G.BindFramebuffer(FG_DRAW_FRAMEBUFFER, S.fboFrame[slot]);
    G.BindFramebuffer(FG_READ_FRAMEBUFFER, 0);
    G.BlitFramebuffer(0, 0, S.w, S.h, 0, 0, S.w, S.h, FG_COLOR_BUFFER_BIT, FG_NEAREST);
    G.BindFramebuffer(FG_FRAMEBUFFER, 0);
    return 1;
}

typedef struct {
    fgu tex;
    fgu fbo;
} FlowSlot;

static void lk_iterate(int level, int src_slot, int ref_slot, FlowSlot* main_slot,
                       FlowSlot* tmp_slot, int iterations, fgf step) {
    int lw = S.lw[level], lh = S.lh[level];
    fgf max_flow = (fgf) kFlowMax[level];
    FlowSlot cur = *main_slot;
    FlowSlot other = *tmp_slot;
    for (int i = 0; i < iterations; i++) {
        // 1. derivatives: warp the source frame with the current flow, compare with reference.
        bind_tex(0, S.luma[src_slot][level]);
        bind_tex(1, S.luma[ref_slot][level]);
        bind_tex(2, cur.tex);
        G.UseProgram(S.pDeriv);
        G.Uniform1i(S.dvSrc, 0);
        G.Uniform1i(S.dvRef, 1);
        G.Uniform1i(S.dvFlow, 2);
        G.Uniform2f(S.dvSize, (fgf) lw, (fgf) lh);
        G.Uniform1f(S.dvMax, max_flow);
        G.BindFramebuffer(FG_FRAMEBUFFER, S.fboDeriv);
        G.Viewport(0, 0, lw, lh);
        G.DrawArrays(FG_TRIANGLES, 0, 3);

        // 2. solve the 2x2 windowed system and write the updated flow into `other`.
        bind_tex(0, S.deriv);
        bind_tex(1, cur.tex);
        G.UseProgram(S.pSolve);
        G.Uniform1i(S.sDeriv, 0);
        G.Uniform1i(S.sFlow, 1);
        G.Uniform2f(S.sSize, (fgf) lw, (fgf) lh);
        G.Uniform1f(S.sMax, max_flow);
        G.Uniform1f(S.sStep, step);
        G.Uniform1f(S.sLambda, FG_LAMBDA);
        G.BindFramebuffer(FG_FRAMEBUFFER, other.fbo);
        G.Viewport(0, 0, lw, lh);
        G.DrawArrays(FG_TRIANGLES, 0, 3);

        FlowSlot t = cur;
        cur = other;
        other = t;
    }
    *main_slot = cur;
    *tmp_slot = other;
}

// Estimates one flow field: `src` is the frame that gets warped, `ref` is the reference
// (flow is defined on the reference grid: ref(x) ~ src(x + flow(x))).
static int run_flow(int dir, int src_slot, int ref_slot, fgu* out_tex) {
    FlowSlot main_slot = { S.flow[dir][2], S.fboFlow[dir][2] };
    FlowSlot tmp_slot = { S.flowTmp[dir][2], S.fboFlowTmp[dir][2] };

    // Coarsest level starts from zero motion.
    G.BindFramebuffer(FG_FRAMEBUFFER, main_slot.fbo);
    G.ColorMask(1, 1, 1, 1);
    if (S.float_mode) G.ClearColor(0.0f, 0.0f, 0.0f, 1.0f);
    else G.ClearColor(0.5f, 0.5f, 0.5f, 1.0f);
    G.Clear(FG_COLOR_BUFFER_BIT);
    lk_iterate(2, src_slot, ref_slot, &main_slot, &tmp_slot, kIterations[2], kStep[2]);

    for (int level = 1; level >= 0; level--) {
        FlowSlot next_main = { S.flow[dir][level], S.fboFlow[dir][level] };
        FlowSlot next_tmp = { S.flowTmp[dir][level], S.fboFlowTmp[dir][level] };
        // One pyramid level up: double the coarse flow.
        bind_tex(0, main_slot.tex);
        G.UseProgram(S.pUp);
        G.Uniform1i(S.uCoarse, 0);
        G.Uniform1f(S.uCoarseMax, (fgf) kFlowMax[level + 1]);
        G.Uniform1f(S.uFineMax, (fgf) kFlowMax[level]);
        G.BindFramebuffer(FG_FRAMEBUFFER, next_main.fbo);
        G.Viewport(0, 0, S.lw[level], S.lh[level]);
        G.DrawArrays(FG_TRIANGLES, 0, 3);
        main_slot = next_main;
        tmp_slot = next_tmp;
        lk_iterate(level, src_slot, ref_slot, &main_slot, &tmp_slot, kIterations[level], kStep[level]);
    }

    // Final 3x3 smoothing at the finest level into the other level-0 slot (tmp_slot, which is
    // free because main_slot holds the solved field).
    FlowSlot smooth_slot = tmp_slot;
    bind_tex(0, main_slot.tex);
    G.UseProgram(S.pSmooth);
    G.Uniform1i(S.smFlow, 0);
    G.Uniform2f(S.smSize, (fgf) S.lw[0], (fgf) S.lh[0]);
    G.Uniform1f(S.smMax, (fgf) kFlowMax[0]);
    G.BindFramebuffer(FG_FRAMEBUFFER, smooth_slot.fbo);
    G.Viewport(0, 0, S.lw[0], S.lh[0]);
    G.DrawArrays(FG_TRIANGLES, 0, 3);
    *out_tex = smooth_slot.tex;
    return 1;
}

// ---- public (internal API) ---------------------------------------------------------------
int fg_gl_init(void* (*resolve)(const char*), int width, int height) {
    if (!g_gl_loaded) {
        if (!load_gl(resolve)) return 0;
        g_gl_loaded = 1;
    }
    gl_save();
    clear_errors();
    if (S.built || S.vao || S.frame[0]) destroy_objects();
    S.w = width;
    S.h = height;
    S.flow_valid = 0;
    S.flowP = 0;
    S.flowQ = 0;

    int ok = 1;
    fgi max_tex = query_int(FG_MAX_TEXTURE_SIZE, 0);
    if (max_tex > 0 && (width > max_tex || height > max_tex)) {
        LOGE("window %dx%d is larger than GL_MAX_TEXTURE_SIZE %d", width, height, max_tex);
        ok = 0;
    }
    S.msaa = query_int(FG_SAMPLES, 0) > 0;
    if (ok && S.msaa && !G.BlitFramebuffer) {
        LOGE("multisampled window but no glBlitFramebuffer");
        ok = 0;
    }
    if (ok) ok = setup_geometry();
    S.float_mode = 0;
    if (ok) {
        S.float_mode = probe_format(FG_RGBA16F, FG_RGBA, FG_FLOAT) &&
                       probe_format(FG_RG16F, FG_RG, FG_FLOAT);
        if (!S.float_mode) LOGI("half-float targets unavailable, using RGBA8 flow");
    }
    if (ok) ok = setup_programs();
    if (ok) ok = build_targets();
    if (ok) {
        fgu err = G.GetError();
        if (err != FG_NO_ERROR) {
            LOGE("GL error 0x%x during setup", err);
            ok = 0;
        }
    }
    if (!ok) destroy_objects();
    S.built = ok;
    gl_restore();
    if (ok) LOGI("frame generation ready: window %dx%d, flow %dx%d, msaa=%d, float=%d",
                 width, height, S.fw, S.fh, S.msaa, S.float_mode);
    return ok;
}

int fg_gl_pre(int cur_slot, int have_prev) {
    if (!S.built || cur_slot < 0 || cur_slot > 1) return 0;
    int prev_slot = 1 - cur_slot;
    if (SV.valid) gl_restore();   // recover from an unbalanced previous call
    S.flow_valid = 0;
    gl_save();
    clear_errors();
    begin_ops();

    int ok = capture_frame(cur_slot);
    if (ok) {
        downsample(S.frame[cur_slot], S.fboLuma[cur_slot][0], S.lw[0], S.lh[0]);
        downsample(S.luma[cur_slot][0], S.fboLuma[cur_slot][1], S.lw[1], S.lh[1]);
        downsample(S.luma[cur_slot][1], S.fboLuma[cur_slot][2], S.lw[2], S.lh[2]);
    }
    if (ok && have_prev) {
        fgu p = 0, q = 0;
        ok = run_flow(0, prev_slot, cur_slot, &p);
        if (ok) ok = run_flow(1, cur_slot, prev_slot, &q);
        if (ok) {
            S.flowP = p;
            S.flowQ = q;
            S.flow_valid = 1;
        }
    }
    if (ok) {
        fgu err = G.GetError();
        if (err != FG_NO_ERROR) {
            LOGE("GL error 0x%x in frame preparation", err);
            S.flow_valid = 0;
            ok = 0;
        }
    }
    // Keep the state saved only when the composite pass still has to run in fg_gl_post_swap.
    if (!ok || !S.flow_valid) gl_restore();
    return ok;
}

int fg_gl_post_swap(void* handle, void (*swap)(void*), int cur_slot) {
    if (!S.built || !S.flow_valid || cur_slot < 0 || cur_slot > 1) {
        gl_restore();
        return 0;
    }
    int prev_slot = 1 - cur_slot;
    int result = 0;
    clear_errors();
    begin_ops();

    bind_tex(0, S.frame[prev_slot]);
    bind_tex(1, S.frame[cur_slot]);
    bind_tex(2, S.flowP);
    bind_tex(3, S.flowQ);
    G.UseProgram(S.pComp);
    G.Uniform1i(S.cPrev, 0);
    G.Uniform1i(S.cCur, 1);
    G.Uniform1i(S.cP, 2);
    G.Uniform1i(S.cQ, 3);
    G.Uniform2f(S.cRes, (fgf) S.w, (fgf) S.h);
    const fgf sx = (fgf) S.w / (fgf) S.fw;
    const fgf sy = (fgf) S.h / (fgf) S.fh;
    if (S.float_mode) {
        G.Uniform2f(S.cScale, sx, sy);
    } else {
        G.Uniform2f(S.cScale,
                    2.0f * (fgf) kFlowMax[0] * sx,
                    2.0f * (fgf) kFlowMax[0] * sy);
    }
    G.Uniform1f(S.cTau, FG_TAU);
    G.Uniform1f(S.cPhoto, FG_PHOTO);
    G.BindFramebuffer(FG_FRAMEBUFFER, 0);
    if (SV.has_draw_buffer && G.DrawBuffer) G.DrawBuffer(FG_BACK);
    G.Viewport(0, 0, S.w, S.h);
    G.DrawArrays(FG_TRIANGLES, 0, 3);

    fgu err = G.GetError();
    if (err != FG_NO_ERROR) {
        LOGE("GL error 0x%x in composite", err);
        result = -1;
    } else {
        // Present the generated frame.
        swap(handle);
        result = 1;
    }
    S.flow_valid = 0;
    gl_restore();
    return result;
}
