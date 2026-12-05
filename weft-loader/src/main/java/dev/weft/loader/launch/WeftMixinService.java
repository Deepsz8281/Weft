package dev.weft.loader.launch;

import dev.weft.loader.WeftException;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.launch.platform.container.ContainerHandleVirtual;
import org.spongepowered.asm.launch.platform.container.IContainerHandle;
import org.spongepowered.asm.logging.ILogger;
import org.spongepowered.asm.logging.LoggerAdapterJava;
import org.spongepowered.asm.mixin.MixinEnvironment;
import org.spongepowered.asm.mixin.transformer.IMixinTransformer;
import org.spongepowered.asm.mixin.transformer.IMixinTransformerFactory;
import org.spongepowered.asm.service.IAdviceProvider;
import org.spongepowered.asm.service.IClassBytecodeProvider;
import org.spongepowered.asm.service.IClassProvider;
import org.spongepowered.asm.service.IClassTracker;
import org.spongepowered.asm.service.IFeatureValidator;
import org.spongepowered.asm.service.IMixinAuditTrail;
import org.spongepowered.asm.service.ITransformerProvider;
import org.spongepowered.asm.service.MixinServiceAbstract;
import org.spongepowered.asm.util.IConsumer;

import java.io.IOException;
import java.io.InputStream;
import java.io.ByteArrayInputStream;
import java.io.UncheckedIOException;
import java.net.URL;
import java.util.Collection;
import java.util.List;
import java.util.Map;

@SuppressWarnings("deprecation") // The pinned service API wires its phase callback through MixinServiceAbstract.
public final class WeftMixinService extends MixinServiceAbstract implements IClassProvider, IClassBytecodeProvider, IClassTracker {
    static final String SCOPED_REFMAPS = "weft-generated-refmaps/";
    private static volatile Host host;
    private final IContainerHandle container = new ContainerHandleVirtual("Weft");
    private IConsumer<MixinEnvironment.Phase> phaseConsumer;

    static synchronized void bind(WeftClassLoader loader, Map<String, URL> configs, Map<String, byte[]> configsWithRefmaps) {
        // Mixin's environment, class metadata and configuration registry are JVM-wide here.
        if (host != null) {
            throw new WeftException("Weft supports one Minecraft launch per JVM");
        }
        host = new Host(loader, configs, configsWithRefmaps);
    }

    @Override public String getName() { return "Weft"; }
    @Override public boolean isValid() { return host != null; }
    @Override public IClassProvider getClassProvider() { return this; }
    @Override public IClassBytecodeProvider getBytecodeProvider() { return this; }
    @Override public IClassTracker getClassTracker() { return this; }
    @Override public ITransformerProvider getTransformerProvider() { return null; }
    @Override public IMixinAuditTrail getAuditTrail() { return null; }
    @Override public IFeatureValidator getFeatureValidator() { return null; }
    @Override public IAdviceProvider getAdviceProvider() { return null; }
    @Override public IContainerHandle getPrimaryContainer() { return container; }
    @Override public Collection<String> getPlatformAgents() { return List.of(); }
    @Override public MixinEnvironment.CompatibilityLevel getMaxCompatibilityLevel() { return MixinEnvironment.CompatibilityLevel.JAVA_25; }

    @Override
    protected ILogger createLogger(String name) {
        return new LoggerAdapterJava(name);
    }

    @Override
    public void wire(MixinEnvironment.Phase phase, IConsumer<MixinEnvironment.Phase> consumer) {
        phaseConsumer = consumer;
    }

    @Override
    public void unwire() {
        phaseConsumer = null;
    }

    void enterGamePhase() {
        if (phaseConsumer == null) {
            throw new WeftException("Mixin did not provide a phase callback");
        }
        phaseConsumer.accept(MixinEnvironment.Phase.DEFAULT);
    }

    IMixinTransformer createTransformer() {
        var factory = getInternal(IMixinTransformerFactory.class);
        if (factory == null) {
            throw new WeftException("Mixin did not provide a transformer factory");
        }
        return factory.createTransformer();
    }

    @Override
    public InputStream getResourceAsStream(String name) {
        byte[] rewritten = host.configsWithRefmaps().get(name);
        if (rewritten != null) return new ByteArrayInputStream(rewritten);
        URL config = host.configs().get(name);
        if (config == null) {
            return name.startsWith(SCOPED_REFMAPS) ? null : host.loader().getResourceAsStream(name);
        }
        try {
            var connection = config.openConnection();
            connection.setUseCaches(false);
            return connection.getInputStream();
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot open Mixin resource " + config, e);
        }
    }

    @Override @Deprecated public URL[] getClassPath() { return host.loader().classpathUrls(); }

    @Override
    public Class<?> findClass(String name) throws ClassNotFoundException {
        return findClass(name, false);
    }

    @Override
    public Class<?> findClass(String name, boolean initialize) throws ClassNotFoundException {
        return Class.forName(name, initialize, host.loader());
    }

    @Override
    public Class<?> findAgentClass(String name, boolean initialize) throws ClassNotFoundException {
        return Class.forName(name, initialize, WeftMixinService.class.getClassLoader());
    }

    @Override
    public ClassNode getClassNode(String name) throws ClassNotFoundException, IOException {
        return getClassNode(name, false, 0);
    }

    @Override
    public ClassNode getClassNode(String name, boolean runTransformers) throws ClassNotFoundException, IOException {
        return getClassNode(name, runTransformers, 0);
    }

    @Override
    public ClassNode getClassNode(String name, boolean runTransformers, int readerFlags) throws ClassNotFoundException, IOException {
        // Weft has no delegated transformers to run before Mixin.
        var reader = new ClassReader(host.loader().readClassBytes(name));
        var node = new ClassNode();
        reader.accept(node, readerFlags);
        return node;
    }

    @Override public void registerInvalidClass(String name) { host.loader().registerInvalidClass(name.replace('/', '.')); }
    @Override public boolean isClassLoaded(String name) { return host.loader().isClassLoaded(name.replace('/', '.')); }
    @Override public String getClassRestrictions(String name) { return ""; }

    private record Host(WeftClassLoader loader, Map<String, URL> configs, Map<String, byte[]> configsWithRefmaps) {}
}
