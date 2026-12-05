package weft.fabricfixture;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.api.EnvironmentInterface;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.LanguageAdapter;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;
import net.fabricmc.loader.api.metadata.ModOrigin;

import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;

/** Compiled only against upstream Fabric Loader; the JAR has no Weft manifest or dependencies. */
public final class Fixture implements ModInitializer, PreLaunchEntrypoint {
    private static final String ID = "fabric_fixture";
    private static final String KEY = ID + ":custom";
    public static final ClientModInitializer CLIENT = () -> System.out.println("fabric fixture: client field");

    @Override
    public void onPreLaunch() {
        var loader = FabricLoader.getInstance();
        checkEnvironment(loader.getEnvironmentType());
        var mod = loader.getModContainer(ID).orElseThrow();
        var metadata = mod.getMetadata();
        check(loader.getModContainer("fixture_alias").orElseThrow() == mod, "alias resolves to canonical container");
        check(loader.isModLoaded("fabricloader") && loader.isModLoaded("examplemod"), "builtins and Weft mods are visible");
        check(loader.getRawGameVersion().equals("26.1.2"), "raw game version");
        check(loader.getAllMods().stream().filter(candidate -> candidate == mod).count() == 1, "no alias duplicate");
        check(metadata.getAuthors().iterator().next().getContact().get("homepage").isPresent(), "author contact");
        check(metadata.getIconPath(32).orElseThrow().equals("fixture.txt"), "icon size fallback");
        check(metadata.getCustomValue("test").getAsArray().get(0).getAsObject().get("yes").getAsBoolean(), "typed custom metadata");
        check(metadata.getDependencies().iterator().next().getVersionRequirements().size() == 2, "version alternatives");
        check(mod.getOrigin().getKind() == ModOrigin.Kind.PATH && mod.getOrigin().getPaths().size() == 1, "JAR origin");
        check(mod.findPath("fixture.txt").filter(Files::isRegularFile).isPresent(), "JAR resource");
        check(mod.findPath("../fixture.txt").isEmpty(), "path traversal rejected");
        check(loader.getMappingResolver().getCurrentRuntimeNamespace().equals("official"), "official names");
        check(loader.getConfigDir().equals(loader.getGameDir().resolve("config")), "config directory");
        check(Arrays.stream(loader.getLaunchArguments(true)).noneMatch(arg -> arg.startsWith("--accessToken") || arg.equals("fixture-secret")), "credentials stripped");
        check(loader.getGameInstance() == null, "game does not exist before main");
        check(Thread.currentThread().getContextClassLoader() == getClass().getClassLoader(), "context loader");
        check(FabricLoader.class.getClassLoader() == ModInitializer.class.getClassLoader()
                && FabricLoader.class.getClassLoader() != getClass().getClassLoader(), "Fabric contract identity");
        loader.getObjectShare().whenAvailable(KEY, (key, value) -> System.out.println("fabric fixture: custom " + value));
        check(loader.getEntrypointContainers("smoke", Runnable.class).getFirst().getDefinition().equals("adapter data"), "lazy entrypoint definition");
        check(loader.getObjectShare().get(KEY) == null, "custom entrypoint not called yet");
        System.out.println("fabric fixture: preLaunch contracts OK");
    }

    @Override
    public void onInitialize() {
        var loader = FabricLoader.getInstance();
        var values = loader.getEntrypoints("smoke", Runnable.class);
        check(values.size() == 1 && loader.getEntrypoints("smoke", Runnable.class).getFirst() == values.getFirst(), "cached by contract");
        loader.invokeEntrypoints("smoke", Runnable.class, Runnable::run);
        check(loader.getObjectShare().putIfAbsent(KEY, "other").equals("adapter data"), "object share value");
        check(loader.getEntrypoints("absent", Runnable.class).equals(List.of()), "unknown entrypoint key");
        System.out.println("fabric fixture: main class");
    }

    public void server() {
        System.out.println("fabric fixture: server method");
    }

    private static void check(boolean condition, String contract) {
        if (!condition) throw new AssertionError(contract);
    }

    private static void checkEnvironment(EnvType side) {
        boolean client = side == EnvType.CLIENT;
        Class<?> probe = SideProbe.class;
        check(Runnable.class.isAssignableFrom(probe) == client, "side-only interface");
        check(Arrays.stream(probe.getFields()).anyMatch(field -> field.getName().equals("clientField")) == client, "side-only field");
        check(Arrays.stream(probe.getMethods()).anyMatch(method -> method.getName().equals("run")) == client, "side-only method");
        try {
            Class.forName(Fixture.class.getName() + "$ClientOnly", false, Fixture.class.getClassLoader());
            check(client, "side-only class was defined on the server");
        } catch (ClassNotFoundException absent) {
            check(!client, "side-only class was not defined on the client");
        }
    }

    @EnvironmentInterface(value = EnvType.CLIENT, itf = Runnable.class)
    public static final class SideProbe implements Runnable, java.util.function.Supplier<String> {
        @Environment(EnvType.CLIENT) public static final int clientField = 1;
        @Environment(EnvType.CLIENT) @Override public void run() {}
        @Override public String get() { return "common"; }
    }

    @Environment(EnvType.CLIENT)
    public static final class ClientOnly {}

    public static final class Adapter implements LanguageAdapter {
        @Override
        public <T> T create(ModContainer mod, String value, Class<T> type) {
            check(mod.getMetadata().getId().equals(ID) && LanguageAdapter.getDefault() != this, "adapter provider / default singleton");
            return type.cast((Runnable) () -> FabricLoader.getInstance().getObjectShare().put(KEY, value));
        }
    }
}
