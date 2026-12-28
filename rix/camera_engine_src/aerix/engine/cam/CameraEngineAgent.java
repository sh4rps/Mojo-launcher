package aerix.engine.cam;

import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.IllegalClassFormatException;
import java.lang.instrument.Instrumentation;
import java.security.ProtectionDomain;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

public class CameraEngineAgent {
    public static void premain(String args, Instrumentation inst) {
        CamBridge.setInstrumentation(inst);
        inst.addTransformer(new ClassFileTransformer() {
            public byte[] transform(ClassLoader loader, String className, Class<?> classBeingRedefined,
                                    ProtectionDomain protectionDomain, byte[] classfileBuffer)
                    throws IllegalClassFormatException {
                if (className == null || classfileBuffer == null) return null;
                boolean isFrustumLike = false;
                try {
                    ClassReader probe = new ClassReader(classfileBuffer);
                    final int[] doubleFields = {0};
                    final boolean[] hasBoxMethod = {false};
                    ClassVisitor pv = new ClassVisitor(Opcodes.ASM9) {
                        public FieldVisitor visitField(int access, String name, String desc, String sig, Object value) {
                            if ("D".equals(desc)) doubleFields[0]++;
                            return super.visitField(access, name, desc, sig, value);
                        }
                        public MethodVisitor visitMethod(int access, String name, String desc, String sig, String[] ex) {
                            if (desc != null && desc.matches("\\(L[^;]+;\\)Z")) hasBoxMethod[0] = true;
                            return super.visitMethod(access, name, desc, sig, ex);
                        }
                    };
                    probe.accept(pv, ClassReader.SKIP_CODE);
                    isFrustumLike = doubleFields[0] >= 3 && hasBoxMethod[0];
                } catch (Throwable ignored) { }
                boolean namedTarget = className.equals("net/minecraft/class_4604")
                        || className.equals("net/minecraft/client/render/Frustum");
                if (!isFrustumLike && !namedTarget) return null;
                String targetMethod = className.equals("net/minecraft/class_4604") ? "method_23093"
                        : className.equals("net/minecraft/client/render/Frustum") ? "isVisible" : null;
                try {
                    ClassReader cr = new ClassReader(classfileBuffer);
                    ClassWriter cw = new ClassWriter(cr, ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
                    final String tm = targetMethod;
                    ClassVisitor cv = new ClassVisitor(Opcodes.ASM9, cw) {
                        public MethodVisitor visitMethod(int access, String name, String desc, String signature, String[] exceptions) {
                            MethodVisitor mv = super.visitMethod(access, name, desc, signature, exceptions);
                            if (mv == null) return null;
                            boolean match = desc != null && desc.matches("\\(L[^;]+;\\)Z");
                            if (tm != null) match = match && name.equals(tm);
                            if (!match) return mv;
                            return new MethodVisitor(Opcodes.ASM9, mv) {
                                public void visitCode() {
                                    super.visitCode();
                                    mv.visitVarInsn(Opcodes.ALOAD, 0);
                                    mv.visitVarInsn(Opcodes.ALOAD, 1);
                                    mv.visitMethodInsn(Opcodes.INVOKESTATIC, "aerix/engine/cam/CamBridge", "behind",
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
                    return cw.toByteArray();
                } catch (Throwable t) {
                    return null;
                }
            }
        }, true);
    }
}
