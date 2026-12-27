// DLSS 5 Frame Generation (RixLauncher) - orchestration and public controls.
//
// Lives in libaerix_framegen.so, linked into the bundled libglfw.so (the game renderer) and
// loaded by RixFrameGen.java (launcher UI). The game runs in the launcher's process, so the
// switch in the Render tab / in-game quick settings reaches the running game immediately.

#include "framegen.h"
#include "framegen_internal.h"

#include <stdatomic.h>
#include <stddef.h>

static _Atomic int g_enabled;
static _Atomic int g_status = RIX_FG_STATUS_OFF;
static _Atomic uint32_t g_generated;
static _Atomic int g_reset_request;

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

void rix_fg_pre_swap(void* handle, int width, int height, void* context,
                     void* (*resolve)(const char*)) {
    g_pending = 0;
    g_pending_flow = 0;
    if (!atomic_load(&g_enabled)) return;
    if (atomic_exchange(&g_reset_request, 0)) {
        // Toggled (or first frame after enabling): start a fresh frame pair.
        g_have_prev = 0;
        g_failed = 0;
    }
    if (g_failed || handle == NULL || context == NULL || resolve == NULL) return;
    if (width < 320 || height < 180) return;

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

void rix_fg_post_swap(void* handle, void (*swap)(void*)) {
    if (!g_pending) return;
    g_pending = 0;
    int flow = g_pending_flow;
    g_pending_flow = 0;
    if (handle != g_window || swap == NULL) {
        g_have_prev = 0;
        return;
    }
    if (flow) {
        int result = fg_gl_post_swap(handle, swap, g_slot);
        if (result < 0) {
            g_failed = 1;
            atomic_store(&g_status, RIX_FG_STATUS_ERROR);
        } else if (result > 0) {
            atomic_fetch_add(&g_generated, 1);
        }
    }
    g_have_prev = 1;
    g_slot ^= 1;
}
