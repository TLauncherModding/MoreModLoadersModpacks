# MoreModLoadersModpacks

MoreModLoadersModpacks is a TLauncher mod project for adding support for more modpack formats and mod loaders in both `.minecraft` folders and `tlmods` instances. FeatureCreep is available in the Versions dropdown (with modded versions enabled) and the TL Mods new-modpack selector. TLauncher builds the launch profile itself and reads the published FeatureCreep bundle as an archive; it does not execute the installer.

Rift is available from the same two entry points for Minecraft 1.13 and 1.13.2. Both builds are pinned; 1.13.1 is not supported. TLauncher constructs the profiles without running the Rift installer. It downloads dependencies from their normal repositories where available and requests only the missing Rift-specific JARs as individual Internet Archive entries, not the entire ZIP. Internet Archive availability is required for those JARs on a fresh installation.

NilLoader is available in both selectors without a Minecraft-version filter on the vanilla catalog. It keeps the vanilla launch profile and attaches to the game JVM with `-javaagent`; no installer runs. It checks Sleeping Town’s Maven repository for the latest stable release and validates the matching Prism component. If the update check fails, it tries a verified cached release or the pinned 1.4.1 release. An explicit NilLoader JVM argument takes precedence.

M3L 0.3b is pinned to Minecraft 1.8.3 in both selectors. TLauncher builds the profile without running the installer, reuses the vanilla client JAR, and starts M3L through its LaunchWrapper tweaker. The profile includes M3L's Forge API bridge and runtime mapping library, not a separate Forge installation. It relies on the published artifacts; there is no installer fallback.

Plexus is available in both selectors. TLauncher discovers the latest stable Plexus release from the upstream release feed and reads the published installer’s bundled index for the exact Minecraft versions it supports. It does not infer compatibility from version ranges or run the installer. TLauncher stages the indexed libraries, builds the launch profile, and remaps the vanilla client locally when that Minecraft release requires it.

W Mod Loader 1.3 is pinned in both selectors for Minecraft 26.1 and its stable patch releases (`26.1.x`). TLauncher keeps the vanilla launch profile and attaches the SHA-256-verified upstream JAR to the game JVM with `-javaagent`, unless an explicit W Mod Loader agent argument is already present. No installer runs and no automatic loader updates are performed.

Both selectors offer Risugami's ModLoader for selected Minecraft releases from Alpha `a1.2.3_04` through `1.6.2`, and Risugami's ModLoader + ModLoaderMP for selected releases from Beta `b1.3_01` through `1.3.2`. These are not continuous ranges: `LegacyRecipes` lists the exact pinned client archives, and the combined option requires both archives for the same Minecraft release.

The installerless Forge recipes for Beta 1.7.3, Beta 1.8.1, and Minecraft 1.0 use the normal **Forge** name and `forge` loader ID. TL Mods keeps stock Forge entries and fills missing game versions with these recipes. Existing `legacyforge` profiles remain readable. The recipes build a separate patched client from a vanilla JAR and ordered archive overlays; they do not modify the original vanilla JAR or run an installer. Fresh downloads and live launches are separate from the offline overlay tests.

**LiteLoader** and **ForgeLiteLoader** are available in both the shared Versions dropdown and TL Mods → New Modpack. LiteLoader covers 18 exact Minecraft releases from 1.3.2 through 1.12.2; ForgeLiteLoader covers 15 exact pairings from 1.6.2 through 1.12.2. The catalog is not a continuous range. Builds are pinned. TLauncher extracts the verified LiteLoader runtime without running installers, and the 1.3.2 and 1.4.7 profiles patch a separate client JAR. A fresh download and a live launch on a compatible legacy JVM are separate from the offline checks.

`tlauncher-version` in `gradle.properties` pins the release. TL Loom downloads the launcher and its dependencies; you do not need to install TLauncher first.

Run these commands from the project directory with the included Gradle Wrapper (`gradlew.bat` on Windows). By default, Gradle downloads [TL Loom 0.1.1](https://github.com/Asbestosstar/tl-loom/releases/tag/v0.1.1) and [TLModLoader 1.0.5](https://github.com/TLauncherModding/tlmodloader/releases/tag/v1.0.5) from GitHub Releases. The TL Loom version is pinned in `build.gradle`, and the loader version is pinned in `gradle.properties`. To test a local TL Loom checkout instead, add `-Ptl-loom-build=../tl-loom/central`.

```sh
./gradlew build
./gradlew genSources
```

## Inspect original and transformed sources

- **Original sources:** Comment out `tlauncher-access-widener` in `gradle.properties`, run `genSources`, and open `build/tl-loom/sources`.
- **Access-widened sources:** Restore the project's `tlauncher-access-widener` setting, edit the referenced resource, then rerun `genSources`. Use the `accessWidener v2 official` header and original launcher names and JVM descriptors. The Gradle property enables compile-time widening; the `accessWideners` entry in `src/main/resources/tlmod.json` registers the resource for runtime.
- **Mixin-transformed sources:** Edit the launcher integration mixins under `src/main/java`. Register mixins in the Mixin JSON referenced by `tlmod.json`. Target original launcher names with `remap = false`. Generate a view of the runtime Mixins and access wideners from the loader, this mod, and its Gradle runtime mod dependencies:

  ```sh
  ./gradlew genTransformedSources
  ```

  Open `build/tl-loom/transformed-sources/org/tlauncher/tlauncher/rmo/TLauncher.java` to see the transformed entry point, and `build/tl-loom/transformed-sources/org/tlauncher/tlauncher/ui/TLauncherFrame.java` to see TLModLoader’s built-in menu hooks. Declare dependencies with `implementation` or `runtimeOnly`; dependency JARs with a root `tlmod.json` are discovered as mods, and ordinary runtime libraries are available on the transforming classpath. Both output directories are decompiled views. Edit the mod or widener, not the generated files, and regenerate to see your changes. Only export transformations from trusted mods: transformer code can execute during export.

## Run the mod

```sh
./gradlew runTLauncher
```

The development profile lives under `build/tl-loom/run`, separate from the normal installation. It is not a security sandbox. Both `runTLauncher` and `genTransformedSources` use the released loader by default. Pass `-Ptlmodloader-build=../tlmodloader` only when testing unpublished loader changes. `build` alone verifies compilation and packaging, not runtime transformations.
