#ifndef RIX_FRAMEGEN_SHADERS_H
#define RIX_FRAMEGEN_SHADERS_H

// GLSL 1.50 sources. They only use plain texture(), vec math and if/assign, so the GLES
// translators (OpenLTW, Zink/Mesa) can compile them.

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
"#version 150\n"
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
// Output (RGBA8, bias 0.5): r = dI/dx, g = dI/dy, b = ref - warped(ref), a = 1.
static const char FG_FS_DERIV[] =
"#version 150\n"
"in vec2 vUv;\n"
"out vec4 oColor;\n"
"uniform sampler2D uSrcLuma;\n"
"uniform sampler2D uRefLuma;\n"
"uniform sampler2D uFlow;\n"
"uniform vec2 uSize;\n"
"uniform float uFlowMax;\n"
"void main() {\n"
"    vec2 tx = 1.0 / uSize;\n"
"    vec2 flow = (texture(uFlow, vUv).rg * 2.0 - 1.0) * uFlowMax;\n"
"    float src = texture(uSrcLuma, vUv + flow * tx).r;\n"
"    float ref = texture(uRefLuma, vUv).r;\n"
"    float ix = (texture(uRefLuma, vUv + vec2(tx.x, 0.0)).r - texture(uRefLuma, vUv - vec2(tx.x, 0.0)).r) * 0.5;\n"
"    float iy = (texture(uRefLuma, vUv + vec2(0.0, tx.y)).r - texture(uRefLuma, vUv - vec2(0.0, tx.y)).r) * 0.5;\n"
"    float it = ref - src;\n"
"    oColor = vec4(clamp(ix + 0.5, 0.0, 1.0), clamp(iy + 0.5, 0.0, 1.0), clamp(it + 0.5, 0.0, 1.0), 1.0);\n"
"}\n";

// Flow update with a 5x5 Gaussian window. The head and tail surround the generated taps.
static const char FG_FS_SOLVE_HEAD[] =
"#version 150\n"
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
"    vec2 old = (texture(uFlow, vUv).rg * 2.0 - 1.0) * uFlowMax;\n"
"    vec2 fl = clamp(old + du, vec2(-uFlowMax), vec2(uFlowMax));\n"
"    oColor = vec4(fl / uFlowMax * 0.5 + 0.5, 0.5, 1.0);\n"
"}\n";

// Doubles the coarse flow (one pyramid level up) and re-encodes it.
static const char FG_FS_UP[] =
"#version 150\n"
"in vec2 vUv;\n"
"out vec4 oColor;\n"
"uniform sampler2D uCoarse;\n"
"uniform float uCoarseMax;\n"
"uniform float uFineMax;\n"
"void main() {\n"
"    vec2 f = (texture(uCoarse, vUv).rg * 2.0 - 1.0) * uCoarseMax * 2.0;\n"
"    f = clamp(f, vec2(-uFineMax), vec2(uFineMax));\n"
"    oColor = vec4(f / uFineMax * 0.5 + 0.5, 0.5, 1.0);\n"
"}\n";

// Composes the in-between frame (t = 0.5) from both real frames.
//   P: flow on the current frame grid, cur(x) ~ prev(x + P(x))
//   Q: flow on the previous frame grid, prev(x) ~ cur(x + Q(x))
// A pixel is interpolated only when the motion round-trip prev->cur->prev or cur->prev->cur
// agrees within uTau pixels; otherwise the exact current-frame pixel is used, so a wrong
// motion guess can never put a ghost or a smear on screen.
static const char FG_FS_COMP[] =
"#version 150\n"
"in vec2 vUv;\n"
"out vec4 oColor;\n"
"uniform sampler2D uPrev;\n"
"uniform sampler2D uCur;\n"
"uniform sampler2D uFlowP;\n"
"uniform sampler2D uFlowQ;\n"
"uniform vec2 uRes;\n"
"uniform vec2 uFlowScale;\n"
"uniform float uTau;\n"
"void main() {\n"
"    vec4 curPlain = texture(uCur, vUv);\n"
"    vec2 P = (texture(uFlowP, vUv).rg - 0.5) * uFlowScale;\n"
"    vec2 pUv = vUv + 0.5 * P / uRes;\n"
"    vec2 cUv = vUv - 0.5 * P / uRes;\n"
"    vec4 cP = texture(uPrev, pUv);\n"
"    vec4 cC = texture(uCur, cUv);\n"
"    vec2 qNext = (texture(uFlowQ, vUv + P / uRes).rg - 0.5) * uFlowScale;\n"
"    float errC = length(P + qNext);\n"
"    vec2 qAtP = (texture(uFlowQ, pUv).rg - 0.5) * uFlowScale;\n"
"    vec2 pAt = (texture(uFlowP, pUv + qAtP / uRes).rg - 0.5) * uFlowScale;\n"
"    float errP = length(qAtP + pAt);\n"
"    float rc = errC / uTau;\n"
"    float rp = errP / uTau;\n"
"    float wc = 1.0 / (1.0 + rc * rc);\n"
"    float wp = 1.0 / (1.0 + rp * rp);\n"
"    vec3 outc = curPlain.rgb;\n"
"    if (max(wc, wp) >= 0.25) {\n"
"        outc = (wc * cC.rgb + wp * cP.rgb) / (wc + wp);\n"
"    }\n"
"    oColor = vec4(outc, 1.0);\n"
"}\n";

#endif // RIX_FRAMEGEN_SHADERS_H
