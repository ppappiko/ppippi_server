package dev.pipi.travel;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.UUID;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** 치장 lives in PipiFacilities (Cosmetics, WardrobeScreen); this asks it without needing that mod to compile. */
public final class CosmeticBridge {
    private CosmeticBridge() {}
    private static final MethodHandle HIDES = find();

    private static MethodHandle find() {
        try {
            return MethodHandles.publicLookup().findStatic(Class.forName("dev.pipi.facilities.Cosmetics"), "hides", MethodType.methodType(boolean.class, UUID.class, String.class));
        } catch (ReflectiveOperationException | LinkageError missing) { return null; }
    }

    /** True when the armour of this slot is covered by a cosmetic and must not be drawn. */
    public static boolean hides(LivingEntity entity, EquipmentSlot slot) {
        if (HIDES == null || !(entity instanceof Player)) return false;
        try { return (boolean) HIDES.invokeExact(entity.getUUID(), slot.getName()); } catch (Throwable broken) { return false; }
    }

    static boolean isScreen(Object screen) { return screen != null && screen.getClass().getName().equals("dev.pipi.facilities.WardrobeScreen"); }
}
