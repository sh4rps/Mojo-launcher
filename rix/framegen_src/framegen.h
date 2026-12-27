#ifndef RIX_FRAMEGEN_H
#define RIX_FRAMEGEN_H

#include <stdbool.h>
#include <stdint.h>

// Status values reported by rix_fg_status().
#define RIX_FG_STATUS_OFF 0          // disabled
#define RIX_FG_STATUS_OK 1           // running (or waiting: see adaptive gate)
#define RIX_FG_STATUS_UNSUPPORTED 2  // the active renderer cannot run the effect
#define RIX_FG_STATUS_ERROR 3        // a GL error stopped the effect

// Safe to call from any thread (the UI thread calls these).
void rix_fg_set_enabled(bool enabled);
bool rix_fg_is_enabled(void);
int rix_fg_status(void);
uint32_t rix_fg_generated_frames(void);

// Display refresh rate in Hz (from the Android display). Used by the adaptive gate: when the
// game already runs close to the refresh rate, no frames are generated, so high-FPS games
// keep their full real frame rate. 0 or a missing call means 60 Hz.
void rix_fg_set_refresh_rate(float hz);

// Called on the game render thread, right before and right after the real buffer swap
// (the GL context of the window is current in both calls).
//   width/height : window framebuffer size in pixels
//   context      : the EGL context handle, used to detect a recreated context
//   resolve      : returns GL entry points of the active renderer (NULL when unknown)
//   swap         : performs the real buffer swap of `handle`
void rix_fg_pre_swap(void* handle, int width, int height, void* context,
                     void* (*resolve)(const char*));
// Returns 1 when an extra generated frame was presented, 0 when not.
int rix_fg_post_swap(void* handle, void (*swap)(void*));

#endif // RIX_FRAMEGEN_H
