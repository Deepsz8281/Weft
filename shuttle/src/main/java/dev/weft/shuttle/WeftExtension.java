package dev.weft.shuttle;

import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.SourceSetContainer;

import javax.inject.Inject;

public abstract class WeftExtension {
    private final SourceSetContainer sourceSets;

    @Inject
    public WeftExtension(SourceSetContainer sourceSets) {
        this.sourceSets = sourceSets;
    }

    public abstract Property<String> getMinecraft();
    public abstract Property<String> getLoader();
    public abstract Property<Boolean> getMixinExtras();

    /**
     * The mod's access widener. Shuttle compiles against a widened Minecraft JAR; declare the same
     * resource path as {@code "accessWidener"} in weft.mod.json so Weft applies it at runtime.
     */
    public abstract RegularFileProperty getAccessWidener();

    /** Resource directory written by {@code runDatagen}; defaults to {@code build/generated/weft}. */
    public abstract DirectoryProperty getDatagenOutput();

    /** Adds src/client/java and src/client/resources to the client run and packaged mod, never to the server dev run. */
    public void splitEnvironmentSourceSets() {
        sourceSets.maybeCreate("client");
    }
}
