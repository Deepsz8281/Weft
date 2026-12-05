package dev.weft.shuttle;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import org.gradle.api.GradleException;
import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.provider.MapProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Classpath;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.JavaExec;
import org.gradle.api.tasks.TaskAction;
import org.gradle.api.tasks.options.Option;
import org.gradle.work.DisableCachingByDefault;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import java.util.stream.Collectors;

@DisableCachingByDefault(because = "Starts a game process and verifies files in a shared download cache")
public abstract class RunMinecraft extends JavaExec {
    private static final List<String> HOTSPOT_OPTIONS = List.of("--enable-native-access=ALL-UNNAMED", "--sun-misc-unsafe-memory-access=allow");

    @Internal public abstract DirectoryProperty getCacheDirectory();
    @Internal public abstract DirectoryProperty getGameDirectory();
    @Internal public abstract DirectoryProperty getDatagenOutput();
    @Input public abstract Property<String> getVersionJson();
    @Input public abstract Property<String> getLoaderVersion();
    @Input public abstract Property<Boolean> getOffline();
    @Input public abstract Property<Boolean> getClient();
    @Input public abstract Property<Boolean> getPrepareOnly();
    @Input public abstract MapProperty<String, String> getHost();
    @Classpath public abstract ConfigurableFileCollection getModRuntime();
    @Classpath public abstract ConfigurableFileCollection getModJars();
    /** Jar-in-Jar dependencies: mods join {@code weft.dev.jars}, plain libraries join the classpath. */
    @Classpath public abstract ConfigurableFileCollection getIncludedJars();
    @Internal public abstract ConfigurableFileCollection getModOutput();

    public RunMinecraft() {
        getPrepareOnly().convention(false);
    }

    @Option(option = "prepare-only", description = "Verifies and provisions Minecraft without starting it.")
    public void prepareOnlyOption(boolean prepareOnly) {
        getPrepareOnly().set(prepareOnly);
    }

    private static boolean isMod(Path jar) {
        try (var file = new java.util.jar.JarFile(jar.toFile(), false)) {
            return file.getJarEntry("weft.mod.json") != null || file.getJarEntry("fabric.mod.json") != null;
        } catch (IOException e) {
            throw new GradleException("Cannot read included JAR " + jar + ": " + e.getMessage(), e);
        }
    }

    @Override @TaskAction
    public void exec() {
        try {
            Path gameDir = Files.createDirectories(getGameDirectory().get().getAsFile().toPath());
            boolean client = getClient().get();
            boolean datagen = getDatagenOutput().isPresent();
            boolean prepareOnly = getPrepareOnly().get();
            if (!client && !prepareOnly && !acceptedEula(gameDir)) {
                return;
            }
            var cache = new CacheStore(getCacheDirectory().get().getAsFile().toPath(), getOffline().get(), getLogger());
            var minecraft = new MinecraftFiles(cache, getLogger(), getVersionJson().get());
            var classpath = new LinkedHashSet<Path>();
            var vm = new ArrayList<String>();
            var gameArgs = new ArrayList<String>();
            if (datagen) {
                var game = minecraft.client(MojangPlatform.from(getHost().get()));
                classpath.add(game.jar());
                classpath.addAll(game.libraries());
                vm.add("-Djava.awt.headless=true");
                gameArgs.add(getDatagenOutput().get().getAsFile().getAbsolutePath());
            } else if (client) {
                prepareClient(gameDir, minecraft, classpath, vm, gameArgs);
            } else {
                classpath.addAll(minecraft.server());
                gameArgs.add("nogui");
            }
            for (String option : HOTSPOT_OPTIONS) {
                if (!vm.contains(option)) {
                    vm.add(option);
                }
            }
            getModRuntime().forEach(file -> classpath.add(file.toPath()));
            if (prepareOnly) {
                getLogger().lifecycle("[Shuttle] Verified the Minecraft {} runtime for {} (not started)",
                        datagen ? "datagen" : client ? "client" : "server", minecraft.version());
                return;
            }
            // A dev mod is discovered by Weft, not by the application class loader (including on the wrong side).
            var jars = new ArrayList<>(getModJars().getFiles().stream().map(File::toPath).toList());
            for (File included : getIncludedJars().getFiles()) {
                if (isMod(included.toPath())) {
                    jars.add(included.toPath());
                } else {
                    classpath.add(included.toPath());
                }
            }
            if (!jars.isEmpty()) {
                vm.add("-Dweft.dev.jars=" + joinedPaths(jars));
            }
            var output = getModOutput().getFiles().stream().map(File::toPath).filter(Files::isDirectory).toList();
            if (output.stream().anyMatch(dir -> Files.isRegularFile(dir.resolve("weft.mod.json"))
                    || Files.isRegularFile(dir.resolve("fabric.mod.json")))) {
                vm.add("-Dweft.dev.mods=" + joinedPaths(output));
            } else if (!output.isEmpty()) {
                throw new GradleException("Missing weft.mod.json or fabric.mod.json in the main source set outputs: " + output);
            }

            // Gradle's long-command fallback is a pathing JAR. Weft needs the real entries on java.class.path,
            // so pass ONE -cp option in a Java launcher argfile instead. The JavaExec toolchain and debug options still apply.
            getClasspath().forEach(file -> classpath.add(file.toPath()));
            setClasspath(getObjectFactory().fileCollection());
            vm.add("-cp");
            vm.add(joinedPaths(classpath));
            gameArgs.addAll(getArgs());
            setArgs(gameArgs);
            setWorkingDir(gameDir.toFile());
            if (!client) {
                setStandardInput(System.in);
            }
            try (var argFile = JavaArgumentFile.write(getTemporaryDir().toPath(), vm)) {
                String arg = argFile.argument();
                getJvmArgumentProviders().add(() -> List.of(arg));
                getLogger().lifecycle("[Shuttle] Starting {} with Java {} in {}", getMainClass().get(),
                        getJavaLauncher().get().getMetadata().getLanguageVersion(), gameDir);
                super.exec();
            }
        } catch (IOException e) {
            throw new GradleException("Could not prepare the Weft run: " + e.getMessage(), e);
        }
    }

    private void prepareClient(Path gameDir, MinecraftFiles minecraft, LinkedHashSet<Path> classpath,
                               List<String> vm, List<String> args) throws IOException {
        MojangPlatform platform = MojangPlatform.from(getHost().get());
        var client = minecraft.client(platform);
        classpath.add(client.jar());
        classpath.addAll(client.libraries());
        var assets = minecraft.assets();
        Path natives = Files.createDirectories(gameDir.resolve("natives"));
        client.extractLegacyNatives(natives);
        var variables = Map.of("${natives_directory}", natives.toString(), "${launcher_name}", "weft-shuttle",
                "${launcher_version}", getLoaderVersion().get());
        var entries = minecraft.metadata().getAsJsonObject("arguments").getAsJsonArray("jvm");
        for (var entry : entries) {
            if (entry.isJsonPrimitive()) {
                addJvmArgument(vm, entry, variables);
            } else {
                var conditional = entry.getAsJsonObject();
                if (platform.allows(conditional.getAsJsonArray("rules"))) {
                    var value = conditional.get("value");
                    if (value instanceof JsonArray arguments) {
                        arguments.forEach(argument -> addJvmArgument(vm, argument, variables));
                    } else {
                        addJvmArgument(vm, value, variables);
                    }
                }
            }
        }
        Path logging = minecraft.loggingConfiguration();
        if (logging != null) {
            vm.add(minecraft.metadata().getAsJsonObject("logging").getAsJsonObject("client")
                    .get("argument").getAsString().replace("${path}", logging.toString()));
        }
        String uuid = UUID.nameUUIDFromBytes("OfflinePlayer:Dev".getBytes(StandardCharsets.UTF_8)).toString();
        args.addAll(List.of("--gameDir", gameDir.toString(), "--assetsDir", assets.root().toString(),
                "--assetIndex", assets.index(), "--version", minecraft.version(), "--username", "Dev",
                "--accessToken", "0", "--userType", "legacy", "--uuid", uuid, "--versionType", "Weft"));
    }

    private static void addJvmArgument(List<String> vm, JsonElement entry, Map<String, String> variables) {
        String value = entry.getAsString();
        // The launcher classpath contains Weft and the mod's runtime dependencies as well as Minecraft.
        if (value.equals("-cp") || value.equals("-classpath") || value.equals("--class-path") || value.equals("${classpath}")) {
            return;
        }
        for (var variable : variables.entrySet()) {
            value = value.replace(variable.getKey(), variable.getValue());
        }
        vm.add(value);
    }

    private boolean acceptedEula(Path gameDir) throws IOException {
        Path eula = gameDir.resolve("eula.txt");
        var properties = new Properties();
        if (Files.isRegularFile(eula)) {
            try (var input = Files.newBufferedReader(eula)) {
                properties.load(input);
            }
        }
        if (Boolean.parseBoolean(properties.getProperty("eula"))) {
            return true;
        }
        getLogger().lifecycle("[Shuttle] Server not started. Review https://aka.ms/MinecraftEULA. "
                + "If you accept it, create or edit {} with eula=true and run again. Shuttle does not write this file.", eula);
        return false;
    }

    private static String joinedPaths(Iterable<Path> paths) {
        var entries = new ArrayList<Path>();
        paths.forEach(entries::add);
        return entries.stream().map(Path::toString).peek(path -> {
            if (path.contains(File.pathSeparator)) {
                throw new GradleException("Cannot use a JVM classpath or mod output path containing '" + File.pathSeparator + "': " + path);
            }
        }).collect(Collectors.joining(File.pathSeparator));
    }
}
