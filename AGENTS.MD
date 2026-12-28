# Adding a loader to MoreModLoadersModpacks

This TLauncher mod supports two layouts: the **Versions** dropdown (with modded versions enabled) for shared `.minecraft`, and the **TL Mods** new-modpack selector for isolated `tlmods` instances. Support both whenever possible. FeatureCreep is the reference implementation, not a generic loader registry. See [README.md](README.md) for Gradle and TL Loom setup.

## Find the launcher hooks

Java sources live under `src/main/java/com/asbestosstar/moremodloadersmodpacks/`. Start with these examples in `mixin/`:

| Launcher class | Reference mixin | Responsibility |
| --- | --- | --- |
| `VersionComboBox` | `FeatureCreepVersionComboBoxMixin` | List compatible shared profiles under the modded-versions filter and prepare the selected profile before launch. |
| `ModpackCreation` | `FeatureCreepModpackCreationMixin` | Offer the loader in TL Mods and filter the Minecraft choices with the same compatibility policy. |
| `CreationMinecraftTypeComboboxRenderer` | `FeatureCreepLoaderRendererMixin` | Render the loader's display name without changing its persisted ID. |
| `ModpackManager` | `FeatureCreepModpackManagerMixin` | Dispatch profile creation by persisted loader ID, using the launcher-supplied version root and instance ID. |

Inspect the pinned launcher (`tlauncher-version` in `gradle.properties`) with `./gradlew genSources` before choosing injection points. Use original launcher names and descriptors with `remap = false`. Register new mixins in `src/main/resources/more-mod-loaders-modpacks.mixins.json`, referenced by `tlmod.json`. If you need access widening, update the configured widener for both compile time and runtime as described in the README. Edit the mod sources, not the generated launcher views.

## Keep loader policy outside the UI

1. **Define the compatibility and update policy first.** Choose a stable persisted loader ID separate from the display name. Record the supported Minecraft releases, allowed release channels, exact-match and fallback rules, and whether updates are allowed. Modern loaders can receive compatible updates; legacy loaders such as Rift and LiteLoader are pinned and must not auto-update. Keep the selected Minecraft release, the loader release, and any Minecraft target encoded in the artifact separate.
2. **Share the decision between entry points.** Use `featurecreep/FeatureCreepProfiles` as the example facade. It exposes compatible Minecraft releases and separate shared/instance profile entry points backed by the same installer. `FeatureCreepVersions` implements selection; `FeatureCreepReleases` discovers upstream assets. Keep mixins focused on translating launcher UI and lifecycle events, and leave unrelated loaders on the original launcher path. Keep network and disk work off the Swing event thread when populating selectors.
3. **Build profiles natively in TLauncher.** Inspect the upstream metadata, dependencies, and launch requirements. Treat installer artifacts as data; do not execute the upstream installer. `FeatureCreepRuntime` reads the bundle as a JAR archive, stages runtime libraries, and prepares the launch profile. For a new loader, check which inheritance, main class, libraries, and arguments it actually needs instead of copying FeatureCreep's values.
4. **Respect layout and ownership.** Use the launcher-provided roots rather than hard-coding a user directory. Separate shared profile IDs from TL Mods instance IDs. `FeatureCreepInstall` writes the version JSON, JAR, and ownership marker under `versions/<id>`. Validate profile IDs and artifact paths, stage and validate files before publication, refuse to overwrite unmanaged profiles, and preserve launcher-owned `modpack` metadata on updates. Handle missing releases, offline use, and failed installs explicitly; do not assume that staging alone makes a multi-file update atomic.

## FeatureCreep-specific rules

- The persisted loader ID is `featurecreep`; shared profile IDs are `FeatureCreep-<minecraftVersion>`.
- Support Minecraft releases starting at 26.1 only when a compatible asset exists. Prefer an exact Minecraft release asset; otherwise allow a match in the same Minecraft patch family in either direction. Never fall back across families or replace the user's selected Minecraft version with the bundle target.
- Default to ESR lines 4, 12, 20, and so on, including maintenance releases such as 12.4; exclude nightlies. These rules are not defaults for other loaders.

## Rift: pinned legacy loader example

- Persist `rift` as the loader ID. `RiftVersions` exposes only Minecraft 1.13 and 1.13.2; 1.13.1 is intentionally omitted. Do not substitute a different Minecraft patch or offer loader updates.
- `RiftProfiles` builds inherited vanilla profiles with LaunchWrapper and the Rift tweaker. It declares runtime JARs with explicit URLs, sizes, and SHA-1 hashes so TLauncher can fetch and verify them; it does not execute an installer or require a custom client JAR.
- When upstream hosting is gone, use an individual archive entry only for the artifact that is missing. Keep dependencies on their normal repositories when available. Do not import unrelated files, saves, profiles, or cached vanilla assets from a legacy launcher backup.
- `RiftProfilesTest` checks the pins, profile metadata, archive URL scope, and preservation of unmanaged shared profiles without hitting the network.

## NilLoader: Java agent example

- `NilLoaderProfiles` uses the vanilla catalog and keeps vanilla inheritance. Do not copy LaunchWrapper or replace the main class for an agent-only loader.
- `NilLoaderMinecraftLauncherMixin` attaches the JAR to the **game** JVM as a single `-javaagent` argument for both layouts. Preserve an explicit NilLoader agent argument rather than attaching twice.
- `NilLoaderRuntime` uses Maven metadata for discovery; the versioned Prism JSON describes a specific release, not the latest release. Validate the agent coordinate, repository, checksum, and JAR manifest before attaching. Keep a verified offline fallback and test update handling with local fixtures.

## Verify a new integration

- Add deterministic offline tests with fixture releases or bundles. Cover exact matches, permitted fallbacks, incompatible or missing assets, release-channel filtering, and pinning or compatible updates as applicable. For profile changes, also check both layouts, unmanaged profile collisions, and metadata preservation. `FeatureCreepVersionsTest` is an offline Java-main example wired into `./gradlew build` through `testFeatureCreepVersions`.
- Run `./gradlew build` for compilation, packaging, and regression tests. Run `./gradlew genTransformedSources` separately to verify mixin application, then inspect the affected classes under `build/tl-loom/transformed-sources`.
- For live verification, use `./gradlew runTLauncher` with the development profile under `build/tl-loom/run`. Check that both selectors offer the intended releases, create or reopen a profile in each layout, and verify an actual Minecraft launch. Report live verification separately: a successful build or transformation does not prove that the game launches.
