#include "internal.h"
#include "frame_counter.h"
#include "framegen.h"

#include <dlfcn.h>
#include <mojoexec.h>

// Only context.c's original entry point is renamed by CMake. All callers still use
// this public GLFW API, regardless of their GL renderer.
GLFWAPI void aerixOriginalSwapBuffers(GLFWwindow* handle);

// Resolves GL entry points of the active renderer. GLFW loads its EGL from the renderer
// handle MojoExec selected (libltw.so, Zink/Mesa, ...), so that eglGetProcAddress is the same
// table the game uses through LWJGL.
static void* rix_framegen_resolve(const char* name) {
    if (_glfw.egl.GetProcAddress != NULL) {
        void* proc = (void*) _glfw.egl.GetProcAddress(name);
        if (proc != NULL) return proc;
    }
    void* handle = _glfw.egl.handle;
    if (handle == NULL) handle = mojoexec_acq_egl_handle();
    if (handle != NULL) return dlsym(handle, name);
    return NULL;
}

GLFWAPI void glfwSwapBuffers(GLFWwindow* handle) {
    _GLFWwindow* window = (_GLFWwindow*) handle;
    const int hasContext = _glfw.initialized && window != NULL && window->context.client != GLFW_NO_API;
    // DLSS 5 Frame Generation: capture this frame and estimate its motion before it is shown.
    if (hasContext && rix_fg_is_enabled()) {
        rix_fg_pre_swap(handle, window->android.width, window->android.height,
                        window->context.egl.handle, rix_framegen_resolve);
    }
    aerixOriginalSwapBuffers(handle);
    if (hasContext) {
        // Presents the generated in-between frame; returns 1 when one was shown. The FPS
        // counter counts every presented frame, so the shown FPS doubles while generating
        // instead of dropping to the real (halved) frame rate.
        int generated = rix_fg_post_swap(handle, (void (*)(void*)) aerixOriginalSwapBuffers);
        aerix_record_frame();
        if (generated > 0) aerix_record_frame();
    }
}
