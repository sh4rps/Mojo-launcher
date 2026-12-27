#ifndef RIX_FRAMEGEN_INTERNAL_H
#define RIX_FRAMEGEN_INTERNAL_H

// GL layer of the frame generator (framegen_gl.c).
// All functions run on the game render thread with the game's GL context current.
// Every function saves and restores the GL state it touches.

// (Re)builds the GL objects for a window of `width` x `height` pixels.
// Returns 1 on success, 0 when the active renderer lacks a feature the effect needs.
int fg_gl_init(void* (*resolve)(const char*), int width, int height);

// Captures the frame that is about to be presented into `cur_slot` (0/1), builds its
// luma pyramid and, when `have_prev` is set, estimates the optical flow between the
// previous frame and this one. On success with flow, the GL state stays saved and
// fg_gl_post_swap() restores it; otherwise the state is restored before returning.
// Returns 1 on success, 0 on a GL error.
int fg_gl_pre(int cur_slot, int have_prev);

// Draws the in-between frame into the back buffer and calls `swap` once more, then
// restores the GL state saved by fg_gl_pre(). Returns 1 when a generated frame was
// presented, 0 when there was nothing to do and -1 on a GL error.
int fg_gl_post_swap(void* handle, void (*swap)(void*), int cur_slot);

// Restores the GL state if a previous fg_gl_pre() left it saved. Safe to call always.
void fg_gl_restore(void);

#endif // RIX_FRAMEGEN_INTERNAL_H
