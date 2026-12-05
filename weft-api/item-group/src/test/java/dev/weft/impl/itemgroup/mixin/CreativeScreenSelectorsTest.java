package dev.weft.impl.itemgroup.mixin;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CreativeScreenSelectorsTest {
    @Test
    void creativePageRedirectMatchesExactlyTheDrawingAndHitTestingCalls() throws IOException {
        var mixin = readClass("dev/weft/impl/itemgroup/mixin/CreativeModeInventoryScreenMixin");
        var redirect = mixin.methods.stream().filter(method -> method.visibleAnnotations != null)
                .flatMap(method -> method.visibleAnnotations.stream())
                .filter(annotation -> annotation.desc.equals("Lorg/spongepowered/asm/mixin/injection/Redirect;"))
                .findFirst().orElseThrow();
        var selected = (List<?>) value(redirect, "method");
        var at = (AnnotationNode) value(redirect, "at");
        assertEquals("INVOKE", value(at, "value"));
        var target = (String) value(at, "target");

        var vanilla = readClass("net/minecraft/client/gui/screens/inventory/CreativeModeInventoryScreen");
        int total = 0;
        for (var selector : selected) {
            var method = vanilla.methods.stream().filter(m -> selector.equals(m.name + m.desc))
                    .findFirst().orElseThrow(() -> new AssertionError("Missing Minecraft method " + selector));
            assertEquals(1, Arrays.stream(method.instructions.toArray()).filter(instruction ->
                    instruction instanceof MethodInsnNode call && target.equals("L" + call.owner + ";" + call.name + call.desc)).count(),
                    selector.toString());
            total++;
        }
        assertEquals(4, total);
        assertEquals(total, value(redirect, "require"));
        assertEquals(total, value(redirect, "allow"));
        assertTrue(selected.stream().noneMatch(selector -> selector.toString().startsWith("getTooltipFromContainerItem(")),
                "Item tooltips should still list tabs across all pages");
    }

    private static ClassNode readClass(String name) throws IOException {
        try (var bytes = CreativeScreenSelectorsTest.class.getClassLoader().getResourceAsStream(name + ".class")) {
            assertNotNull(bytes, name);
            var result = new ClassNode();
            new ClassReader(bytes).accept(result, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            return result;
        }
    }

    private static Object value(AnnotationNode annotation, String name) {
        for (int i = 0; i < annotation.values.size(); i += 2) {
            if (name.equals(annotation.values.get(i))) return annotation.values.get(i + 1);
        }
        throw new AssertionError("Missing annotation argument " + name);
    }
}
