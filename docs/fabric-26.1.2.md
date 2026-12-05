# Fabric compatibility on Weft — Minecraft 26.1.2

Weft launches the shipped, unobfuscated Minecraft classes through its own `WeftClassLoader`. Fabric and Weft mods, including their bundled mod JARs, share that class loader with Minecraft. The initializer interfaces and loader contracts are parent-owned so that there is exactly one `FabricLoader` singleton. `net.fabricmc.fabric.*` is game-loaded, not supplied by Weft.

## Loader baseline

| Upstream artifact | SHA-256 | Use |
| --- | --- | --- |
| Fabric Loader 0.19.2 | `1b91025ac6b5253a49aabb22f658b5eed9fbba6dc88eb0e4a9364c7b2d1d1865` | Advertised compatibility baseline; shares the pinned Mixin version. |
| Fabric Loader 0.20.1 | `d0c5a082e07410aaff9de7ab196aa6b4236002870f9ba3ad5c1260fcce5110ad` | Identical inspected public signatures. The build extracts the API bytecode and standalone version engine from this pinned artifact, not its launcher. |
| Fabric API 0.155.3+26.1.2 | `7fe7bea3dbb7b2e9ff998ab583130cd62fab22ab8a5229656ff14b2e648c91dd` | Original distribution chosen for testing; not part of the loader JAR. |

Artifacts come from [Fabric's Maven repository](https://maven.fabricmc.net/). Attribution and redistribution terms are in `META-INF/NOTICE-weft-fabric` and the included upstream licenses. Use Java 25 and the checked-in Gradle 9.2.1 wrapper. Weft does not remap older intermediary or obfuscated builds to 26.1.2, and does not expose Fabric Loader's internal launcher or implementation classes as a compatibility contract.

## Install

Put the original `fabric.mod.json` JARs in `<gameDir>/mods` beside your Weft mods. If a Fabric mod depends on Fabric API, install the **whole** Fabric API distribution JAR; do not copy its nested modules individually. A JAR with both manifests is loaded from `weft.mod.json`. Fabric version predicates, including OR-arrays, use Fabric's semantics; Weft predicates retain their native semantics. One resolver checks both kinds against the same IDs and `provides` aliases. A top-level JAR takes precedence over bundled copies with the same ID; otherwise the resolver chooses the highest reachable compatible nested copy. IDs and versions are from the manifest, not the filename.

Fabric `preLaunch` runs before Minecraft `Main`; `main` runs with Weft's common entrypoints after built-in content has been created and before the registries freeze. Client/dedicated-server entrypoints run at the side-specific Weft bootstrap, in dependency order. `getGameInstance()` is initially `null`: the client publishes when its singleton is assigned, and a dedicated server when `initServer()` begins. The mapping resolver uses the shipped `official` names.

## Stage 3 evidence: Fabric Loader API, no Fabric API

The [fixture](../weft-loader/src/fabricFixture) is compiled against upstream Fabric Loader and has only a `fabric.mod.json` manifest. Separate client and dedicated-server fixture JVMs check class identity, typed metadata and paths, side dispatch, class/field/method entrypoints, a declared adapter, a lazy custom key, object sharing, mappings and sanitized args.

One real client run on Windows x64, Oracle Java 25.0.1, reached `TitleScreen.added()` and returned exit code 0 with only the Weft example and Fabric Loader fixture installed. Relevant log excerpts:

```text
[Weft] Weft 0.2.0 / Minecraft 26.1.2 (client)
fabric fixture: preLaunch contracts OK
[ExampleMod] Hello from Weft!
fabric fixture: custom adapter data
fabric fixture: main class
[STDOUT]: fabric fixture: client field
[STDOUT]: [ExampleMod] Mixin aktiv!
Stopping!
```

This is a client/title result, not a dedicated-server or world result. The offline identity may log HTTP 401/Realms warnings; these did not prevent the title milestone.

## Stage 4 evidence: unmodified Fabric API

The original `fabric-api-0.155.3+26.1.2.jar`, the Weft example and the upstream-compiled Fabric fixture ran together on Minecraft 26.1.2. Two isolated Windows x64 / Java 25 runs exited with code 0. The title run reached the example's `TitleScreen.added()` injection. The world run opened a copy of a local 26.1.2 save and joined its integrated server. The original save was not modified.

| Run | `client.log` evidence (in order, shortened) |
| --- | --- |
| Title | `Found 47 active mod(s)` → `fabric fixture: main class` → `[Indigo] Registering Indigo renderer!` → `[ExampleMod] Mixin aktiv!` → `Stopping!` |
| Integrated world | `[Indigo] Registering Indigo renderer!` → `WeftSmoke joined the game` → `Stopping!` |

The 47 active entries include the Fabric API distribution and its 43 bundled modules, the two fixtures and MixinExtras. `fabric-registry-sync-v0` changes bootstrap order: in an earlier run the client hook fired before the common entrypoints. Weft now defers that side hook until `BuiltInRegistries.bootStrap()` returns and runs common initialization at the actual `freeze()` call. A separate earlier run failed with a package signer mismatch when Mixin defined generated classes. Weft still lets `JarFile` verify original entries and retains their source URL, but does not attach publisher signers to the classes it defines.

No module had to be removed or patched to reach these milestones. This does **not** functionally test all 43 modules. In particular, `fabric-data-generation-api-v1` checks the `fabric-api.datagen` launch property before looking up `fabric-datagen` entrypoints. Neither client run sets it, so these runs do not verify Fabric Datagen. Dedicated-server startup, cross-process play, and module-specific APIs not exercised by these runs are also unverified.

## Stage 5 evidence: eight unmodified Fabric mods

Each original release ran separately with the pinned Fabric API distribution and the Weft example on Windows x64 / Oracle Java 25.0.1. Each title/world pair used fresh game directories. **Seven of eight mods passed both checks: 14 of 16 runs.** A pass means the expected marker was observed and Minecraft exited with code 0 after an orderly close. This tests startup and joining a local integrated world, not every feature or running all eight mods together.

| Mod | Version (Modrinth release ID) | SHA-256 | Title | World |
| --- | --- | --- | --- | --- |
| Sodium | `0.9.2+mc26.1.2` (`tZQ3jqnf`) | `dd19aaf6755788673941329cff855d89870dc9f69363c653c7f5378e799834f3` | Pass | Pass |
| Lithium | `0.24.7+mc26.1.2` (`Oqq8TOAV`) | `a155b26df2593772e80a9f935837ba3319c68a3e774ba5e1b3a21eb64d477e86` | Pass | Pass |
| FerriteCore | `9.0.0` (`d5ddUdiB`) | `213966c72ed967acc7392beb28a866fba301ff56b9976c2e7801c2db7de6bf22` | Pass | Pass |
| AppleSkin | `3.0.10+mc26.1.2` (`zLlqqiTA`) | `6a03ad4fcf0a2c831ebabd56fc1b5aca2463e35f289a927adfdbaaf0e944d41c` | Pass (JEI warning) | Pass (JEI warning) |
| Mouse Tweaks | `2.31` (`EBIKCzuP`) | `56cabaa265034772de4e52d9a26d933a01bbab0f0a9de2ee47916a2ab9f2b660` | Pass | Pass |
| Jade | `26.1.9+fabric` (`fW2xykin`) | `9ff0dd3695c427a00f2ca1f2cef926dbe16e01c4b95ff7d7d1ab506e7da1e953` | Pass | Pass |
| Xaero’s Minimap | `26.6.2` (`DVSdniw4`) | `92c7ba8ec755dcbcadb893a3d9d85e47f1a8548d8f873b021d7ec56c11298b20` | Fail (registry frozen) | Fail (registry frozen) |
| ImmediatelyFast | `1.15.2+26.1.2` (`lRuSLf0Y`) | `921aef5f93213a920bac93b87b95a5cb6ead436340fc518a92643cef693ec6c4` | Pass | Pass |

No candidate needed another installed mod. Beyond Minecraft, Java and the loader, Sodium declares `fabric-block-getter-api-v2`, `fabric-rendering-fluids-v1 >=2.0.0` and `fabric-resource-loader-v0`, all from Fabric API. AppleSkin and Mouse Tweaks require Fabric API (`*`), Jade requires `>=0.144`, and Xaero’s Minimap requires `>=0.43.1` and `xaerolib >=1.0` (its unmodified JAR bundles XaeroLib `1.8.5`). Lithium, FerriteCore and ImmediatelyFast declare no additional required mod. Mod Menu `18.0.2` was not included because its release requires a separate Placeholder API installation.

- **Pass evidence:** `sodium-title/client.log` contains `[ExampleMod] Mixin aktiv!` from `TitleScreen.added()`; `sodium-world/client.log` contains `WeftSmoke joined the game`. The same checks were applied to each row independently.
- **AppleSkin:** Both logs warn `@Mixin target mezz.jei.fabric.platform.RenderHelper was not found appleskin.jei.mixins.json:JEIRenderHelperMixin from mod appleskin`. JEI was not installed; this did not block either milestone and JEI integration was not tested.
- **Xaero’s Minimap:** Both `xaeros-minimap-*/client.log` files show `Registry is already frozen (trying to add key ResourceKey[minecraft:mob_effect / xaerominimap:no_minimap])`. The stack and release bytecode show `onInitializeClient()` calling `loadCommon()` after Weft’s registry freeze, storing the failure, then `preTryLoadLater()` rethrowing it on the first tick. The missing `xaerolib.refmap.json` is a separate warning. This incompatibility is unresolved in the tested launch order; no stock-Fabric control run or fix was verified.

## Stage 6 evidence: packaged Weft API alongside Fabric API

The packaged Weft API and its acceptance mod passed separate title and integrated-world launches with the same unmodified Fabric API distribution. See the [acceptance logs and reproduction commands](../weft-api-testmod/README.md#packaged-client-evidence-with-fabric-api-stage-6). This is a separate check from the stage 5 matrix.

With both APIs installed, an earlier launch discovered the same Weft resources twice, and the Fabric-mounted copy took precedence over `weft:testmod`. With Fabric Resource Loader v1 active, it now mounts Fabric mods' packs under their Fabric IDs, while Weft mounts native mods' packs under `weft:<id>`. Only Fabric's pack discovery is filtered; native mods remain visible through `FabricLoader`'s mod queries. The Weft resource loader still mounts mod packs as a fallback when Fabric Resource Loader v1 is absent.

## Reproduce the client tests

The Windows smoke driver uses Shuttle's verified Minecraft cache and an isolated game directory. It copies the JAR bytes unmodified and prints their SHA-256. It closes only the Minecraft process it started, verifies exit code 0, and saves `client.log` under the run directory. `--world` copies a 26.1.2 save to a fresh directory and waits for the local player to join the integrated server. Without `--world`, the Weft example's title-screen Mixin is the success marker. Use separate directories to test both; Quick Play need not open the title screen on the way to a world.

```powershell
.\gradlew.bat --offline :weft-loader:test :weft-loader:stageServerRuntime
.\gradlew.bat --offline :example-mod:runClient --prepare-only
$java = 'C:\Program Files\Java\jdk-25\bin\java.exe'
$fixture = (Get-ChildItem weft-loader/build/fixtures -Filter '*-fabric-fixture.jar').FullName
python tools/smoke-client.py "$env:LOCALAPPDATA/Temp/opencode/weft-title" --java $java --mod $fixture
```

Supply `--mod 'path/to/fabric-api-0.155.3+26.1.2.jar'` and repeat `--mod` for any additional test JAR. The driver never starts a dedicated server or reads/writes `eula.txt`.

To run the pinned mod matrix after the same Gradle preparation, use a working Windows desktop session and an existing local 26.1.2 save:

```powershell
python tools/smoke-fabric-matrix.py "$env:LOCALAPPDATA/Temp/opencode/weft-matrix" `
    --java $java --world 'run/client/saves/New World'
```

The run directory must be new. The script downloads only the artifacts in [`tools/fabric-matrix-26.1.2.json`](../tools/fabric-matrix-26.1.2.json), enforces their SHA-256, and installs Fabric API, the Weft example and **one** candidate per game directory. `--artifacts <directory> --offline` reuses downloaded JARs without fetching them. `--only <slug>` selects a single mod (repeat for more). Check `results.json` and the corresponding `client.log` for each title and world run.
