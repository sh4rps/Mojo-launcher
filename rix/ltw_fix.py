#!/usr/bin/env python3
"""Makes the LTW renderer start with a desktop OpenGL context instead of a forced GLES one.

LTW builds since 2026-12-19 ("smarter config and context attrib handling") only report
EGL_OPENGL_BIT in eglGetConfigAttrib. GLESRenderSpec told MojoExec to force a GLES context for
every GLES renderer, so GLFW searched for an EGL_OPENGL_ES2_BIT config, found none, and the game
died at window creation with:
  GLFW error 65542: EGL: Failed to find support for OpenGL ES 2 or later
LTW wraps desktop OpenGL itself, so it has to be launched with use_gles = false.

usage: ltw_fix.py <aerix-source-dir>
"""
import os, sys

src = os.path.abspath(sys.argv[1])
gles_spec = os.path.join(src, 'app_pojavlauncher/src/main/java/net/kdt/pojavlaunch/game/renderer/impl/GLESRenderSpec.java')


def rd(p):
    return open(p, encoding='utf-8').read()


def wr(p, s):
    open(p, 'w', encoding='utf-8').write(s)


def sub1(p, old, new):
    s = rd(p)
    if old not in s:
        print('WARN pattern missing in', p, ':', old[:60].replace('\n', '\\n'))
        return
    wr(p, s.replace(old, new, 1))


sub1(gles_spec,
     '    public boolean setupRenderer() {\n        return MojoExec.prepareEgl(library(), nsBypass, true, glesVersion());\n    }',
     '    protected boolean useGlesContext() {\n        return true;\n    }\n    public boolean setupRenderer() {\n        return MojoExec.prepareEgl(library(), nsBypass, useGlesContext(), glesVersion());\n    }')
sub1(gles_spec,
     '        public String library() {\n            return "libltw.so";\n        }\n        protected int glesVersion() {\n            return 3;\n        }',
     '        public String library() {\n            return "libltw.so";\n        }\n        protected int glesVersion() {\n            return 3;\n        }\n        @Override\n        protected boolean useGlesContext() {\n            // LTW provides the desktop OpenGL 3.2 core API on top of GLES. Its EGL wrapper now\n            // advertises EGL_OPENGL_BIT configs only, so a forced GLES context request fails\n            // during GLFW EGL config selection.\n            return false;\n        }')
assert 'useGlesContext' in rd(gles_spec) and 'return false;' in rd(gles_spec), 'LTW GLES context patch not applied'
print('LTW renderer now requests a desktop OpenGL context (fixes EGL config failure)')
