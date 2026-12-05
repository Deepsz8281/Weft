package dev.weft.loader.fabric;

import dev.weft.loader.launch.LaunchSide;
import net.fabricmc.api.Environment;
import net.fabricmc.api.EnvironmentInterface;
import net.fabricmc.api.EnvironmentInterfaces;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Type;
import org.objectweb.asm.TypeReference;
import org.objectweb.asm.signature.SignatureReader;
import org.objectweb.asm.signature.SignatureVisitor;
import org.objectweb.asm.signature.SignatureWriter;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.TypeAnnotationNode;

import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Applies Fabric's physical-side annotations before class definition or inspection by Mixin. */
public final class FabricEnvironment {
    private static final byte[] MARKER = "Lnet/fabricmc/api/Environment".getBytes(StandardCharsets.US_ASCII);
    private static final String SIDE = Type.getDescriptor(Environment.class);
    private static final String INTERFACE = Type.getDescriptor(EnvironmentInterface.class);
    private static final String INTERFACES = Type.getDescriptor(EnvironmentInterfaces.class);

    private FabricEnvironment() {}

    public static byte[] strip(String name, byte[] bytes, LaunchSide side) throws WrongSideException {
        if (side == null || !mentionsEnvironment(bytes)) return bytes;
        var reader = new ClassReader(bytes);
        var node = new ClassNode();
        reader.accept(node, 0);
        String active = side.name();
        if (stripMember(node.invisibleAnnotations, node.visibleAnnotations, active)) {
            throw new WrongSideException(name, side);
        }
        boolean changed = node.fields.removeIf(field -> stripMember(field.invisibleAnnotations, field.visibleAnnotations, active));
        changed |= node.methods.removeIf(method -> stripMember(method.invisibleAnnotations, method.visibleAnnotations, active));
        var drop = new HashSet<String>();
        findInterfaces(node.invisibleAnnotations, active, drop);
        findInterfaces(node.visibleAnnotations, active, drop);
        if (!drop.isEmpty()) changed |= stripInterfaces(node, drop);
        if (!changed) return bytes;
        var writer = new ClassWriter(reader, 0);
        node.accept(writer);
        return writer.toByteArray();
    }

    private static boolean mentionsEnvironment(byte[] bytes) {
        for (int i = 0; i <= bytes.length - MARKER.length; i++) {
            int match = 0;
            while (match < MARKER.length && bytes[i + match] == MARKER[match]) match++;
            if (match == MARKER.length) return true;
        }
        return false;
    }

    private static boolean stripMember(List<AnnotationNode> invisible, List<AnnotationNode> visible, String side) {
        return wrongSide(invisible, side) || wrongSide(visible, side);
    }

    private static boolean wrongSide(List<AnnotationNode> annotations, String side) {
        return annotations != null && annotations.stream().anyMatch(annotation -> annotation.desc.equals(SIDE)
                && wrongSide(annotation, side));
    }

    private static boolean wrongSide(AnnotationNode annotation, String side) {
        return value(annotation, "value") instanceof String[] tag && tag.length == 2 && !side.equals(tag[1]);
    }

    private static Object value(AnnotationNode annotation, String key) {
        var values = annotation.values;
        for (int i = 0; values != null && i < values.size(); i += 2) {
            if (key.equals(values.get(i))) return values.get(i + 1);
        }
        return null;
    }

    private static void findInterfaces(List<?> annotations, String side, Set<String> drop) {
        if (annotations == null) return;
        for (Object entry : annotations) {
            if (!(entry instanceof AnnotationNode annotation)) continue;
            if (annotation.desc.equals(INTERFACE) && wrongSide(annotation, side) && value(annotation, "itf") instanceof Type type) {
                drop.add(type.getInternalName());
            } else if (annotation.desc.equals(INTERFACES) && value(annotation, "value") instanceof List<?> nested) {
                findInterfaces(nested, side, drop);
            }
        }
    }

    private static boolean stripInterfaces(ClassNode node, Set<String> drop) {
        int[] mapping = new int[node.interfaces.size()];
        int kept = 0;
        for (int i = 0; i < mapping.length; i++) mapping[i] = drop.contains(node.interfaces.get(i)) ? -1 : kept++;
        if (kept == mapping.length) return false;
        node.interfaces.removeIf(drop::contains);
        if (node.signature != null) {
            var writer = new SignatureWriter() {
                private int index;

                @Override public SignatureVisitor visitInterface() {
                    return mapping[index++] < 0 ? new SignatureWriter() : super.visitInterface();
                }
            };
            new SignatureReader(node.signature).accept(writer);
            node.signature = writer.toString();
        }
        renumberTypes(node.visibleTypeAnnotations, mapping);
        renumberTypes(node.invisibleTypeAnnotations, mapping);
        return true;
    }

    private static void renumberTypes(List<TypeAnnotationNode> annotations, int[] mapping) {
        if (annotations == null) return;
        annotations.removeIf(annotation -> {
            var type = new TypeReference(annotation.typeRef);
            if (type.getSort() != TypeReference.CLASS_EXTENDS || type.getSuperTypeIndex() < 0) return false;
            int index = mapping[type.getSuperTypeIndex()];
            if (index < 0) return true;
            annotation.typeRef = TypeReference.newSuperTypeReference(index).getValue();
            return false;
        });
    }

    public static final class WrongSideException extends ClassNotFoundException {
        WrongSideException(String name, LaunchSide side) {
            super(name + " is not available on the physical " + side.id());
        }
    }
}
