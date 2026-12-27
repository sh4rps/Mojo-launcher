// DLSS 5 Frame Generation (RixLauncher) - orchestration and public controls.
//
// Lives in libaerix_framegen.so, linked into the bundled libglfw.so (the game renderer) and
// loaded by RixFrameGen.java (launcher UI). The game runs in the launcher's process, so the
// switch in the Render tab / in-game quick settings reaches the running game immediately.

#ifndef _POSIX_C_SOURCE
#define _POSIX_C_SOURCE 200809L
#endif

#include "framegen.h"
#include "framegen_internal.h"

#include <stdatomic.h>
#include <stddef.h>
#include <time.h>

static _Atomic int g_enabled;
static _Atomic int g_status = RIX_FG_STATUS_OFF;
static _Atomic uint32_t g_generated;
static _Atomic int g_reset_request;
static _Atomic int g_refresh_mhz = 60000;   // display refresh rate, milli-Hz

// Render thread state (one game window per process).
static void* g_ctx;
static void* g_window;
static int g_width, g_height;
static int g_built;
static int g_failed;
static int g_have_prev;
static int g_slot;          // capture slot of the frame that is about to be presented
static int g_pending;       // pre-swap succeeded for the frame being presented
static int g_pending_flow;  // ... and the flow for (previous, this) frame is ready

// Adaptive gate state (render thread only).
static int64_t g_last_ns;
static int64_t g_ema_ns;
static int g_warm;          // frames still measured before the gate decides
static int g_generating;    // 0 = measuring, 1 = generate, 2 = stay off (high real FPS)

static int64_t now_ns(void) {
    struct timespec ts;
    if (clock_gettime(CLOCK_MONOTONIC, &ts) != 0) return 0;
    return (int64_t) ts.tv_sec * 1000000000LL + (int64_t) ts.tv_nsec;
}

void rix_fg_set_enabled(bool enabled) {
    int value = enabled ? 1 : 0;
    int old = atomic_exchange(&g_enabled, value);
    atomic_store(&g_reset_request, 1);
    if (old != value) atomic_store(&g_status, RIX_FG_STATUS_OFF);
}

bool rix_fg_is_enabled(void) {
    return atomic_load(&g_enabled) != 0;
}

int rix_fg_status(void) {
    return atomic_load(&g_status);
}

uint32_t rix_fg_generated_frames(void) {
    return atomic_load(&g_generated);
}

void rix_fg_set_refresh_rate(float hz) {
    if (hz > 10.0f && hz < 500.0f) {
        atomic_store(&g_refresh_mhz, (int) (hz * 1000.0f + 0.5f));
    }
}

void rix_fg_pre_swap(void* handle, int width, int height, void* context,
                     void* (*resolve)(const char*)) {
    g_pending = 0;
    g_pending_flow = 0;
    if (!atomic_load(&g_enabled)) return;
    int64_t now = now_ns();
    if (atomic_exchange(&g_reset_request, 0)) {
        // Toggled (or first frame after enabling): start a fresh frame pair and a fresh
        // measurement of the real frame time.
        g_have_prev = 0;
        g_failed = 0;
        g_last_ns = 0;
        g_ema_ns = 0;
        g_warm = 3;
        g_generating = 0;
    }
    if (g_failed || handle == NULL || context == NULL || resolve == NULL) return;
    if (width < 320 || height < 180) return;

    // Adaptive gate: measure the real frame time for a few frames. When the game already runs
    // close to the display refresh rate, generating frames can only cut the real frame rate in
    // half without making the picture smoother, so the effect stays completely idle. Once it
    // starts generating it keeps going until the switch is toggled (or a new context).
    if (g_generating != 1) {
        if (g_generating == 2) return;
        if (g_last_ns != 0 && now > g_last_ns) {
            int64_t d = now - g_last_ns;
            if (d < 500000000LL) {
                g_ema_ns = (g_ema_ns == 0) ? d : g_ema_ns + (d - g_ema_ns) / 4;
                if (g_warm > 0) g_warm--;
            }
        }
        g_last_ns = now;
        if (g_warm > 0) return;
        int mhz = atomic_load(&g_refresh_mhz);
        if (mhz <= 0) mhz = 60000;
        int64_t period = 1000000000LL * 1000LL / (int64_t) mhz;
        if (g_ema_ns > 0 && g_ema_ns * 100LL < period * 85LL) {
            g_generating = 2;
            atomic_store(&g_status, RIX_FG_STATUS_OK);
            return;
        }
        g_generating = 1;
    }

    if (g_window == NULL) {
        g_window = handle;
        g_ctx = context;
    }
    if (handle != g_window) return;
    if (context != g_ctx) {
        // The EGL context behind the window was recreated: the old GL objects are gone.
        g_ctx = context;
        g_built = 0;
        g_failed = 0;
        g_have_prev = 0;
    }
    if (!g_built || width != g_width || height != g_height) {
        if (!fg_gl_init(resolve, width, height)) {
            g_built = 0;
            g_failed = 1;
            atomic_store(&g_status, RIX_FG_STATUS_UNSUPPORTED);
            return;
        }
        g_built = 1;
        g_width = width;
        g_height = height;
    }
    if (!fg_gl_pre(g_slot, g_have_prev)) {
        g_failed = 1;
        atomic_store(&g_status, RIX_FG_STATUS_ERROR);
        return;
    }
    g_pending = 1;
    g_pending_flow = g_have_prev;
    atomic_store(&g_status, RIX_FG_STATUS_OK);
}

int rix_fg_post_swap(void* handle, void (*swap)(void*)) {
    if (!g_pending) {
        // No frame preparation happened (disabled, measuring, or error): make sure no saved
        // GL state is left behind.
        fg_gl_restore();
        return 0;
    }
    g_pending = 0;
    int flow = g_pending_flow;
    g_pending_flow = 0;
    if (handle != g_window || swap == NULL) {
        fg_gl_restore();
        g_have_prev = 0;
        return 0;
    }
    int result = 0;
    if (flow) {
        int r = fg_gl_post_swap(handle, swap, g_slot);
        if (r < 0) {
            g_failed = 1;
            atomic_store(&g_status, RIX_FG_STATUS_ERROR);
        } else if (r > 0) {
            atomic_fetch_add(&g_generated, 1);
            result = 1;
        }
    } else {
        fg_gl_restore();
    }
    g_have_prev = 1;
    g_slot ^= 1;
    return result;
}
