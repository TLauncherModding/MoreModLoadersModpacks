# Registering a loader

Launcher mods can add a loader to both the shared Versions dropdown (with modded versions enabled) and **TL Mods → New Modpack**. Add MoreModLoadersModpacks as a compile-time and runtime dependency of your launcher mod. Call `LoaderRegistry.register` during launcher startup, before either selector is initialized. Do not bundle a separate copy of the registry.

```java
import com.asbestosstar.moremodloadersmodpacks.api.LoaderRegistry;
import com.google.gson.JsonObject;
import java.util.List;

LoaderRegistry.register(new LoaderRegistry.Loader(
    "my-loader", "My Loader",
    vanilla -> vanilla.contains("1.21.1")
        ? List.of(new LoaderRegistry.GameVersion("1.21.1", List.of("1.0")))
        : List.of(),
    request -> {
        JsonObject profile = new JsonObject();
        profile.addProperty("mainClass", "org.example.loader.ClientMain");
        // Add your loader's real library coordinates and launch arguments here.
        return profile;
    }
));
```

This example illustrates registration; replace the placeholder main class and declare the actual runtime libraries before launching. Use the loader’s canonical ID without a launcher or provider prefix, and keep it stable across updates. Existing dotted IDs are still accepted for compatibility. Native TL Mods backups retain the loader ID and selected build; a destination launcher still needs support for the TL Mods backup format and the loader. Catalog entries use exact vanilla IDs and ordered builds; the first build is the default. The profile callback receives the selected game, build, working directory, profile ID, and whether the target is shared or a modpack. Return an inherited client profile body, not a complete on-disk profile. The launcher integration assigns the ID, parent, client JAR, and profile type. Callbacks run off Swing's event thread and may run concurrently; use bounded I/O and do not edit Swing components or overwrite the vanilla client.
