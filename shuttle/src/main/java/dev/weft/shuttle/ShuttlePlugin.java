package dev.weft.shuttle;

import org.gradle.api.GradleException;
import org.gradle.api.Plugin;
import org.gradle.api.Project;
import org.gradle.api.artifacts.Configuration;
import org.gradle.api.artifacts.Dependency;
import org.gradle.api.artifacts.dsl.DependencyFactory;
import org.gradle.api.attributes.LibraryElements;
import org.gradle.api.attributes.Usage;
import org.gradle.api.file.Directory;
import org.gradle.api.file.FileCollection;
import org.gradle.api.file.ProjectLayout;
import org.gradle.api.plugins.JavaPlugin;
import org.gradle.api.plugins.JavaPluginExtension;
import org.gradle.api.provider.Provider;
import org.gradle.api.tasks.SourceSet;
import org.gradle.api.tasks.compile.JavaCompile;
import org.gradle.jvm.tasks.Jar;
import org.gradle.jvm.toolchain.JavaLanguageVersion;
import org.gradle.jvm.toolchain.JavaLauncher;
import org.gradle.jvm.toolchain.JavaToolchainService;
import org.gradle.language.jvm.tasks.ProcessResources;

import java.io.File;
import java.io.FilterReader;
import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.net.URI;
import java.util.List;
import java.util.Map;

public final class ShuttlePlugin implements Plugin<Project> {
    private static final String MIXIN = "net.fabricmc:sponge-mixin:0.17.2+mixin.0.8.7";
    private static final String ASM = "9.9";
    private static final String EXTRAS = "io.github.llamalad7:mixinextras-common:0.5.0";

    @Override
    public void apply(Project project) {
        project.getPluginManager().apply(JavaPlugin.class);
        var java = project.getExtensions().getByType(JavaPluginExtension.class);
        var weft = project.getExtensions().create("weft", WeftExtension.class, java.getSourceSets());
        weft.getMinecraft().convention("26.1.2").finalizeValueOnRead();
        weft.getLoader().convention("0.2.0").finalizeValueOnRead();
        weft.getMixinExtras().convention(false).finalizeValueOnRead();

        ProjectLayout layout = project.getLayout();
        weft.getDatagenOutput().convention(layout.getBuildDirectory().dir("generated/weft"));
        Directory cache = project.getObjects().directoryProperty()
                .fileValue(new File(project.getGradle().getGradleUserHomeDir(), "caches/weft-shuttle")).get();
        boolean offline = project.getGradle().getStartParameter().isOffline();
        var providers = project.getProviders();
        var host = providers.systemProperty("os.name").zip(providers.systemProperty("os.arch"), List::of)
                .zip(providers.systemProperty("os.version"), (pair, version) ->
                        Map.of("os.name", pair.get(0), "os.arch", pair.get(1), "os.version", version));
        var metadata = providers.of(MinecraftMetadata.class, spec -> {
            spec.getParameters().getCacheDirectory().set(cache);
            spec.getParameters().getMinecraftVersion().set(weft.getMinecraft());
            spec.getParameters().getOffline().set(offline);
        });
        var client = providers.of(ClientClasspath.class, spec -> {
            spec.getParameters().getCacheDirectory().set(cache);
            spec.getParameters().getVersionJson().set(metadata);
            spec.getParameters().getOffline().set(offline);
            spec.getParameters().getHost().set(host);
        });

        repositories(project, cache);

        var configurations = project.getConfigurations();
        DependencyFactory dependencies = project.getDependencyFactory();
        var support = configurations.dependencyScope("weftSupport", conf -> {
            conf.getDependencies().add(dependencies.create(MIXIN));
            for (String module : List.of("asm", "asm-analysis", "asm-commons", "asm-tree", "asm-util")) {
                conf.getDependencies().add(dependencies.create("org.ow2.asm", module, ASM));
            }
            conf.getDependencies().addAllLater(weft.getMixinExtras().map(enabled ->
                    enabled ? List.<Dependency>of(dependencies.create(EXTRAS)) : List.<Dependency>of()));
        });
        var loader = weft.getLoader().map(version -> MinecraftMetadata.fixedVersion(version, "weft.loader"));
        var modScope = configurations.dependencyScope("weftMod");
        var modJars = configurations.resolvable("weftModJars", conf -> {
            conf.extendsFrom(modScope.get());
            conf.setTransitive(false);
            conf.attributes(attrs -> {
                attrs.attribute(Usage.USAGE_ATTRIBUTE, project.getObjects().named(Usage.class, Usage.JAVA_RUNTIME));
                attrs.attribute(LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE, project.getObjects().named(LibraryElements.class, LibraryElements.JAR));
            });
        });
        // Jar-in-Jar: packaged into META-INF/jars/; list each as "META-INF/jars/<file>" in weft.mod.json "jars".
        var includeScope = configurations.dependencyScope("weftInclude");
        var includeJars = configurations.resolvable("weftIncludeJars", conf -> {
            conf.extendsFrom(includeScope.get());
            conf.setTransitive(false);
            conf.attributes(attrs -> {
                attrs.attribute(Usage.USAGE_ATTRIBUTE, project.getObjects().named(Usage.class, Usage.JAVA_RUNTIME));
                attrs.attribute(LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE, project.getObjects().named(LibraryElements.class, LibraryElements.JAR));
            });
        });
        var widen = project.getTasks().register("widenMinecraft", WidenMinecraft.class, task -> {
            task.setGroup("weft");
            task.setDescription("Applies weft.accessWidener to the Minecraft client JAR used for compilation.");
            task.getAccessWidener().set(weft.getAccessWidener());
            task.getClientJar().fileProvider(client.map(value -> cache.file("maven/dev/weft/minecraft/client/"
                    + value.version() + "/client-" + value.version() + ".jar").getAsFile()));
            task.getOutput().set(layout.getBuildDirectory().file("weft/minecraft-widened.jar"));
        });
        configurations.named(JavaPlugin.COMPILE_ONLY_CONFIGURATION_NAME, conf -> {
            conf.extendsFrom(support.get());
            conf.getDependencies().add(dependencies.create(project.files(includeJars)));
            // Use the very same installable artifacts at compile time and in the dev launcher.
            // Java's project-dependency classes variant can omit resources and assembled outputs.
            conf.getDependencies().add(dependencies.create(project.files(modJars)));
            conf.getDependencies().addLater(loader.map(version -> dependencies.create("dev.weft", "weft-bootstrap", version)));
            // With an access widener, compile against the widened copy instead of the verified module.
            conf.getDependencies().addLater(client.map(value -> weft.getAccessWidener().isPresent()
                    ? dependencies.create(project.files(widen))
                    : dependencies.create(MinecraftFiles.CLIENT_MODULE + value.version())));
            conf.getDependencies().add(dependencies.create(project.files(client.map(ClientClasspath.Result::libraries))));
        });
        configurations.named(JavaPlugin.RUNTIME_ONLY_CONFIGURATION_NAME, conf -> {
            conf.extendsFrom(support.get());
            conf.getDependencies().addLater(loader.map(version -> dependencies.create("dev.weft", "weft-loader", version)));
        });
        var decompilerScope = configurations.dependencyScope("weftDecompilerTool", conf ->
                conf.getDependencies().add(dependencies.create(GenerateSources.VINEFLOWER)));
        var decompiler = configurations.resolvable("weftDecompiler", conf -> {
            conf.extendsFrom(decompilerScope.get());
            conf.setTransitive(false);
        });

        var major = metadata.map(MinecraftMetadata::javaMajor);
        java.getToolchain().getLanguageVersion().set(major.map(JavaLanguageVersion::of));
        var launchers = project.getExtensions().getByType(JavaToolchainService.class).launcherFor(java.getToolchain());
        var tasks = project.getTasks();
        tasks.withType(JavaCompile.class).configureEach(task -> {
            task.getOptions().setEncoding("UTF-8");
            task.getOptions().getRelease().convention(major);
        });
        tasks.withType(Jar.class).configureEach(task -> {
            task.setPreserveFileTimestamps(false);
            task.setReproducibleFileOrder(true);
        });

        var main = java.getSourceSets().getByName(SourceSet.MAIN_SOURCE_SET_NAME);
        tasks.named(main.getProcessResourcesTaskName(), ProcessResources.class, task -> {
            String version = project.getVersion().toString();
            String jsonVersion = MinecraftMetadata.JSON.toJson(version);
            task.getInputs().property("weftModVersion", version);
            task.setFilteringCharset("UTF-8");
            task.filesMatching("weft.mod.json", file -> file.filter(Map.of("escapedVersion",
                    jsonVersion.substring(1, jsonVersion.length() - 1)), ModVersionFilter.class));
        });
        var validate = tasks.register("validateModJson", ValidateModJson.class, task -> {
            task.setGroup("verification");
            task.setDescription("Validates the processed Weft manifest, entrypoint classes and Mixin configs.");
            task.getModOutput().from(main.getOutput());
            task.getIncludedJarNames().set(includeJars.flatMap(Configuration::getElements).map(files -> files.stream()
                    .map(file -> file.getAsFile().getName()).sorted().toList()));
        });
        tasks.named("check", task -> task.dependsOn(validate));

        tasks.named(JavaPlugin.JAR_TASK_NAME, Jar.class, jar -> jar.from(includeJars, spec -> spec.into("META-INF/jars")));
        Configuration runtime = configurations.getByName(main.getRuntimeClasspathConfigurationName());
        FileCollection output = main.getOutput();
        var classes = tasks.named(main.getClassesTaskName());
        var runClient = tasks.register("runClient", RunMinecraft.class, task -> {
            configureRun(task, true, layout.getProjectDirectory().dir("run"), cache, metadata, loader, host, offline,
                    launchers, runtime, output);
            task.dependsOn(classes);
            task.getModJars().from(modJars);
            task.getIncludedJars().from(includeJars);
        });
        tasks.register("runServer", RunMinecraft.class, task -> {
            configureRun(task, false, layout.getProjectDirectory().dir("run-server"), cache, metadata, loader, host,
                    offline, launchers, runtime, output);
            task.dependsOn(classes);
            task.getModJars().from(modJars);
            task.getIncludedJars().from(includeJars);
        });
        tasks.register("runDatagen", RunMinecraft.class, task -> {
            var gameDir = layout.getBuildDirectory().dir("weft/datagen-run");
            configureRun(task, true, layout.getProjectDirectory(), cache, metadata, loader, host, offline,
                    launchers, runtime, output);
            task.getGameDirectory().set(gameDir);
            task.setWorkingDir(gameDir);
            task.getMainClass().set("dev.weft.loader.launch.WeftDatagen");
            task.getDatagenOutput().set(weft.getDatagenOutput());
            task.setDescription("Generates resources for the main Weft mod without starting Minecraft's client or server.");
            task.dependsOn(classes);
            task.getModJars().from(modJars);
            task.getIncludedJars().from(includeJars);
        });
        java.getSourceSets().matching(set -> set.getName().equals("client")).all(clientSet -> {
            configurations.named(clientSet.getImplementationConfigurationName(), conf ->
                    conf.extendsFrom(configurations.getByName(main.getImplementationConfigurationName())));
            configurations.named(clientSet.getCompileOnlyConfigurationName(), conf ->
                    conf.extendsFrom(configurations.getByName(main.getCompileOnlyConfigurationName())));
            configurations.named(clientSet.getRuntimeOnlyConfigurationName(), conf ->
                    conf.extendsFrom(configurations.getByName(main.getRuntimeOnlyConfigurationName())));
            clientSet.setCompileClasspath(clientSet.getCompileClasspath().plus(main.getOutput()));
            clientSet.setRuntimeClasspath(clientSet.getRuntimeClasspath().plus(main.getOutput()));
            runClient.configure(task -> {
                task.getModOutput().from(clientSet.getOutput());
                task.getModRuntime().from(configurations.named(clientSet.getRuntimeClasspathConfigurationName()));
            });
            tasks.named(JavaPlugin.JAR_TASK_NAME, Jar.class, jar -> jar.from(clientSet.getOutput()));
            tasks.withType(Jar.class).matching(task -> task.getName().equals("sourcesJar"))
                    .configureEach(jar -> jar.from(clientSet.getAllSource()));
            validate.configure(task -> task.getModOutput().from(clientSet.getOutput()));
        });
        tasks.register("genSources", GenerateSources.class, task -> {
            task.setGroup("weft");
            task.setDescription("Decompiles Minecraft with Vineflower and publishes the local sources JAR for the IDE.");
            task.getCacheDirectory().set(cache);
            task.getVersionJson().set(metadata);
            task.getHost().set(host);
            task.getOffline().set(offline);
            task.getDecompiler().from(decompiler);
            task.getJavaLauncher().set(launchers);
        });
        String taskPrefix = project.getPath().equals(":") ? ":" : project.getPath() + ":";
        Directory idea = project.getRootProject().getLayout().getProjectDirectory().dir(".idea/runConfigurations");
        tasks.register("genIntellijRuns", GenerateIntellijRuns.class, task -> {
            task.setGroup("weft");
            task.setDescription("Creates IntelliJ Gradle run configurations for Weft Client and Weft Server.");
            task.getTaskPrefix().set(taskPrefix);
            task.getClientFile().set(idea.file("Weft_Client.xml"));
            task.getServerFile().set(idea.file("Weft_Server.xml"));
        });
    }

    private static void repositories(Project project, Directory cache) {
        var repositories = project.getRepositories();
        // This repository only serves locally verified client JARs and their matching sources classifier.
        repositories.exclusiveContent(content -> {
            content.forRepository(() -> repositories.maven(repo -> {
                repo.setName("ShuttleMinecraft");
                repo.setUrl(cache.dir("maven").getAsFile().toURI());
            }));
            content.filter(filter -> filter.includeModule("dev.weft.minecraft", "client"));
        });
        repositories.exclusiveContent(content -> {
            content.forRepository(() -> repositories.maven(repo -> {
                repo.setName("WeftMixin");
                repo.setUrl("https://maven.fabricmc.net/");
            }));
            content.filter(filter -> filter.includeModule("net.fabricmc", "sponge-mixin"));
        });
        var providers = project.getProviders();
        String readUrl = providers.gradleProperty("weftMavenRepoUrl")
                .orElse(providers.environmentVariable("WEFT_MAVEN_REPO_URL")).getOrNull();
        if (readUrl != null) {
            URI url = project.uri(readUrl);
            boolean loopback = "http".equals(url.getScheme()) && List.of("127.0.0.1", "localhost", "[::1]").contains(String.valueOf(url.getHost()));
            if (!("file".equals(url.getScheme()) || ("https".equals(url.getScheme()) && url.getHost() != null) || loopback)
                    || url.getUserInfo() != null || url.getQuery() != null || url.getFragment() != null) {
                throw new GradleException("weftMavenRepoUrl must be a credential-free HTTPS or file URL; HTTP is only for loopback tests.");
            }
            repositories.exclusiveContent(content -> {
                content.forRepository(() -> repositories.maven(repo -> {
                    repo.setName("WeftReleases");
                    repo.setUrl(url);
                    repo.setAllowInsecureProtocol(loopback);
                }));
                content.filter(filter -> filter.includeGroup("dev.weft"));
            });
        }
        repositories.mavenCentral(repo -> repo.content(filter -> filter.excludeGroup("dev.weft")));
    }

    private static void configureRun(RunMinecraft task, boolean client, Directory gameDir, Directory cache,
                                     Provider<String> metadata, Provider<String> loader, Provider<Map<String, String>> host,
                                     boolean offline, Provider<JavaLauncher> launchers, Configuration runtime, FileCollection output) {
        task.setGroup("application");
        task.setDescription(client ? "Runs the Minecraft client with the unjarred Weft mod." : "Runs the dedicated server with the unjarred Weft mod.");
        task.getMainClass().set(client ? "dev.weft.loader.launch.WeftClient" : "dev.weft.loader.launch.WeftServer");
        task.getClient().set(client);
        task.getGameDirectory().set(gameDir);
        task.setWorkingDir(gameDir.getAsFile());
        task.getCacheDirectory().set(cache);
        task.getVersionJson().set(metadata);
        task.getLoaderVersion().set(loader);
        task.getHost().set(host);
        task.getOffline().set(offline);
        task.getJavaLauncher().set(launchers);
        task.getModRuntime().from(runtime);
        task.getModOutput().from(output);
        task.setMaxHeapSize("2G");
    }

    /** Only the literal version token is substituted; other placeholders are not template expressions. */
    public static final class ModVersionFilter extends FilterReader {
        private String escapedVersion;
        private StringReader result;

        public ModVersionFilter(Reader in) { super(in); }
        public void setEscapedVersion(String escapedVersion) { this.escapedVersion = escapedVersion; }

        private StringReader result() throws IOException {
            if (result == null) {
                var value = new StringBuilder();
                char[] buffer = new char[4096];
                int count;
                while ((count = in.read(buffer)) != -1) {
                    value.append(buffer, 0, count);
                }
                result = new StringReader(value.toString().replace("${version}", escapedVersion));
            }
            return result;
        }

        @Override public int read() throws IOException { return result().read(); }
        @Override public int read(char[] buffer, int off, int len) throws IOException { return result().read(buffer, off, len); }
    }
}
