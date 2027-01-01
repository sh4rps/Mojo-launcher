package aerix.engine.cam;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.IllegalClassFormatException;
import java.lang.instrument.Instrumentation;
import java.security.ProtectionDomain;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

public class CameraEngineAgent {
    public static void premain(String args, Instrumentation inst) {
        installBootBridge(inst);
        CamBridge.setInstrumentation(inst);
        inst.addTransformer(new ClassFileTransformer() {
            public byte[] transform(ClassLoader loader, String className, Class<?> classBeingRedefined,
                                    ProtectionDomain protectionDomain, byte[] classfileBuffer)
                    throws IllegalClassFormatException {
                if (className == null || classfileBuffer == null) return null;
                // Never touch the JDK, the agent itself or other libraries: only game classes are
                // candidates for the camera cull / world blur hooks.
                if (className.startsWith("java/") || className.startsWith("javax/")
                        || className.startsWith("jdk/") || className.startsWith("sun/")
                        || className.startsWith("com/sun/") || className.startsWith("org/")
                        || className.startsWith("aerix/")) return null;
                // Bundled ASM knows class versions up to Java 23. Newer game classes (Java 25+)
                // use the same class-file format, so hand ASM a lower version and put the real
                // version back on the returned bytes.
                int origMajor = ((classfileBuffer[6] & 0xff) << 8) | (classfileBuffer[7] & 0xff);
                byte[] asmBuf = classfileBuffer;
                if (origMajor > 67 && classfileBuffer.length > 8) {
                    asmBuf = classfileBuffer.clone();
                    asmBuf[6] = 0;
                    asmBuf[7] = 65;
                }

                // In-game world motion blur: hook the frame start of the GUI renderer, before any
                // HUD/menu is drawn, so only the 3D world is blurred and the GUI stays sharp.
                if (isGuiRenderer(className)) {
                    try {
                        byte[] patched = instrumentGuiRenderer(asmBuf);
                        if (patched != null) return restoreVersion(patched, origMajor);
                    } catch (Throwable ignored) {
                    }
                }

                boolean isFrustumLike = false;
                try {
                    ClassReader probe = new ClassReader(asmBuf);
                    final int[] doubleFields = {0};
                    final boolean[] hasFrustumField = {false};
                    final boolean[] hasBoxMethod = {false};
                    ClassVisitor pv = new ClassVisitor(Opcodes.ASM9) {
                        public FieldVisitor visitField(int access, String name, String desc, String sig, Object value) {
                            if ("D".equals(desc)) doubleFields[0]++;
                            if (desc != null && desc.contains("FrustumIntersection")) hasFrustumField[0] = true;
                            return super.visitField(access, name, desc, sig, value);
                        }
                        public MethodVisitor visitMethod(int access, String name, String desc, String sig, String[] ex) {
                            if ((access & Opcodes.ACC_STATIC) == 0 && desc != null && desc.matches("\\(L[^;]+;\\)Z")) {
                                hasBoxMethod[0] = true;
                            }
                            return super.visitMethod(access, name, desc, sig, ex);
                        }
                    };
                    probe.accept(pv, ClassReader.SKIP_CODE);
                    isFrustumLike = hasFrustumField[0] && doubleFields[0] >= 3 && hasBoxMethod[0];
                } catch (Throwable ignored) { }
                boolean namedTarget = className.equals("net/minecraft/class_4604")
                        || className.equals("net/minecraft/client/render/Frustum");
                if (!isFrustumLike && !namedTarget) return null;
                String targetMethod = className.equals("net/minecraft/class_4604") ? "method_23093"
                        : className.equals("net/minecraft/client/render/Frustum") ? "isVisible" : null;
                try {
                    ClassReader cr = new ClassReader(asmBuf);
                    ClassWriter cw = new ClassWriter(cr, ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
                    final String tm = targetMethod;
                    ClassVisitor cv = new ClassVisitor(Opcodes.ASM9, cw) {
                        public MethodVisitor visitMethod(int access, String name, String desc, String signature, String[] exceptions) {
                            MethodVisitor mv = super.visitMethod(access, name, desc, signature, exceptions);
                            if (mv == null) return null;
                            boolean match = (access & Opcodes.ACC_STATIC) == 0
                                    && desc != null && desc.matches("\\(L[^;]+;\\)Z");
                            if (tm != null) match = match && name.equals(tm);
                            if (!match) return mv;
                            return new MethodVisitor(Opcodes.ASM9, mv) {
                                public void visitCode() {
                                    super.visitCode();
                                    mv.visitVarInsn(Opcodes.ALOAD, 0);
                                    mv.visitVarInsn(Opcodes.ALOAD, 1);
                                    mv.visitMethodInsn(Opcodes.INVOKESTATIC, "aerix/engine/boot/BootBridge", "behind",
                                            "(Ljava/lang/Object;Ljava/lang/Object;)Z", false);
                                    org.objectweb.asm.Label skip = new org.objectweb.asm.Label();
                                    mv.visitJumpInsn(Opcodes.IFEQ, skip);
                                    mv.visitInsn(Opcodes.ICONST_0);
                                    mv.visitInsn(Opcodes.IRETURN);
                                    mv.visitLabel(skip);
                                }
                            };
                        }
                    };
                    cr.accept(cv, 0);
                    return restoreVersion(cw.toByteArray(), origMajor);
                } catch (Throwable t) {
                    return null;
                }
            }
        }, true);
    }

    private static void installBootBridge(Instrumentation inst) {
        if (inst == null) return;
        // Prefer exposing the whole agent jar to the bootstrap class loader: this makes
        // BootBridge (and every other agent class) available to transformed game classes
        // without creating a temp file, which can fail on Android's sandboxed JVM.
        try {
            java.net.URL url = CameraEngineAgent.class.getProtectionDomain().getCodeSource().getLocation();
            if (url != null && "file".equals(url.getProtocol())) {
                File jar = new File(url.toURI());
                if (jar.isFile()) {
                    inst.appendToBootstrapClassLoaderSearch(new JarFile(jar));
                    return;
                }
            }
        } catch (Throwable ignored) {
        }
        // Fallback: build a tiny bootstrap jar that contains only BootBridge.
        try {
            InputStream in = CameraEngineAgent.class.getResourceAsStream("/aerix/engine/boot/BootBridge.class");
            if (in == null) return;
            File jar = File.createTempFile("rix_camera_boot", ".jar");
            jar.deleteOnExit();
            try {
                JarOutputStream out = new JarOutputStream(new FileOutputStream(jar));
                try {
                    out.putNextEntry(new JarEntry("aerix/engine/boot/BootBridge.class"));
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                    out.closeEntry();
                } finally {
                    out.close();
                }
            } finally {
                in.close();
            }
            inst.appendToBootstrapClassLoaderSearch(new JarFile(jar));
        } catch (Throwable ignored) {
        }
    }

    private static byte[] restoreVersion(byte[] out, int major) {
        if (major > 67 && out != null && out.length > 8) {
            out[6] = (byte) ((major >>> 8) & 0xff);
            out[7] = (byte) (major & 0xff);
        }
        return out;
    }

    private static boolean isGuiRenderer(String className) {
        return className.equals("net/minecraft/client/gui/render/GuiRenderer")
                || className.equals("net/minecraft/client/render/GuiRenderer")
                || className.equals("net/minecraft/class_11228")
                || className.equals("gpp");
    }

    private static boolean isGuiRenderMethod(String name, String desc) {
        if (name == null || desc == null) return false;
        if (name.equals("render") && desc.equals("()V")) return true;
        if (!desc.equals("(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V")) return false;
        return name.equals("render") || name.equals("method_70890") || name.equals("a");
    }

    private static byte[] instrumentGuiRenderer(byte[] classfileBuffer) {
        ClassReader cr = new ClassReader(classfileBuffer);
        ClassWriter cw = new ClassWriter(cr, ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
        final boolean[] injected = {false};
        ClassVisitor cv = new ClassVisitor(Opcodes.ASM9, cw) {
            public MethodVisitor visitMethod(int access, String name, String desc, String signature, String[] exceptions) {
                MethodVisitor mv = super.visitMethod(access, name, desc, signature, exceptions);
                if (mv == null || !isGuiRenderMethod(name, desc)) return mv;
                return new MethodVisitor(Opcodes.ASM9, mv) {
                    public void visitCode() {
                        super.visitCode();
                        mv.visitMethodInsn(Opcodes.INVOKESTATIC, "aerix/engine/boot/BootBridge",
                                "beforeGui", "()V", false);
                        injected[0] = true;
                    }
                };
            }
        };
        cr.accept(cv, 0);
        return injected[0] ? cw.toByteArray() : null;
    }
}
