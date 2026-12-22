package dev.pipi.facilities.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Server: TrashSlot removes items without a Bukkit click event, so in a plugin menu it could take the shop icons out. Refuse it there. */
@Pseudo
@Mixin(targets = {"net.blay09.mods.trashslot.network.MessageDeleteFromSlot", "net.blay09.mods.trashslot.network.MessageTrashSlotClick"}, remap = false)
abstract class TrashGuardMixin {
    @Inject(method = "handle", at = @At("HEAD"), cancellable = true)
    private static void pipiNoPluginMenus(ServerPlayer player, @Coerce Object message, CallbackInfo callback) {
        for (Slot slot : player.containerMenu.slots)
            if (slot.container != null && slot.container.getClass().getName().contains("CraftInventoryCustom")) {
                player.containerMenu.broadcastFullState();
                callback.cancel();
                return;
            }
    }
}
