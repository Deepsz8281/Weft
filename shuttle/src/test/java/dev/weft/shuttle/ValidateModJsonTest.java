package dev.weft.shuttle;

import org.gradle.api.GradleException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ValidateModJsonTest {
    @TempDir Path root;
    private static final String MANIFEST = """
            {"schemaVersion":1,"id":"%s","version":"1.0.0","name":"Fixture","environment":"*",
             "entrypoints":{"main":["sample.Example$Nested"],"client":[],"server":[]},
             "mixins":["configs/test.mixins.json"],"depends":{"minecraft":"26.1.2"}}
            """;

    @Test
    void validatesClassesAndMixinConfigsAcrossSeparateOutputDirectories() throws IOException {
        var roots = outputs();
        Path manifest = Files.writeString(roots.get(1).resolve("weft.mod.json"), MANIFEST.formatted("0_"));
        assertDoesNotThrow(() -> ValidateModJson.validate(manifest, roots));
        Files.writeString(manifest, MANIFEST.formatted("x".repeat(64)));
        assertDoesNotThrow(() -> ValidateModJson.validate(manifest, roots));
    }

    @Test
    void rejectsBadIdsAndNamesTheFileAndField() throws IOException {
        var roots = outputs();
        for (String id : List.of("a", "x".repeat(65), "Upper", "weft", "minecraft")) {
            Path manifest = Files.writeString(roots.get(1).resolve("weft.mod.json"), MANIFEST.formatted(id));
            assertDiagnostic(manifest, roots, "id", "[a-z0-9_-]{2,64}");
        }
    }

    @Test
    void rejectsInvalidOrMissingMixinConfig() throws IOException {
        var roots = outputs();
        Path manifest = Files.writeString(roots.get(1).resolve("weft.mod.json"), MANIFEST.formatted("test"));
        Path config = roots.get(1).resolve("configs/test.mixins.json");
        Files.writeString(config, "{bad json");
        assertDiagnostic(manifest, roots, "mixins[0]", "invalid JSON");
        Files.delete(config);
        assertDiagnostic(manifest, roots, "mixins[0]", "was not found");
    }

    @Test
    void rejectsMissingEntrypointClass() throws IOException {
        var roots = outputs();
        Path manifest = Files.writeString(roots.get(1).resolve("weft.mod.json"), MANIFEST.formatted("test"));
        Files.delete(roots.get(0).resolve("sample/Example$Nested.class"));
        assertDiagnostic(manifest, roots, "entrypoints.main[0]", "compiled class 'sample.Example$Nested'");
    }

    @Test
    void requiresEveryEntrypointPhaseEvenIfEmpty() throws IOException {
        var roots = outputs();
        Path manifest = Files.writeString(roots.get(1).resolve("weft.mod.json"),
                MANIFEST.formatted("test").replace(",\"server\":[]", ""));
        assertDiagnostic(manifest, roots, "entrypoints.server", "required field is missing");
    }

    @Test
    void validatesDatagenWhenDeclaredButDoesNotRequireIt() throws IOException {
        var roots = outputs();
        String withDatagen = MANIFEST.formatted("test").replace("\"server\":[]", "\"server\":[],\"datagen\":[\"sample.Example$Nested\"]");
        Path manifest = Files.writeString(roots.get(1).resolve("weft.mod.json"), withDatagen);
        assertDoesNotThrow(() -> ValidateModJson.validate(manifest, roots));
        Files.writeString(manifest, withDatagen.replace("\"datagen\":[\"sample.Example$Nested\"]", "\"datagen\":[\"sample.Missing\"]"));
        assertDiagnostic(manifest, roots, "entrypoints.datagen[0]", "compiled class 'sample.Missing'");
    }

    @Test
    void substitutesOnlyTheLiteralVersionToken() throws IOException {
        try (var filter = new ShuttlePlugin.ModVersionFilter(new StringReader("\"${version}\" ${other}"))) {
            filter.setEscapedVersion("1.0.0");
            var result = new java.io.StringWriter();
            filter.transferTo(result);
            assertEquals("\"1.0.0\" ${other}", result.toString());
        }
    }

    private List<Path> outputs() throws IOException {
        Path classes = root.resolve("classes");
        Path resources = root.resolve("resources");
        Files.createDirectories(classes.resolve("sample"));
        Files.write(classes.resolve("sample/Example$Nested.class"), new byte[] {0});
        Files.createDirectories(resources.resolve("configs"));
        Files.writeString(resources.resolve("configs/test.mixins.json"), "{}");
        return List.of(classes, resources);
    }

    private static void assertDiagnostic(Path manifest, List<Path> roots, String field, String detail) {
        String message = assertThrows(GradleException.class, () -> ValidateModJson.validate(manifest, roots)).getMessage();
        assertTrue(message.startsWith(manifest + ": " + field + ":"), message);
        assertTrue(message.contains(detail), message);
    }
}
