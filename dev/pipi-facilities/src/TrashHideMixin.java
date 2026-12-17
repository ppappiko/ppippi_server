package dev.pipi.facilities.mixin;

import dev.pipi.facilities.PluginMenus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Client: no trash slot on the server plugin's chest menus. */
@Pseudo
@Mixin(targets = "net.blay09.mods.trashslot.TrashSlotSaveState", remap = false)
abstract class TrashHideMixin {
    @Inject(method = "getSettings", at = @At("HEAD"), cancellable = true)
    private static void pipiHide(@Coerce Object screen, @Coerce Object layout, CallbackInfoReturnable<Object> callback) {
        if (!PluginMenus.isMenu(screen)) return;
        try {
            callback.setReturnValue(Class.forName("net.blay09.mods.trashslot.client.ContainerSettings").getField("NONE").get(null));
        } catch (ReflectiveOperationException ignored) { }
    }
}
