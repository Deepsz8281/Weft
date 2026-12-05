package dev.weft.loader.access;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import java.io.IOException;
import java.io.StringReader;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class AccessWidenerTest {
    private static final String OWNER = "sample/Target";

    @Test
    void widensClassFieldsAndMethods() throws Exception {
        var widener = widener("""
                accessWidener v2 named
                # comment
                extendable class sample/Target
                accessible field sample/Target secret I
                mutable field sample/Target secret I
                accessible method sample/Target hidden ()I
                transitive-extendable method sample/Target hook ()V
                """);
        byte[] widened = widener.apply(OWNER, target());
        var access = access(widened);
        assertEquals(Opcodes.ACC_PUBLIC | Opcodes.ACC_SUPER, access.get("class"));
        assertEquals(Opcodes.ACC_PUBLIC, access.get("secret"));
        assertEquals(Opcodes.ACC_PUBLIC | Opcodes.ACC_FINAL, access.get("hidden()I"));
        assertEquals(Opcodes.ACC_PROTECTED, access.get("hook()V"));
        assertEquals(Opcodes.INVOKEVIRTUAL, callOpcode(widened));

        // The transformed class still verifies and runs.
        var loader = new ClassLoader(getClass().getClassLoader()) {
            Class<?> define() {
                return defineClass("sample.Target", widened, 0, widened.length);
            }
        };
        Class<?> type = loader.define();
        Object instance = type.getConstructor().newInstance();
        assertEquals(7, type.getMethod("call").invoke(instance));
    }

    @Test
    void leavesOtherClassesAlone() throws IOException {
        var widener = widener("accessWidener v1 named\naccessible class other/Thing\n");
        byte[] bytes = target();
        assertSame(bytes, widener.apply(OWNER, bytes));
    }

    @Test
    void reportsBadLinesWithLocation() {
        var error = assertThrows(IOException.class, () -> widener("accessWidener v2 named\nmutable method a/B c ()V\n"));
        assertEquals("test.aw:2: methods can be 'accessible' or 'extendable'", error.getMessage());
        assertThrows(IOException.class, () -> widener("not a header\n"));
        assertThrows(IOException.class, () -> widener("accessWidener v2 named\naccessible class a.b.C\n"));
    }

    @Test
    void classTweakerAddsVerifiableGenericInterfacesWithoutDuplicates() throws Exception {
        var tweaker = widener("""
                classTweaker v1 official
                inject-interface sample/Target java/util/function/Supplier<Ljava/lang/String;>
                transitive-inject-interface sample/Target java/io/Serializable
                """);
        tweaker.addAll(tweaker);
        var loader = new ClassLoader(getClass().getClassLoader()) {
            Class<?> define() {
                var bytes = tweaker.apply(OWNER, tweaker.apply(OWNER, target()));
                return defineClass("sample.Target", bytes, 0, bytes.length);
            }
        };
        assertArrayEquals(new Class<?>[]{java.util.function.Supplier.class, java.io.Serializable.class}, loader.define().getInterfaces());
        assertEquals("java.util.function.Supplier<java.lang.String>", loader.loadClass("sample.Target").getGenericInterfaces()[0].getTypeName());
        assertThrows(IOException.class, () -> widener("accessWidener v2 official\ninject-interface sample/Target java/io/Serializable\n"));
        assertThrows(IOException.class, () -> widener("classTweaker v1 official\ninject-interface sample/Target java/util/List<bad>\n"));
    }

    private static AccessWidener widener(String text) throws IOException {
        var widener = new AccessWidener();
        widener.read(new StringReader(text), "test.aw");
        return widener;
    }

    /** final class Target { private final int secret = 7; private int hidden(); final void hook(); public int call() { return hidden(); } } */
    private static byte[] target() {
        var writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
        writer.visit(Opcodes.V21, Opcodes.ACC_FINAL | Opcodes.ACC_SUPER, OWNER, null, "java/lang/Object", null);
        writer.visitField(Opcodes.ACC_PRIVATE | Opcodes.ACC_FINAL, "secret", "I", null, null).visitEnd();
        MethodVisitor init = writer.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        init.visitCode();
        init.visitVarInsn(Opcodes.ALOAD, 0);
        init.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
        init.visitVarInsn(Opcodes.ALOAD, 0);
        init.visitIntInsn(Opcodes.BIPUSH, 7);
        init.visitFieldInsn(Opcodes.PUTFIELD, OWNER, "secret", "I");
        init.visitInsn(Opcodes.RETURN);
        init.visitMaxs(0, 0);
        init.visitEnd();
        MethodVisitor call = writer.visitMethod(Opcodes.ACC_PUBLIC, "call", "()I", null, null);
        call.visitCode();
        call.visitVarInsn(Opcodes.ALOAD, 0);
        call.visitMethodInsn(Opcodes.INVOKESPECIAL, OWNER, "hidden", "()I", false);
        call.visitInsn(Opcodes.IRETURN);
        call.visitMaxs(0, 0);
        call.visitEnd();
        MethodVisitor hidden = writer.visitMethod(Opcodes.ACC_PRIVATE, "hidden", "()I", null, null);
        hidden.visitCode();
        hidden.visitVarInsn(Opcodes.ALOAD, 0);
        hidden.visitFieldInsn(Opcodes.GETFIELD, OWNER, "secret", "I");
        hidden.visitInsn(Opcodes.IRETURN);
        hidden.visitMaxs(0, 0);
        hidden.visitEnd();
        MethodVisitor hook = writer.visitMethod(Opcodes.ACC_FINAL, "hook", "()V", null, null);
        hook.visitCode();
        hook.visitInsn(Opcodes.RETURN);
        hook.visitMaxs(0, 0);
        hook.visitEnd();
        writer.visitEnd();
        return writer.toByteArray();
    }

    private static Map<String, Integer> access(byte[] bytes) {
        var result = new HashMap<String, Integer>();
        new ClassReader(bytes).accept(new ClassVisitor(Opcodes.ASM9) {
            @Override
            public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
                result.put("class", access);
            }

            @Override
            public FieldVisitor visitField(int access, String name, String descriptor, String signature, Object value) {
                result.put(name, access);
                return null;
            }

            @Override
            public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                result.put(name + descriptor, access);
                return null;
            }
        }, 0);
        return result;
    }

    private static int callOpcode(byte[] bytes) {
        var opcode = new AtomicInteger(-1);
        new ClassReader(bytes).accept(new ClassVisitor(Opcodes.ASM9) {
            @Override
            public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                if (!name.equals("call")) {
                    return null;
                }
                return new MethodVisitor(Opcodes.ASM9) {
                    @Override
                    public void visitMethodInsn(int op, String owner, String insn, String desc, boolean itf) {
                        opcode.set(op);
                    }
                };
            }
        }, 0);
        return opcode.get();
    }
}
