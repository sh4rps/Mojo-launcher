#ifndef RIX_FRAMEGEN_SHADERS_H
#define RIX_FRAMEGEN_SHADERS_H

// GLSL 1.50 sources. They only use plain texture(), vec math and if/assign, so the GLES
// translators (OpenLTW, Zink/Mesa) can compile them.
//
// Flow and derivative data are stored in half-float targets (RG16F / RGBA16F) when the
// renderer can render to them. That removes the 8-bit quantisation noise of the old RGBA8
// path (1 LSB was more than a full pixel of motion at 1080p). When half-float render targets
// are missing, the same shaders run on RGBA8 with a bias-0.5 encoding (FG_HEAD_8BIT). The
// encoding difference is hidden behind the FG_DEC_* / FG_ENC_* macros below.

static const char FG_HEAD_FLOAT[] =
"#version 150\n"
"#define FG_DEC_FLOW(t, uv, mx) (texture(t, uv).rg)\n"
"#define FG_ENC_FLOW(f, mx) vec4((f), 0.0, 1.0)\n"
"#define FG_DEC_DERIV(t, uv) (texture(t, uv).rgb)\n"
"#define FG_ENC_DERIV(v) vec4((v), 1.0)\n"
"#define FG_DEC_CFLOW(t, uv) (texture(t, uv).rg * uFlowScale)\n";

static const char FG_HEAD_8BIT[] =
"#version 150\n"
"#define FG_DEC_FLOW(t, uv, mx) ((texture(t, uv).rg * 2.0 - 1.0) * (mx))\n"
"#define FG_ENC_FLOW(f, mx) vec4((f) / (mx) * 0.5 + 0.5, 0.5, 1.0)\n"
"#define FG_DEC_DERIV(t, uv) (texture(t, uv).rgb - vec3(0.5))\n"
"#define FG_ENC_DERIV(v) vec4(clamp((v) + 0.5, 0.0, 1.0), 1.0)\n"
"#define FG_DEC_CFLOW(t, uv) ((texture(t, uv).rg - 0.5) * uFlowScale)\n";

static const char FG_VS[] =
"#version 150\n"
"in vec2 aPos;\n"
"out vec2 vUv;\n"
"void main() {\n"
"    vUv = aPos * 0.5 + 0.5;\n"
"    gl_Position = vec4(aPos, 0.0, 1.0);\n"
"}\n";

// Colour -> luminance, 3x3 grid of linear taps over the destination texel footprint.
static const char FG_FS_DOWN[] =
"in vec2 vUv;\n"
"out vec4 oColor;\n"
"uniform sampler2D uSrc;\n"
"uniform vec2 uDstTexel;\n"
"void main() {\n"
"    vec2 d = uDstTexel * 0.3333333;\n"
"    vec3 c = vec3(0.0);\n"
"    c += texture(uSrc, vUv + vec2(-d.x, -d.y)).rgb;\n"
"    c += texture(uSrc, vUv + vec2( 0.0, -d.y)).rgb;\n"
"    c += texture(uSrc, vUv + vec2( d.x, -d.y)).rgb;\n"
"    c += texture(uSrc, vUv + vec2(-d.x,  0.0)).rgb;\n"
"    c += texture(uSrc, vUv).rgb;\n"
"    c += texture(uSrc, vUv + vec2( d.x,  0.0)).rgb;\n"
"    c += texture(uSrc, vUv + vec2(-d.x,  d.y)).rgb;\n"
"    c += texture(uSrc, vUv + vec2( 0.0,  d.y)).rgb;\n"
"    c += texture(uSrc, vUv + vec2( d.x,  d.y)).rgb;\n"
"    float l = dot(c * 0.1111111, vec3(0.299, 0.587, 0.114));\n"
"    oColor = vec4(l, l, l, 1.0);\n"
"}\n";

// Per-pixel derivatives for one Lucas-Kanade iteration.
// uSrcLuma = source frame warped by the current flow, uRefLuma = reference frame.
// Output: r = dI/dx, g = dI/dy, b = ref - warped(ref), a = 1.
static const char FG_FS_DERIV[] =
"in vec2 vUv;\n"
"out vec4 oColor;\n"
"uniform sampler2D uSrcLuma;\n"
"uniform sampler2D uRefLuma;\n"
"uniform sampler2D uFlow;\n"
"uniform vec2 uSize;\n"
"uniform float uFlowMax;\n"
"void main() {\n"
"    vec2 tx = 1.0 / uSize;\n"
"    vec2 flow = FG_DEC_FLOW(uFlow, vUv, uFlowMax);\n"
"    float src = texture(uSrcLuma, vUv + flow * tx).r;\n"
"    float ref = texture(uRefLuma, vUv).r;\n"
"    float ix = (texture(uRefLuma, vUv + vec2(tx.x, 0.0)).r - texture(uRefLuma, vUv - vec2(tx.x, 0.0)).r) * 0.5;\n"
"    float iy = (texture(uRefLuma, vUv + vec2(0.0, tx.y)).r - texture(uRefLuma, vUv - vec2(0.0, tx.y)).r) * 0.5;\n"
"    float it = ref - src;\n"
"    oColor = FG_ENC_DERIV(vec3(ix, iy, it));\n"
"}\n";

// Flow update with a 5x5 Gaussian window. The head and tail surround the generated taps.
static const char FG_FS_SOLVE_HEAD[] =
"in vec2 vUv;\n"
"out vec4 oColor;\n"
"uniform sampler2D uDeriv;\n"
"uniform sampler2D uFlow;\n"
"uniform vec2 uSize;\n"
"uniform float uFlowMax;\n"
"uniform float uStep;\n"
"uniform float uLambda;\n"
"void main() {\n"
"    vec2 tx = 1.0 / uSize;\n"
"    vec3 v;\n"
"    float gxx = 0.0, gxy = 0.0, gyy = 0.0, bx = 0.0, by = 0.0;\n";

static const char FG_FS_SOLVE_TAIL[] =
"    float det = gxx * gyy - gxy * gxy + uLambda * (gxx + gyy) + uLambda * uLambda;\n"
"    vec2 du = vec2(0.0);\n"
"    if (det > 0.000000000001) {\n"
"        du.x = (gyy * bx - gxy * by) / det;\n"
"        du.y = (gxx * by - gxy * bx) / det;\n"
"    }\n"
"    du = clamp(du, vec2(-uStep), vec2(uStep));\n"
"    vec2 old = FG_DEC_FLOW(uFlow, vUv, uFlowMax);\n"
"    vec2 fl = clamp(old + du, vec2(-uFlowMax), vec2(uFlowMax));\n"
"    oColor = FG_ENC_FLOW(fl, uFlowMax);\n"
"}\n";

// Doubles the coarse flow (one pyramid level up) and re-encodes it.
static const char FG_FS_UP[] =
"in vec2 vUv;\n"
"out vec4 oColor;\n"
"uniform sampler2D uCoarse;\n"
"uniform float uCoarseMax;\n"
"uniform float uFineMax;\n"
"void main() {\n"
"    vec2 f = FG_DEC_FLOW(uCoarse, vUv, uCoarseMax) * 2.0;\n"
"    f = clamp(f, vec2(-uFineMax), vec2(uFineMax));\n"
"    oColor = FG_ENC_FLOW(f, uFineMax);\n"
"}\n";

// 3x3 Gaussian flow smoothing at the finest flow level. Removes the per-frame jitter that
// made the warped pixels shimmer ("noise") while keeping motion edges in place.
static const char FG_FS_SMOOTH[] =
"in vec2 vUv;\n"
"out vec4 oColor;\n"
"uniform sampler2D uFlow;\n"
"uniform vec2 uSize;\n"
"uniform float uFlowMax;\n"
"void main() {\n"
"    vec2 tx = 1.0 / uSize;\n"
"    vec2 f = vec2(0.0);\n"
"    f += FG_DEC_FLOW(uFlow, vUv + vec2(-tx.x, -tx.y), uFlowMax);\n"
"    f += 2.0 * FG_DEC_FLOW(uFlow, vUv + vec2(0.0, -tx.y), uFlowMax);\n"
"    f += FG_DEC_FLOW(uFlow, vUv + vec2(tx.x, -tx.y), uFlowMax);\n"
"    f += 2.0 * FG_DEC_FLOW(uFlow, vUv + vec2(-tx.x, 0.0), uFlowMax);\n"
"    f += 4.0 * FG_DEC_FLOW(uFlow, vUv, uFlowMax);\n"
"    f += 2.0 * FG_DEC_FLOW(uFlow, vUv + vec2(tx.x, 0.0), uFlowMax);\n"
"    f += FG_DEC_FLOW(uFlow, vUv + vec2(-tx.x, tx.y), uFlowMax);\n"
"    f += 2.0 * FG_DEC_FLOW(uFlow, vUv + vec2(0.0, tx.y), uFlowMax);\n"
"    f += FG_DEC_FLOW(uFlow, vUv + vec2(tx.x, tx.y), uFlowMax);\n"
"    f = clamp(f * 0.0625, vec2(-uFlowMax), vec2(uFlowMax));\n"
"    oColor = FG_ENC_FLOW(f, uFlowMax);\n"
"}\n";

// Composes the in-between frame (t = 0.5) from both real frames.
//   P: flow on the current frame grid, cur(x) ~ prev(x + P(x))
//   Q: flow on the previous frame grid, prev(x) ~ cur(x + Q(x))
// Three soft guards decide how much of the interpolated pixel is used:
//   1. round-trip check prev->cur->prev / cur->prev->cur within uTau pixels,
//   2. photometric check: both warped samples must show the same colour (no ghosting on
//      occlusion or on UI/content that just changed),
//   3. the rest is the exact current-frame pixel.
// Every guard is a smooth weight (no hard threshold), so the result has no patchwork and no
// noise; a wrong motion guess just shows the current frame.
static const char FG_FS_COMP[] =
"in vec2 vUv;\n"
"out vec4 oColor;\n"
"uniform sampler2D uPrev;\n"
"uniform sampler2D uCur;\n"
"uniform sampler2D uFlowP;\n"
"uniform sampler2D uFlowQ;\n"
"uniform vec2 uRes;\n"
"uniform vec2 uFlowScale;\n"
"uniform float uTau;\n"
"uniform float uPhoto;\n"
"void main() {\n"
"    vec4 curPlain = texture(uCur, vUv);\n"
"    vec2 P = FG_DEC_CFLOW(uFlowP, vUv);\n"
"    vec2 pUv = vUv + 0.5 * P / uRes;\n"
"    vec2 cUv = vUv - 0.5 * P / uRes;\n"
"    vec3 cP = texture(uPrev, pUv).rgb;\n"
"    vec3 cC = texture(uCur, cUv).rgb;\n"
"    vec2 qNext = FG_DEC_CFLOW(uFlowQ, vUv + P / uRes);\n"
"    float errC = length(P + qNext);\n"
"    vec2 qAtP = FG_DEC_CFLOW(uFlowQ, pUv);\n"
"    vec2 pAt = FG_DEC_CFLOW(uFlowP, pUv + qAtP / uRes);\n"
"    float errP = length(qAtP + pAt);\n"
"    float rc = errC / uTau;\n"
"    float rp = errP / uTau;\n"
"    float wc = 1.0 / (1.0 + rc * rc);\n"
"    float wp = 1.0 / (1.0 + rp * rp);\n"
"    vec3 blend = (wc * cC + wp * cP) / (wc + wp);\n"
"    float rd = length(cP - cC) / uPhoto;\n"
"    float phot = 1.0 / (1.0 + rd * rd);\n"
"    float conf = max(wc, wp) * phot;\n"
"    float k = smoothstep(0.04, 0.55, conf);\n"
"    vec3 outc = mix(curPlain.rgb, blend, k);\n"
"    oColor = vec4(outc, 1.0);\n"
"}\n";

#endif // RIX_FRAMEGEN_SHADERS_H
