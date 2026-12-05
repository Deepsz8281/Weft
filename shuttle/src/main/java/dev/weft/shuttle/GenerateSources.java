package dev.weft.shuttle;

import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.provider.MapProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Classpath;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.Nested;
import org.gradle.api.tasks.TaskAction;
import org.gradle.jvm.toolchain.JavaLauncher;
import org.gradle.process.ExecOperations;
import org.gradle.work.DisableCachingByDefault;

import javax.inject.Inject;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipFile;

@DisableCachingByDefault(because = "Vineflower output is shared in Shuttle's checksum-verified download cache")
public abstract class GenerateSources extends DefaultTask {
    static final String VINEFLOWER = "org.vineflower:vineflower:1.12.0";
    private static final String TOOL_SHA256 = "1dfcfe974395734fa467ce620661c7623d05ba83670de0529b1fbd63ff548b9d";
    private static final String RECIPE = "shuttle-sources-v2";

    @Internal public abstract DirectoryProperty getCacheDirectory();
    @Input public abstract Property<String> getVersionJson();
    @Input public abstract Property<Boolean> getOffline();
    @Input public abstract MapProperty<String, String> getHost();
    @Classpath public abstract ConfigurableFileCollection getDecompiler();
    @Nested public abstract Property<JavaLauncher> getJavaLauncher();
    @Inject protected abstract ExecOperations getExecOperations();

    @TaskAction
    public void generate() {
        var cache = new CacheStore(getCacheDirectory().get().getAsFile().toPath(), getOffline().get(), getLogger());
        try {
            Path tool = getDecompiler().getSingleFile().toPath();
            if (!CacheStore.matches(tool, "SHA-256", TOOL_SHA256, -1)) {
                throw new IOException("SHA-256 mismatch for " + VINEFLOWER + ": " + tool);
            }
            var minecraft = new MinecraftFiles(cache, getLogger(), getVersionJson().get());
            var client = minecraft.client(MojangPlatform.from(getHost().get()));
            cache.locked("sources-" + minecraft.version(), () -> {
                Path target = minecraft.sourcesJar();
                Path stamp = target.resolveSibling(target.getFileName() + ".sha256");
                String key = RECIPE + ":" + minecraft.download("client").get("sha1").getAsString() + ":" + TOOL_SHA256;
                if (Files.isRegularFile(stamp)) {
                    var lines = Files.readAllLines(stamp);
                    if (lines.size() == 2 && lines.get(0).equals(key) && CacheStore.matches(target, "SHA-256", lines.get(1), -1)) {
                        getLogger().lifecycle("[Shuttle] Reusing Minecraft sources: {}", target);
                        return null;
                    }
                }
                decompile(tool, client, target);
                String hash = CacheStore.digest(target, "SHA-256");
                CacheStore.replace(stamp, temp -> Files.write(temp, List.of(key, hash)));
                getLogger().lifecycle("[Shuttle] Sources available at {}. Reload the Gradle project in IntelliJ to attach them.", target);
                return null;
            });
        } catch (IOException e) {
            throw new GradleException("Could not generate Minecraft sources: " + e.getMessage(), e);
        }
    }

    private void decompile(Path tool, MinecraftFiles.Client client, Path target) throws IOException {
        Path temporary = Files.createTempFile(target.getParent(), ".vineflower-", ".jar");
        try {
            var arguments = new ArrayList<>(List.of("-Xmx3G", "-jar", tool.toString(),
                    "--skip-extra-files=true", "--thread-count=4", "--silent", "--file"));
            client.libraries().forEach(library -> arguments.add("--add-external=" + library));
            arguments.add(client.jar().toString());
            arguments.add(temporary.toString());
            try (var argFile = JavaArgumentFile.write(getTemporaryDir().toPath(), arguments)) {
                getLogger().lifecycle("[Shuttle] Decompiling {} with {}", client.jar(), VINEFLOWER);
                getExecOperations().exec(exec -> {
                    exec.setExecutable(getJavaLauncher().get().getExecutablePath().getAsFile());
                    exec.args(argFile.argument());
                }).assertNormalExitValue();
            }
            try (var zip = new ZipFile(temporary.toFile())) {
                if (zip.stream().noneMatch(entry -> entry.getName().endsWith(".java"))) {
                    throw new IOException("Vineflower produced no Java sources for " + client.jar());
                }
            }
            CacheStore.move(temporary, target);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
