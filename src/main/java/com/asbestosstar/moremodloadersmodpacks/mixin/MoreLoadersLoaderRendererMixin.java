package com.asbestosstar.moremodloadersmodpacks.mixin;

import com.asbestosstar.moremodloadersmodpacks.ui.MoreLoadersLoaderLabels;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.tlauncher.tlauncher.ui.swing.renderer.CreationMinecraftTypeComboboxRenderer;

@Mixin(value = CreationMinecraftTypeComboboxRenderer.class, remap = false)
public abstract class MoreLoadersLoaderRendererMixin {
    @Inject(method = "getRenderText", at = @At("HEAD"), cancellable = true)
    private void moreloaders$render(Object value, CallbackInfoReturnable<String> cir) {
        String label = MoreLoadersLoaderLabels.label(value);
        if (label != null) cir.setReturnValue(label);
    }
}
