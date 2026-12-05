package dev.weft.shuttle;

import org.gradle.api.GradleException;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.logging.Logging;
import org.gradle.api.provider.MapProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.provider.ValueSource;
import org.gradle.api.provider.ValueSourceParameters;

import java.io.File;
import java.io.IOException;
import java.io.Serializable;
import java.nio.file.Path;
import java.util.List;

/** Materializes only compile-time artifacts when an IDE or Gradle resolves the compile classpath. */
public abstract class ClientClasspath implements ValueSource<ClientClasspath.Result, ClientClasspath.Parameters> {
    public interface Parameters extends ValueSourceParameters {
        DirectoryProperty getCacheDirectory();
        Property<String> getVersionJson();
        Property<Boolean> getOffline();
        MapProperty<String, String> getHost();
    }

    public record Result(String version, List<File> libraries) implements Serializable {}

    @Override
    public Result obtain() {
        var parameters = getParameters();
        var log = Logging.getLogger(ClientClasspath.class);
        var cache = new CacheStore(parameters.getCacheDirectory().get().getAsFile().toPath(), parameters.getOffline().get(), log);
        try {
            var files = new MinecraftFiles(cache, log, parameters.getVersionJson().get());
            var client = files.client(MojangPlatform.from(parameters.getHost().get()));
            return new Result(files.version(), client.libraries().stream().map(Path::toFile).toList());
        } catch (IOException e) {
            throw new GradleException("Could not prepare Minecraft compile classpath: " + e.getMessage(), e);
        }
    }
}
