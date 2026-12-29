package com.asbestosstar.moremodloadersmodpacks.mixin;

import com.asbestosstar.moremodloadersmodpacks.liteloader.LiteLoaderLaunch;
import com.asbestosstar.moremodloadersmodpacks.legacyjar.LegacyLaunch;
import java.io.File;
import java.io.IOException;
import java.util.Collection;
import net.minecraft.launcher.versions.CompleteVersion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.tlauncher.tlauncher.minecraft.launcher.MinecraftException;
import org.tlauncher.tlauncher.minecraft.launcher.MinecraftLauncher;
import org.tlauncher.util.MinecraftUtil;
import org.tlauncher.util.OS;

@Mixin(value = MinecraftLauncher.class, remap = false)
public abstract class LegacyClientMixin {
    @Redirect(method = "constructClassPath", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/launcher/versions/CompleteVersion;getClassPath(Lorg/tlauncher/util/OS;Ljava/io/File;)Ljava/util/Collection;"))
    private Collection<File> moreloaders$legacyClient(CompleteVersion version, OS os, File base)
            throws MinecraftException {
        try {
            var root = MinecraftUtil.buildWorkingPath();
            return LiteLoaderLaunch.classPath(version, root, LegacyLaunch.classPath(version, root, version.getClassPath(os, base)));
        } catch (IOException e) {
            throw new MinecraftException("Could not prepare the legacy Minecraft launch classpath", "download-jar", e);
        }
    }
}
