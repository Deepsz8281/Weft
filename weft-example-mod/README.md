# Weft example mod

This template targets Minecraft **26.1.2** and Weft **0.2.0**. Shuttle downloads the official game files, manages the dev classpath, and runs your compiled mod without building a JAR first. The included Gradle 9.2.1 wrapper needs Java 17 or later to start. The game and mod build use a Java 25 toolchain; Gradle can use an installed JDK or the template's Foojay toolchain resolver. The original example shows a Mixin; you can build on Weft API instead.

## Start from a fresh copy

1. Clone your template repository, or copy this entire directory to a new project, including the Gradle wrapper. If necessary on Linux/macOS, run `chmod +x gradlew`. On Windows replace `./gradlew` with `./gradlew.bat` in PowerShell.
2. Set `weftMavenRepoUrl` in your Gradle user-home `gradle.properties`, or `WEFT_MAVEN_REPO_URL` in your environment, to the **credential-free Weft Maven read URL**. The `pluginManagement` block resolves the Shuttle marker and plugin there; Shuttle uses the same URL to resolve the loader, bootstrap contracts and any declared Weft API dependency. A public endpoint is not required for local testing: run `./gradlew publishLauncherTest` in the Weft checkout. The template works in place without a URL by using `../build/maven`. To use a copy outside that checkout, point it at the absolute `file:` URL of the published directory. In PowerShell, from the Weft checkout:

   ```powershell
   ./gradlew.bat publishLauncherTest
   $env:WEFT_MAVEN_REPO_URL = ([uri](Resolve-Path './build/maven').Path).AbsoluteUri
   ```

3. From the template, run these commands. Dismiss Minecraft's one-time accessibility prompt if it appears. Wait for the title screen, then close the window after each run:

   ```sh
   ./gradlew runClient --configuration-cache --warning-mode fail
   ./gradlew runClient --configuration-cache --warning-mode fail
   ```

   The second run should say `Reusing configuration cache.` Both launches should find the development output and print, in order:

   ```text
   [ExampleMod] Hello from Weft!
   [ExampleMod] Mixin aktiv!
   ```

   Minecraft can prefix the messages with `[STDOUT]`. The local `Dev` profile has no account session; an HTTP 401 or Realms warning is not a failed launch. A second copy using the same Gradle user home should report `0 downloaded` assets and not fetch Minecraft JARs again. After warming the cache, try `./gradlew --offline runClient` from that copy. The game itself is not put offline by this Gradle flag.

## IntelliJ, build and server

- Import this directory as a Gradle project. Run `./gradlew genSources genIntellijRuns`, then reload the Gradle project. Enable automatic dependency source downloads in IntelliJ, or use **Download Sources** on the `dev.weft.minecraft:client:26.1.2` library. Go to the declaration of `TitleScreen` in the example Mixin to see Vineflower's Java output. The generated **Weft Client** and **Weft Server** configurations run the corresponding Gradle tasks.
- Run `./gradlew build` for `build/libs/weft-example-mod-1.0.0.jar`. The `check` task validates the processed `weft.mod.json`, including its class and config paths. `processResources` replaces `${version}` with the Gradle project version.
- In Prism Launcher, create a Minecraft **26.1.2** instance on Java **25** and import the matching Weft component in **Edit Instance → Version → Import Components**. For local testing, generate the component from the Weft checkout with `./gradlew publishLauncherTest generateLauncherProfiles -PweftMavenRepoUrl=http://127.0.0.1:8765/` and serve `build/maven` on that loopback port (for example, `jwebserver -b 127.0.0.1 -p 8765 -d "$PWD/build/maven"`). The component is `build/launcher/prism/dev.weft.loader.json`. Put the built mod JAR in the instance's `mods/`, then launch and check for both messages. The loader/bootstrap JARs belong on the launcher's classpath. This original example has no API dependency; for an API mod, install `weft-api-0.2.0.jar` in `mods/` too.
- `./gradlew runServer` prints EULA guidance on a fresh project and leaves `run-server/eula.txt` untouched. Review the [Minecraft EULA](https://aka.ms/MinecraftEULA). If you accept it, write `eula=true` in that file yourself and rerun the task. The common entrypoint runs on the server; the title-screen Mixin is client-only. To warm and verify either runtime without launching it, use `runClient --prepare-only` or `runServer --prepare-only`.
- This Minecraft version ships its real class and member names. The Mixin uses `remap = false` and the verified `added()V` descriptor. There are no mappings, remapping, refmaps, or Mixin annotation processors. MixinExtras is optional; this sample does not use it.

## Use Weft API instead of Mixins

Add `dependencies { add("weftMod", "dev.weft:weft-api:0.2.0") }` to `build.gradle.kts` and `"weft-api": "0.2.0"` to `depends` in `weft.mod.json`. To replace the example Mixin, remove its source and config, set `"mixins": []`, and register an API callback instead. For client callbacks, call `splitEnvironmentSourceSets()` inside `weft { ... }`, put the client initializer under `src/client/java`, and list it in `entrypoints.client`. Keep common code free of client types. See the [API guide](../weft-api/README.md) and [complete test mod](../weft-api-testmod/README.md) in the Weft checkout.

## Troubleshooting

| Symptom | What to do |
| --- | --- |
| Shuttle plugin or Weft artifacts cannot be resolved | Check `weftMavenRepoUrl` is the read URL, not a deployment endpoint. For a local copy, run `publishLauncherTest` in Weft and verify the URL points to its `build/maven` directory. Keep the repository reachable for the first dependency resolution. |
| Missing or corrupt cached file | Close running games and retry online. Shuttle rechecks the artifact and replaces corrupt downloads; it can rebuild an extracted server file from a verified bundle even offline. If needed, remove the named file under `$GRADLE_USER_HOME/caches/weft-shuttle/` (default `~/.gradle/caches/weft-shuttle/`) and rerun. For corrupt sources, rerun `genSources`. |
| Wrong or missing Java | Run `./gradlew -q javaToolchains`. Ensure Gradle sees a **25** JDK matching your host architecture, or allow the template's resolver to download one online. In IntelliJ check **Settings → Build Tools → Gradle → Gradle JVM**. In Prism check the instance's Java path separately. |
| Missing native library or `UnsatisfiedLinkError` | Use a Java 25 JDK that matches the OS and CPU architecture of the Gradle JVM. Close Minecraft, remove the project's `run/natives/`, and retry online so Shuttle verifies Mojang's native JARs. On Linux, also check the host graphics, display, and audio libraries. |
| Development mod not found or duplicate ID | Put `weft.mod.json` at `src/main/resources/weft.mod.json`, then run `./gradlew clean validateModJson`. Run through Shuttle so Weft receives both main output directories. Remove any old copy of the same mod JAR from `run/mods/` or `run-server/mods/`, and check the manifest's `environment`. |
| The entrypoint logs, but the title-screen Mixin does not | Finish or dismiss the first-run accessibility screen. The Mixin runs when Minecraft actually opens its title screen. |
