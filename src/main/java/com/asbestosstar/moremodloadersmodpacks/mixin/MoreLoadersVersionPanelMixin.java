package com.asbestosstar.moremodloadersmodpacks.mixin;

import com.asbestosstar.moremodloadersmodpacks.ui.InWindowVersionsPopup;
import javax.swing.plaf.ComboBoxUI;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.tlauncher.tlauncher.ui.login.VersionPanel;

@Mixin(value = VersionPanel.class, remap = false)
public abstract class MoreLoadersVersionPanelMixin {
    // VersionPanel installs its own delegate after constructing the combo box.
    @ModifyArg(method = "<init>", at = @At(value = "INVOKE",
            target = "Lorg/tlauncher/tlauncher/ui/login/VersionComboBox;setUI(Ljavax/swing/plaf/ComboBoxUI;)V"), index = 0)
    private ComboBoxUI moreloaders$chooseVersionsUI(ComboBoxUI original) {
        return System.getProperty("os.name", "").startsWith("Mac") ? new InWindowVersionsPopup() : original;
    }
}
