#ifndef RIX_MOTIONBLUR_H
#define RIX_MOTIONBLUR_H

#include <stdbool.h>

// RixLauncher2 built-in motion blur (libaerix_motionblur.so, linked into libglfw.so).
// Controlled from RixMotionBlur.java (Quick Settings switch + strength slider).
// Safe to call from any thread.
void rix_mb_set_enabled(bool enabled);
bool rix_mb_is_enabled(void);
void rix_mb_set_strength(float strength);

// Called on the game render thread right before the real buffer swap, with the game's GL
// context current. `width`/`height` are the window framebuffer size in pixels, `context`
// identifies the EGL context and `resolve` returns GL entry points of the active renderer.
// Blends the previous frame into the current back buffer according to the saved strength.
void rix_mb_pre_swap(int width, int height, void* context, void* (*resolve)(const char*));

#endif // RIX_MOTIONBLUR_H
