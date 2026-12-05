package dev.weft.loader.launch;

import dev.weft.api.ModInitializer;
import dev.weft.loader.WeftException;
import dev.weft.loader.mod.ModMetadata;
import dev.weft.loader.mod.ModSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import weft.fixture.TestEntrypoint;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;

import static org.junit.jupiter.api.Assertions.*;

class WeftLaunchTest {
    @TempDir Path temp;

    @Test
    void findsClientByMarkerAndChecksTheJarVersionNotTheFilename() throws IOException {
        Path libs = Files.createDirectory(temp.resolve("libraries"));
        Path client = mockGame("unrelated-file-name.jar", "26.1.2", LaunchSide.CLIENT.mainResource());
        var game = GameLocator.locate(libs + File.pathSeparator + client, "26.1.2", LaunchSide.CLIENT);
        assertEquals(client.toRealPath(), game.gameJar());
        assertEquals(List.of(libs.toRealPath(), client.toRealPath()), game.classpath());
        assertThrows(WeftException.class, () -> GameLocator.locate(client.toString(), "26.1.1", LaunchSide.CLIENT));
        assertThrows(WeftException.class, () -> GameLocator.locate(libs.toString(), "26.1.2", LaunchSide.CLIENT));
        Path other = mockGame("another-client.jar", "26.1.2", LaunchSide.CLIENT.mainResource());
        assertThrows(WeftException.class, () -> GameLocator.locate(client + File.pathSeparator + other, "26.1.2", LaunchSide.CLIENT));
    }

    @Test
    void findsTheInnerServerAndDoesNotMistakeTheClientOrBundleForIt() throws IOException {
        Path server = mockGame("inner-server.jar", "26.1.2", LaunchSide.SERVER.mainResource());
        assertEquals(server.toRealPath(), GameLocator.locate(server.toString(), "26.1.2", LaunchSide.SERVER).gameJar());
        Path client = mockGame("client.jar", "26.1.2", LaunchSide.CLIENT.mainResource(), LaunchSide.SERVER.mainResource());
        assertTrue(assertThrows(WeftException.class,
                () -> GameLocator.locate(client.toString(), "26.1.2", LaunchSide.SERVER)).getMessage().startsWith("client.jar:"));
        Path bundle = mockGame("bundle.jar", "26.1.2", "net/minecraft/bundler/Main.class");
        assertTrue(assertThrows(WeftException.class,
                () -> GameLocator.locate(bundle.toString(), "26.1.2", LaunchSide.SERVER)).getMessage().contains("extracted"));
    }

    @Test
    void parsesGameDirectoryWithoutModifyingLauncherArguments() {
        String[] args = {"--gameDir", "run/client with spaces", "--version", "custom-launcher-id"};
        String[] original = args.clone();
        assertEquals(Path.of(args[1]).toAbsolutePath().normalize(), WeftClient.gameDirectory(args));
        assertArrayEquals(original, args);
        assertEquals(Path.of("run/client").toAbsolutePath().normalize(), WeftClient.gameDirectory(new String[]{"--gameDir=run/client"}));
        assertEquals(Path.of("").toAbsolutePath().normalize(), WeftClient.gameDirectory(new String[0]));
        assertThrows(WeftException.class, () -> WeftClient.gameDirectory(new String[]{"--gameDir", "--fullscreen"}));
    }

    @Test
    void definesModClassesOnceSharesTheApiAndRunsOnlyMainAndClientEntrypoints() throws Exception {
        Path modJar = fixtureJar();
        String name = TestEntrypoint.class.getName();
        var mod = new ModMetadata(new ModSource(modJar.getFileName().toString(), List.of(modJar.toRealPath()), false),
                "fixture", "1.0.0", "Fixture", "*",
                Map.of("main", List.of(name), "client", List.of(name), "server", List.of(name)), List.of(), Map.of());
        try (var loader = new WeftClassLoader(getClass().getClassLoader(), List.of(modJar.toRealPath()))) {
            Class<?> entry = loader.loadClass(name);
            assertSame(loader, entry.getClassLoader());
            assertNotSame(TestEntrypoint.class, entry);
            assertSame(entry, loader.loadClass(name));
            assertSame(ModInitializer.class, loader.loadClass(ModInitializer.class.getName()));
            assertSame(javax.crypto.Cipher.class, loader.loadClass(javax.crypto.Cipher.class.getName()));
            assertSame(WeftClient.class, loader.loadClass(WeftClient.class.getName()));
            var entrypoints = new Entrypoints(LaunchSide.CLIENT, List.of(mod));
            assertThrows(WeftException.class, () -> entrypoints.runSide(LaunchSide.CLIENT, loader));
            entrypoints.runCommon(loader);
            entrypoints.runCommon(loader);
            entrypoints.runSide(LaunchSide.CLIENT, loader);
            entrypoints.runSide(LaunchSide.CLIENT, loader);
            assertEquals("main;client;", entry.getField("calls").get(null));
            assertEquals(modJar.toRealPath().toUri(), entry.getProtectionDomain().getCodeSource().getLocation().toURI());
            assertEquals("fixture", entry.getPackage().getImplementationTitle());
        }
    }

    @Test
    void exposesMultiReleaseResourcesAndServiceFilesFromModJars() throws Exception {
        try (var loader = new WeftClassLoader(getClass().getClassLoader(), List.of(fixtureJar()))) {
            var resource = loader.getResource("test data #.txt");
            assertNotNull(resource);
            try (var in = resource.openStream()) {
                assertEquals("versioned", new String(in.readAllBytes(), StandardCharsets.UTF_8));
            }
            assertEquals(1, Collections.list(loader.getResources("META-INF/services/weft.fixture.TestService")).size());
        }
    }

    private Path mockGame(String name, String version, String... markers) throws IOException {
        Path jar = temp.resolve(name);
        try (var out = new JarOutputStream(Files.newOutputStream(jar))) {
            // The locator only inspects the entry name; this fixture is never loaded as Java code.
            for (String marker : markers) {
                put(out, marker, new byte[0]);
            }
            put(out, "version.json", ("{\"id\":\"" + version + "\"}").getBytes(StandardCharsets.UTF_8));
        }
        return jar;
    }

    private Path fixtureJar() throws IOException {
        Path jar = temp.resolve("fixture !.jar");
        var manifest = new Manifest();
        var attributes = manifest.getMainAttributes();
        attributes.put(Attributes.Name.MANIFEST_VERSION, "1.0");
        attributes.put(Attributes.Name.MULTI_RELEASE, "true");
        attributes.put(Attributes.Name.IMPLEMENTATION_TITLE, "fixture");
        String entry = TestEntrypoint.class.getName().replace('.', '/') + ".class";
        try (var out = new JarOutputStream(Files.newOutputStream(jar), manifest);
             var in = TestEntrypoint.class.getResourceAsStream("/" + entry)) {
            assertNotNull(in);
            put(out, entry, in.readAllBytes());
            put(out, "test data #.txt", "base".getBytes(StandardCharsets.UTF_8));
            put(out, "META-INF/versions/25/test data #.txt", "versioned".getBytes(StandardCharsets.UTF_8));
            put(out, "META-INF/services/weft.fixture.TestService", "weft.fixture.TestEntrypoint\n".getBytes(StandardCharsets.UTF_8));
        }
        return jar;
    }

    private static void put(JarOutputStream out, String name, byte[] bytes) throws IOException {
        out.putNextEntry(new JarEntry(name));
        out.write(bytes);
        out.closeEntry();
    }
}
