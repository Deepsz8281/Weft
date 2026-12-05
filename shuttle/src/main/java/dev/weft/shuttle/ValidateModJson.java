package dev.weft.shuttle;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.InputFiles;
import org.gradle.api.tasks.PathSensitive;
import org.gradle.api.tasks.PathSensitivity;
import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

@DisableCachingByDefault(because = "Validates compiled classes and resources without producing outputs")
public abstract class ValidateModJson extends DefaultTask {
    private static final Pattern ID = Pattern.compile("[a-z0-9_-]{2,64}");
    private static final String IDENTIFIER = "\\p{javaJavaIdentifierStart}\\p{javaJavaIdentifierPart}*";
    private static final Pattern BINARY_NAME = Pattern.compile(IDENTIFIER + "(?:\\." + IDENTIFIER + ")*");
    private static final Set<String> RESERVED_IDS = Set.of("minecraft", "weft");
    /** The interface each Weft entrypoint phase instantiates; {@code datagen} contracts live in the API. */
    private static final Map<String, String> CONTRACTS = Map.of(
            "main", "dev/weft/api/ModInitializer",
            "client", "dev/weft/api/ClientModInitializer",
            "server", "dev/weft/api/DedicatedServerModInitializer");

    @InputFiles @PathSensitive(PathSensitivity.RELATIVE)
    public abstract ConfigurableFileCollection getModOutput();

    /** File names of weftInclude JARs; each must appear as META-INF/jars/<name> in the manifest's "jars". */
    @Input
    public abstract ListProperty<String> getIncludedJarNames();

    public ValidateModJson() {
        getIncludedJarNames().convention(List.of());
    }

    @TaskAction
    public void validate() {
        var roots = getModOutput().getFiles().stream().map(File::toPath).toList();
        var manifests = roots.stream().map(root -> root.resolve("weft.mod.json")).filter(Files::isRegularFile).toList();
        if (manifests.size() != 1) {
            throw new GradleException("weft.mod.json: expected exactly one root manifest in the main source set outputs, found "
                    + manifests + ". Put it at src/main/resources/weft.mod.json.");
        }
        validate(manifests.get(0), roots, getIncludedJarNames().get());
    }

    static void validate(Path manifest, List<Path> roots) {
        validate(manifest, roots, List.of());
    }

    static void validate(Path manifest, List<Path> roots, List<String> includedJars) {
        JsonObject mod = read(manifest, "$", manifest);
        // Check every section before failing, so one build reports every manifest problem.
        var problems = new java.util.ArrayList<String>();
        section(problems, () -> {
            JsonElement schema = required(manifest, mod, "schemaVersion", "schemaVersion");
            if (!(schema instanceof JsonPrimitive value) || !value.isNumber() || !"1".equals(value.getAsString())) {
                throw invalid(manifest, "schemaVersion", "expected the integer 1");
            }
        });
        section(problems, () -> {
            String id = text(manifest, required(manifest, mod, "id", "id"), "id");
            if (!ID.matcher(id).matches() || RESERVED_IDS.contains(id)) {
                throw invalid(manifest, "id", "expected [a-z0-9_-]{2,64} and not 'minecraft' or 'weft'; got '" + id + "'");
            }
        });
        section(problems, () -> {
            for (String field : List.of("version", "name")) {
                text(manifest, required(manifest, mod, field, field), field);
            }
        });
        section(problems, () -> {
            String side = text(manifest, required(manifest, mod, "environment", "environment"), "environment");
            if (!Set.of("*", "client", "server").contains(side)) {
                throw invalid(manifest, "environment", "expected '*', 'client', or 'server'");
            }
        });
        section(problems, () -> {
            JsonObject points = object(manifest, mod, "entrypoints");
            for (String phase : List.of("main", "client", "server", "datagen")) {
                if (phase.equals("datagen") && !points.has(phase)) continue;
                String field = "entrypoints." + phase;
                JsonArray entries = array(manifest, points, phase, field);
                for (int i = 0; i < entries.size(); i++) {
                    int index = i;
                    section(problems, () -> {
                        String indexedField = field + "[" + index + "]";
                        String name = text(manifest, entries.get(index), indexedField);
                        if (!BINARY_NAME.matcher(name).matches()) {
                            throw invalid(manifest, indexedField, "invalid binary class name '" + name + "'");
                        }
                        if (find(roots, name.replace('.', '/') + ".class") == null) {
                            throw invalid(manifest, indexedField, "compiled class '" + name + "' was not found in this mod's outputs");
                        }
                        String contract = CONTRACTS.get(phase);
                        if (contract != null) {
                            checkEntrypoint(manifest, indexedField, roots, name, contract);
                        }
                    });
                }
            }
        });
        section(problems, () -> {
            JsonArray mixins = array(manifest, mod, "mixins", "mixins");
            var names = new HashSet<>(Set.of("weft.mixins.json"));
            for (int i = 0; i < mixins.size(); i++) {
                String field = "mixins[" + i + "]";
                String name = text(manifest, mixins.get(i), field);
                if (!names.add(name)) {
                    throw invalid(manifest, field, "reserved or duplicate Mixin config '" + name + "'");
                }
                Path config;
                try {
                    config = find(roots, name);
                } catch (IllegalArgumentException e) {
                    throw invalid(manifest, field, "expected a relative resource path, got '" + name + "'");
                }
                if (config == null) {
                    throw invalid(manifest, field, "Mixin config '" + name + "' was not found in this mod's outputs");
                }
                read(manifest, field, config);
            }
        });
        section(problems, () -> {
            for (var dependency : object(manifest, mod, "depends").entrySet()) {
                String field = "depends." + dependency.getKey();
                if (!ID.matcher(dependency.getKey()).matches()) {
                    throw invalid(manifest, field, "invalid dependency ID; expected [a-z0-9_-]{2,64}");
                }
                text(manifest, dependency.getValue(), field);
            }
        });
        section(problems, () -> {
            for (String key : List.of("breaks", "recommends")) {
                if (!mod.has(key) || mod.get(key).isJsonNull()) {
                    continue;
                }
                for (var entry : object(manifest, mod, key).entrySet()) {
                    String field = key + "." + entry.getKey();
                    if (!ID.matcher(entry.getKey()).matches()) {
                        throw invalid(manifest, field, "invalid mod ID; expected [a-z0-9_-]{2,64}");
                    }
                    text(manifest, entry.getValue(), field);
                }
            }
        });
        section(problems, () -> {
            if (mod.has("accessWidener") && !mod.get("accessWidener").isJsonNull()) {
                String path = text(manifest, mod.get("accessWidener"), "accessWidener");
                Path file;
                try {
                    file = find(roots, path);
                } catch (IllegalArgumentException e) {
                    throw invalid(manifest, "accessWidener", "expected a relative resource path, got '" + path + "'");
                }
                if (file == null) {
                    throw invalid(manifest, "accessWidener", "'" + path + "' was not found in this mod's outputs");
                }
                try (var reader = Files.newBufferedReader(file, java.nio.charset.StandardCharsets.UTF_8)) {
                    new AccessWidener().read(reader, path);
                } catch (IOException e) {
                    throw invalid(manifest, "accessWidener", e.getMessage());
                }
            }
        });
        section(problems, () -> {
            var declaredJars = new HashSet<String>();
            if (mod.has("jars") && !mod.get("jars").isJsonNull()) {
                JsonArray jars = array(manifest, mod, "jars", "jars");
                for (int i = 0; i < jars.size(); i++) {
                    String path = text(manifest, jars.get(i), "jars[" + i + "]");
                    if (!path.endsWith(".jar") || path.startsWith("/") || path.contains("..") || path.contains("\\")) {
                        throw invalid(manifest, "jars[" + i + "]", "expected a relative .jar path such as META-INF/jars/lib.jar");
                    }
                    declaredJars.add(path);
                }
            }
            for (String name : includedJars) {
                if (!declaredJars.contains("META-INF/jars/" + name)) {
                    throw invalid(manifest, "jars", "weftInclude packages META-INF/jars/" + name + " but the manifest does not list it");
                }
            }
        });
        if (problems.size() == 1) {
            throw new GradleException(problems.get(0));
        }
        if (!problems.isEmpty()) {
            throw new GradleException(problems.size() + " problems in " + manifest + ":" + System.lineSeparator() + " - "
                    + String.join(System.lineSeparator() + " - ", problems));
        }
    }

    /** Runs one independent check and records its diagnostic instead of stopping the validation. */
    private static void section(List<String> problems, Runnable check) {
        try {
            check.run();
        } catch (GradleException e) {
            problems.add(e.getMessage());
        }
    }

    /**
     * Catches what the loader would only report at launch: an entrypoint Weft cannot instantiate, or one that
     * does not implement its phase's interface. A hierarchy that leaves this mod's outputs (a library or API
     * superclass) cannot be checked here and is accepted.
     */
    private static void checkEntrypoint(Path manifest, String field, List<Path> roots, String name, String contract) {
        ClassShape entry = shape(roots, name.replace('.', '/'));
        if (entry == null) {
            return;
        }
        if ((entry.access() & (org.objectweb.asm.Opcodes.ACC_INTERFACE | org.objectweb.asm.Opcodes.ACC_ABSTRACT)) != 0) {
            throw invalid(manifest, field, "'" + name + "' is abstract or an interface; Weft creates an instance of each entrypoint");
        }
        if ((entry.access() & org.objectweb.asm.Opcodes.ACC_PUBLIC) == 0 || !entry.publicNoArgConstructor()) {
            throw invalid(manifest, field, "'" + name + "' must be a public class with a public no-argument constructor");
        }
        var pending = new ArrayDeque<String>(List.of(name.replace('.', '/')));
        var seen = new HashSet<String>();
        boolean unknown = false;
        while (!pending.isEmpty()) {
            String type = pending.removeFirst();
            if (type.equals(contract)) {
                return;
            }
            if (!seen.add(type)) {
                continue;
            }
            ClassShape shape = shape(roots, type);
            if (shape == null) {
                // JDK types never implement Weft contracts; anything else outside the outputs is unknown here.
                unknown |= !type.startsWith("java/");
                continue;
            }
            if (shape.superName() != null) pending.add(shape.superName());
            pending.addAll(shape.interfaces());
        }
        if (!unknown) {
            throw invalid(manifest, field, "'" + name + "' must implement " + contract.replace('/', '.'));
        }
    }

    private record ClassShape(int access, String superName, List<String> interfaces, boolean publicNoArgConstructor) {}

    /** Reads a class from the outputs, or returns {@code null} if it is not there or not a readable class file. */
    private static ClassShape shape(List<Path> roots, String internalName) {
        Path file = find(roots, internalName + ".class");
        if (file == null) {
            return null;
        }
        try {
            var reader = new org.objectweb.asm.ClassReader(Files.readAllBytes(file));
            boolean[] constructor = {false};
            reader.accept(new org.objectweb.asm.ClassVisitor(org.objectweb.asm.Opcodes.ASM9) {
                @Override
                public org.objectweb.asm.MethodVisitor visitMethod(int access, String method, String descriptor,
                                                                   String signature, String[] exceptions) {
                    if (method.equals("<init>") && descriptor.equals("()V") && (access & org.objectweb.asm.Opcodes.ACC_PUBLIC) != 0) {
                        constructor[0] = true;
                    }
                    return null;
                }
            }, org.objectweb.asm.ClassReader.SKIP_CODE | org.objectweb.asm.ClassReader.SKIP_DEBUG | org.objectweb.asm.ClassReader.SKIP_FRAMES);
            return new ClassShape(reader.getAccess(), reader.getSuperName(), List.of(reader.getInterfaces()), constructor[0]);
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    private static Path find(List<Path> roots, String path) {
        for (Path root : roots) {
            try {
                Path file = CacheStore.inside(root, path);
                if (Files.isRegularFile(file)) {
                    return file;
                }
            } catch (IOException e) {
                throw new IllegalArgumentException(e);
            }
        }
        return null;
    }

    private static JsonObject read(Path manifest, String field, Path file) {
        try {
            return MinecraftMetadata.read(file);
        } catch (IOException e) {
            throw invalid(manifest, field, e.getMessage());
        }
    }

    private static JsonElement required(Path manifest, JsonObject object, String key, String field) {
        JsonElement value = object.get(key);
        if (value == null || value.isJsonNull()) {
            throw invalid(manifest, field, "required field is missing");
        }
        return value;
    }

    private static JsonObject object(Path manifest, JsonObject object, String field) {
        if (required(manifest, object, field, field) instanceof JsonObject result) {
            return result;
        }
        throw invalid(manifest, field, "expected an object");
    }

    private static JsonArray array(Path manifest, JsonObject object, String key, String field) {
        if (required(manifest, object, key, field) instanceof JsonArray result) {
            return result;
        }
        throw invalid(manifest, field, "expected an array");
    }

    private static String text(Path manifest, JsonElement value, String field) {
        if (value instanceof JsonPrimitive string && string.isString() && !string.getAsString().isBlank()) {
            return string.getAsString();
        }
        throw invalid(manifest, field, "expected a non-blank string");
    }

    private static GradleException invalid(Path manifest, String field, String message) {
        return new GradleException(manifest + ": " + field + ": " + message);
    }
}
