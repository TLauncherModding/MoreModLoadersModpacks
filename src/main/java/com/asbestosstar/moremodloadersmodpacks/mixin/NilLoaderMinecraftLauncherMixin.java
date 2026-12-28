package com.asbestosstar.moremodloadersmodpacks.mixin;

import com.asbestosstar.moremodloadersmodpacks.wloader.WLoaderProfiles;
import com.asbestosstar.moremodloadersmodpacks.wloader.WLoaderRuntime;
import com.asbestosstar.moremodloadersmodpacks.nilloader.NilLoaderProfiles;
import com.asbestosstar.moremodloadersmodpacks.nilloader.NilLoaderRuntime;
import java.io.IOException;
import net.minecraft.launcher.versions.CompleteVersion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.tlauncher.modpack.domain.client.version.ModpackVersionDTO;
import org.tlauncher.tlauncher.minecraft.launcher.MinecraftLauncher;
import org.tlauncher.util.MinecraftUtil;
import net.minecraft.launcher.process.JavaProcessLauncher;
import org.tlauncher.tlauncher.minecraft.launcher.MinecraftException;

@Mixin(value = MinecraftLauncher.class, remap = false)
public abstract class NilLoaderMinecraftLauncherMixin {
    @Shadow private CompleteVersion version;
    @Shadow private JavaProcessLauncher launcher;

    @Inject(method = "constructProcess", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/launcher/versions/CompleteVersion;getMainClass()Ljava/lang/String;"))
    private void nilloader$attachAgent(CallbackInfo callback) throws MinecraftException {
        if (moreloaders$enabled(WLoaderProfiles.LOADER_ID, WLoaderProfiles.PREFIX)
                && !WLoaderRuntime.hasExplicitAgent(launcher.getCommands())) {
            try {
                var agent = WLoaderRuntime.ensureAgent(MinecraftUtil.buildWorkingPath());
                launcher.addCommand(WLoaderRuntime.agentArgument(agent));
            } catch (IOException e) {
                throw new MinecraftException("Could not prepare the W Mod Loader Java agent", "download-jar", e);
            }
        }
        if (!moreloaders$enabled(NilLoaderProfiles.LOADER_ID, NilLoaderProfiles.PREFIX)
                || NilLoaderRuntime.hasExplicitAgent(launcher.getCommands())) return;
        try {
            var agent = NilLoaderRuntime.ensureAgent(MinecraftUtil.buildWorkingPath());
            launcher.addCommand(NilLoaderRuntime.agentArgument(agent));
        } catch (IOException e) {
            throw new MinecraftException("Could not prepare the NilLoader Java agent", "download-jar", e);
        }
    }

    @org.spongepowered.asm.mixin.Unique
    private boolean moreloaders$enabled(String loaderId, String prefix) {
        if (version.isModpack()) {
            return version.getModpack().getVersion() instanceof ModpackVersionDTO metadata
                    && metadata.getMinecraftVersionTypes() != null
                    && metadata.getMinecraftVersionTypes().stream().anyMatch(type ->
                            type != null && loaderId.equals(type.getName()));
        }
        return version.getID().startsWith(prefix);
    }
}
