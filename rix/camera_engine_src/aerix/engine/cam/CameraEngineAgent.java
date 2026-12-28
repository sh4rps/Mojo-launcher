package aerix.engine.cam;

import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.IllegalClassFormatException;
import java.lang.instrument.Instrumentation;
import java.security.ProtectionDomain;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

public class CameraEngineAgent {
    public static void premain(String args, Instrumentation inst) {
        inst.addTransformer(new ClassFileTransformer() {
            public byte[] transform(ClassLoader loader, String className, Class<?> classBeingRedefined,
                                    ProtectionDomain protectionDomain, byte[] classfileBuffer)
                    throws IllegalClassFormatException {
                if (className == null) return null;
                String simple = className.substring(className.lastIndexOf('/') + 1);
                String targetMethod = null;
                boolean named = false;
                if (className.equals("net/minecraft/class_4604")) {
                    targetMethod = "method_23093";
                } else if (className.equals("net/minecraft/client/render/Frustum")) {
                    targetMethod = "isVisible";
                    named = true;
                } else {
                    // Obfuscated vanilla/Forge: not handled (class names are version-specific).
                    // No transform; CamBridge would not resolve the client class anyway.
                }
                if (targetMethod == null) return null;
                try {
                    ClassReader cr = new ClassReader(classfileBuffer);
                    ClassWriter cw = new ClassWriter(cr, ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
                    final String tm = targetMethod;
                    ClassVisitor cv = new ClassVisitor(Opcodes.ASM9, cw) {
                        public MethodVisitor visitMethod(int access, String name, String desc, String signature, String[] exceptions) {
                            MethodVisitor mv = super.visitMethod(access, name, desc, signature, exceptions);
                            if (mv == null) return null;
                            if (!name.equals(tm)) return mv;
                            if (!desc.matches("\\(L[^;]+;\\)Z")) return mv;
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
