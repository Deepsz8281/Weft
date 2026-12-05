package net.fabricmc.loader.impl;

import dev.weft.loader.WeftException;
import dev.weft.loader.fabric.FabricLaunch;
import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.MappingResolver;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.ObjectShare;
import net.fabricmc.loader.api.entrypoint.EntrypointContainer;

import java.io.File;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/** Weft's implementation of the Fabric Loader public contract. Not an implementation of Fabric internals. */
@SuppressWarnings("deprecation")
public final class FabricLoaderImpl implements FabricLoader {
    // The binary FabricLoader.getInstance() links to this field with this exact descriptor.
    public static final FabricLoaderImpl INSTANCE = new FabricLoaderImpl();
    private volatile FabricLaunch launch;

    private FabricLoaderImpl() {}

    public synchronized void bind(FabricLaunch launch) {
        if (this.launch != null) throw new WeftException("Weft supports one Minecraft launch per JVM");
        this.launch = launch;
    }

    public FabricLaunch launch() {
        FabricLaunch state = launch;
        if (state == null) throw new WeftException("FabricLoader accessed before the Weft launch was initialized");
        return state;
    }

    @Override public <T> List<T> getEntrypoints(String key, Class<T> type) {
        return getEntrypointContainers(key, type).stream().map(EntrypointContainer::getEntrypoint).toList();
    }
    @Override public <T> List<EntrypointContainer<T>> getEntrypointContainers(String key, Class<T> type) {
        return launch().entrypointContainers(key, type);
    }
    @Override public <T> void invokeEntrypoints(String key, Class<T> type, Consumer<? super T> action) {
        launch().invoke(key, type, null, action);
    }
    @Override public ObjectShare getObjectShare() { return launch().objectShare(); }
    @Override public MappingResolver getMappingResolver() { return launch().mappings(); }
    @Override public Optional<ModContainer> getModContainer(String id) { return launch().container(id); }
    @Override public Collection<ModContainer> getAllMods() { return launch().allMods(); }
    @Override public boolean isModLoaded(String id) { return getModContainer(id).isPresent(); }
    @Override public boolean isDevelopmentEnvironment() { return launch().development(); }
    @Override public EnvType getEnvironmentType() { return launch().environment(); }
    @Override public String getRawGameVersion() { return launch().gameVersion(); }
    @Override public Object getGameInstance() { return launch().gameInstance(); }
    @Override public Path getGameDir() { return launch().gameDir(); }
    @Override public File getGameDirectory() { return getGameDir().toFile(); }
    @Override public Path getConfigDir() { return launch().configDir(); }
    @Override public File getConfigDirectory() { return getConfigDir().toFile(); }
    @Override public String[] getLaunchArguments(boolean sanitize) { return launch().launchArguments(sanitize); }
}
