package com.asbestosstar.moremodloadersmodpacks.mixin;

import com.asbestosstar.moremodloadersmodpacks.ui.SharedVersionNames;
import net.minecraft.launcher.updater.VersionSyncInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.tlauncher.tlauncher.ui.swing.VersionCellRenderer;

@Mixin(value = VersionCellRenderer.class, remap = false)
public abstract class MoreLoadersVersionLabelMixin {
    @Inject(method = "getLabelFor", at = @At("HEAD"), cancellable = true)
    private static void moreloaders$label(VersionSyncInfo version, CallbackInfoReturnable<String> cir) {
        if (version == null) return;
        var name = SharedVersionNames.identify(version.getID());
        if (name != null) cir.setReturnValue(name.label());
    }
}
