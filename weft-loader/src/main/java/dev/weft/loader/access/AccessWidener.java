package dev.weft.loader.access;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.signature.SignatureReader;
import org.objectweb.asm.signature.SignatureWriter;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Widens access and injects interfaces at class-load time.
 *
 * <p>File format (Fabric-compatible header and entries, Minecraft's shipped names):
 * <pre>
 * accessWidener v2 named
 * accessible class net/minecraft/world/level/block/Block
 * accessible method net/minecraft/world/level/block/Block name (I)V
 * extendable method net/minecraft/world/level/block/Block name (I)V
 * accessible field net/minecraft/world/level/block/Block name I
 * mutable field net/minecraft/world/level/block/Block name I
 * </pre>
 * {@code transitive-} prefixes are accepted and treated like the plain directive. {@code #} starts a comment.
 *
 * <p>Also reads {@code classTweaker v1 official} with {@code inject-interface} directives.
 * Shuttle's native access-widener compiler still accepts the original access-widener format.
 */
public final class AccessWidener {
    private static final int VISIBILITY = Opcodes.ACC_PUBLIC | Opcodes.ACC_PROTECTED | Opcodes.ACC_PRIVATE;
    private static final int CLASS_ACCESSIBLE = 1, CLASS_EXTENDABLE = 2;
    private static final int MEMBER_ACCESSIBLE = 1, MEMBER_EXTENDABLE = 2, MEMBER_MUTABLE = 4;

    private final Map<String, Integer> classes = new HashMap<>();
    private final Map<String, Integer> methods = new HashMap<>();
    private final Map<String, Integer> fields = new HashMap<>();
    private final Map<String, Map<String, Injection>> interfaces = new HashMap<>();
    private final Set<String> owners = new HashSet<>();

    public boolean isEmpty() {
        return owners.isEmpty();
    }

    /** Internal names ({@code a/b/C}) of classes this widener changes. */
    public Set<String> targets() {
        return Set.copyOf(owners);
    }

    public void read(Reader input, String label) throws IOException {
        var reader = new BufferedReader(input);
        boolean header = false;
        boolean classTweaker = false;
        String line;
        int number = 0;
        while ((line = reader.readLine()) != null) {
            number++;
            int comment = line.indexOf('#');
            String content = (comment >= 0 ? line.substring(0, comment) : line).strip();
            if (content.isEmpty()) {
                continue;
            }
            String[] parts = content.split("\\s+");
            if (!header) {
                if (parts.length != 3 || !(parts[2].equals("named") || parts[2].equals("official"))) {
                    throw error(label, number, "expected accessWidener v1/v2 or classTweaker v1 in the official/named namespace");
                }
                classTweaker = parts[0].equals("classTweaker") && parts[1].equals("v1");
                if (!classTweaker && !(parts[0].equals("accessWidener") && parts[1].matches("v[12]"))) {
                    throw error(label, number, "unsupported access widener or class tweaker version: " + content);
                }
                header = true;
                continue;
            }
            String directive = parts[0].startsWith("transitive-") ? parts[0].substring("transitive-".length()) : parts[0];
            if (parts.length < 3) {
                throw error(label, number, "incomplete entry");
            }
            if (directive.equals("inject-interface")) {
                if (!classTweaker) throw error(label, number, "inject-interface requires classTweaker v1");
                expect(label, number, parts, 3);
                addInterface(parts[1], parts[2], label, number);
                continue;
            }
            String kind = parts[1];
            String owner = parts[2];
            if (owner.contains(".")) {
                throw error(label, number, "use internal names with '/', got '" + owner + "'");
            }
            switch (kind) {
                case "class" -> {
                    expect(label, number, parts, 3);
                    int flag = switch (directive) {
                        case "accessible" -> CLASS_ACCESSIBLE;
                        case "extendable" -> CLASS_EXTENDABLE;
                        default -> throw error(label, number, "classes can be 'accessible' or 'extendable'");
                    };
                    classes.merge(owner, flag, (a, b) -> a | b);
                }
                case "method" -> {
                    expect(label, number, parts, 5);
                    int flag = switch (directive) {
                        case "accessible" -> MEMBER_ACCESSIBLE;
                        case "extendable" -> MEMBER_EXTENDABLE;
                        default -> throw error(label, number, "methods can be 'accessible' or 'extendable'");
                    };
                    methods.merge(owner + "." + parts[3] + parts[4], flag, (a, b) -> a | b);
                    if (flag == MEMBER_EXTENDABLE) {
                        classes.merge(owner, CLASS_EXTENDABLE, (a, b) -> a | b);
                    }
                }
                case "field" -> {
                    expect(label, number, parts, 5);
                    int flag = switch (directive) {
                        case "accessible" -> MEMBER_ACCESSIBLE;
                        case "mutable" -> MEMBER_MUTABLE;
                        default -> throw error(label, number, "fields can be 'accessible' or 'mutable'");
                    };
                    fields.merge(owner + "." + parts[3] + ":" + parts[4], flag, (a, b) -> a | b);
                }
                default -> throw error(label, number, "unknown target kind '" + kind + "'");
            }
            owners.add(owner);
        }
        if (!header) {
            throw new IOException(label + ": empty access widener");
        }
    }

    private void addInterface(String owner, String declaration, String label, int number) throws IOException {
        int args = declaration.indexOf('<');
        String name = args == -1 ? declaration : declaration.substring(0, args);
        if (!internalName(owner) || !internalName(name)) {
            throw error(label, number, "interface injection requires internal class names: " + owner + " " + declaration);
        }
        String signature = "L" + declaration + ";";
        if (args != -1) {
            try {
                var writer = new SignatureWriter();
                new SignatureReader(signature).acceptType(writer);
                if (!writer.toString().equals(signature)) throw new IllegalArgumentException("trailing content");
            } catch (RuntimeException invalid) {
                throw error(label, number, "invalid injected interface signature '" + declaration + "'");
            }
        }
        mergeInterface(owner, name, new Injection(signature, args != -1, label + ":" + number));
        owners.add(owner);
    }

    private void mergeInterface(String owner, String name, Injection injection) {
        var previous = interfaces.computeIfAbsent(owner, ignored -> new LinkedHashMap<>()).putIfAbsent(name, injection);
        if (previous != null && !previous.signature.equals(injection.signature)) {
            throw new IllegalArgumentException(injection.source + ": conflicting injection of " + name + " into " + owner
                    + " (also declared in " + previous.source + ")");
        }
    }

    private static boolean internalName(String name) {
        return !name.isEmpty() && !name.startsWith("/") && !name.endsWith("/") && !name.contains("//")
                && name.chars().noneMatch(c -> c == '.' || c == ';' || c == '[' || c == '<' || c == '>');
    }

    private record Injection(String signature, boolean generic, String source) {}

    private static void expect(String label, int line, String[] parts, int length) throws IOException {
        if (parts.length != length) {
            throw error(label, line, "expected " + length + " tokens, found " + parts.length);
        }
    }

    private static IOException error(String label, int line, String message) {
        return new IOException(label + ":" + line + ": " + message);
    }

    /** Returns transformed bytes, or the same array when this widener does not touch the class. */
    public byte[] apply(String internalName, byte[] bytes) {
        if (!owners.contains(internalName) && !hasInnerTargets(bytes)) {
            return bytes;
        }
        var reader = new ClassReader(bytes);
        // Private methods are called with invokespecial; once widened they need virtual dispatch.
        // Collect them first because calls can precede the declaration in the class file.
        var widenedPrivate = new HashSet<String>();
        reader.accept(new ClassVisitor(Opcodes.ASM9) {
            @Override
            public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                if ((access & Opcodes.ACC_PRIVATE) != 0 && (access & Opcodes.ACC_STATIC) == 0 && !name.equals("<init>")
                        && methods.containsKey(internalName + "." + name + descriptor)) {
                    widenedPrivate.add(name + descriptor);
                }
                return null;
            }
        }, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        var writer = new ClassWriter(reader, 0);
        reader.accept(new Widening(writer, widenedPrivate), 0);
        return writer.toByteArray();
    }

    private boolean hasInnerTargets(byte[] bytes) {
        // InnerClasses attributes of outer classes must agree with widened nested classes.
        if (classes.isEmpty()) {
            return false;
        }
        var found = new boolean[1];
        new ClassReader(bytes).accept(new ClassVisitor(Opcodes.ASM9) {
            @Override
            public void visitInnerClass(String name, String outerName, String innerName, int access) {
                found[0] |= classes.containsKey(name);
            }
        }, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        return found[0];
    }

    private static int makePublic(int access) {
        return (access & ~VISIBILITY) | Opcodes.ACC_PUBLIC;
    }

    private static int makeProtectedOrPublic(int access) {
        return (access & Opcodes.ACC_PUBLIC) != 0 ? access : (access & ~VISIBILITY) | Opcodes.ACC_PROTECTED;
    }

    private int widenClass(String name, int access) {
        int flags = classes.getOrDefault(name, 0);
        if ((flags & (CLASS_ACCESSIBLE | CLASS_EXTENDABLE)) != 0) {
            access = makePublic(access);
        }
        if ((flags & CLASS_EXTENDABLE) != 0) {
            access &= ~Opcodes.ACC_FINAL;
        }
        return access;
    }

    private final class Widening extends ClassVisitor {
        private final Set<String> widenedPrivate;
        private String owner;

        private Widening(ClassVisitor next, Set<String> widenedPrivate) {
            super(Opcodes.ASM9, next);
            this.widenedPrivate = widenedPrivate;
        }

        @Override
        public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
            owner = name;
            var additions = AccessWidener.this.interfaces.get(name);
            if (additions != null) {
                var added = new LinkedHashMap<>(additions);
                for (String existing : interfaces) added.remove(existing);
                if (!added.isEmpty()) {
                    if (signature != null || added.values().stream().anyMatch(Injection::generic)) {
                        var updated = new StringBuilder();
                        if (signature == null) {
                            updated.append('L').append(superName).append(';');
                            for (String existing : interfaces) updated.append('L').append(existing).append(';');
                        } else {
                            updated.append(signature);
                        }
                        for (Injection injection : added.values()) updated.append(injection.signature);
                        signature = updated.toString();
                    }
                    int oldLength = interfaces.length;
                    interfaces = Arrays.copyOf(interfaces, oldLength + added.size());
                    for (String injected : added.keySet()) interfaces[oldLength++] = injected;
                }
            }
            super.visit(version, widenClass(name, access), name, signature, superName, interfaces);
        }

        @Override
        public void visitInnerClass(String name, String outerName, String innerName, int access) {
            int flags = classes.getOrDefault(name, 0);
            if ((flags & (CLASS_ACCESSIBLE | CLASS_EXTENDABLE)) != 0) {
                access = makePublic(access);
            }
            if ((flags & CLASS_EXTENDABLE) != 0) {
                access &= ~Opcodes.ACC_FINAL;
            }
            super.visitInnerClass(name, outerName, innerName, access);
        }

        @Override
        public FieldVisitor visitField(int access, String name, String descriptor, String signature, Object value) {
            int flags = fields.getOrDefault(owner + "." + name + ":" + descriptor, 0);
            if ((flags & MEMBER_ACCESSIBLE) != 0) {
                access = makePublic(access);
            }
            if ((flags & MEMBER_MUTABLE) != 0) {
                access &= ~Opcodes.ACC_FINAL;
            }
            return super.visitField(access, name, descriptor, signature, value);
        }

        @Override
        public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
            int flags = methods.getOrDefault(owner + "." + name + descriptor, 0);
            boolean special = name.equals("<init>") || (access & Opcodes.ACC_STATIC) != 0;
            if ((flags & MEMBER_ACCESSIBLE) != 0) {
                if ((access & Opcodes.ACC_PRIVATE) != 0 && !special && (flags & MEMBER_EXTENDABLE) == 0) {
                    // A formerly private method must not suddenly be overridable by subclasses.
                    access |= Opcodes.ACC_FINAL;
                }
                access = makePublic(access);
            }
            if ((flags & MEMBER_EXTENDABLE) != 0) {
                access = makeProtectedOrPublic(access) & ~Opcodes.ACC_FINAL;
            }
            MethodVisitor next = super.visitMethod(access, name, descriptor, signature, exceptions);
            return new MethodVisitor(Opcodes.ASM9, next) {
                @Override
                public void visitMethodInsn(int opcode, String insnOwner, String insnName, String insnDescriptor, boolean isInterface) {
                    if (opcode == Opcodes.INVOKESPECIAL && insnOwner.equals(owner) && !insnName.equals("<init>")
                            && widenedPrivate.contains(insnName + insnDescriptor)) {
                        opcode = isInterface ? Opcodes.INVOKEINTERFACE : Opcodes.INVOKEVIRTUAL;
                    }
                    super.visitMethodInsn(opcode, insnOwner, insnName, insnDescriptor, isInterface);
                }
            };
        }

    }

    /** Merges another widener into this one. */
    public void addAll(AccessWidener other) {
        other.classes.forEach((k, v) -> classes.merge(k, v, (a, b) -> a | b));
        other.methods.forEach((k, v) -> methods.merge(k, v, (a, b) -> a | b));
        other.fields.forEach((k, v) -> fields.merge(k, v, (a, b) -> a | b));
        other.interfaces.forEach((owner, declared) -> declared.forEach((name, injection) -> mergeInterface(owner, name, injection)));
        owners.addAll(other.owners);
    }
}
