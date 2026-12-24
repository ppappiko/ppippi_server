package dev.pipi.facilities;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * 탑승 시점: while the local player rides a pet in first person, the camera follows the pet's animated body bone
 * (the ride / ride_idle animation as last drawn by PetRenderers): body bob -> camera up / down, body pitch -> view pitch,
 * body roll -> camera roll. Feels like sitting on the moving back.
 */
@EventBusSubscriber(modid = "pipifacilities", value = Dist.CLIENT)
public final class RideCamera {
    private static final float PITCH = .45f, ROLL = 0f, BOB = 1f;   // 좌우 기울기 없음 (멀미 방지, 2026-11-29)
    private static java.lang.reflect.Method setPosition;
    private static boolean broken;

    private RideCamera() {}

    @SubscribeEvent
    public static void angles(ViewportEvent.ComputeCameraAngles e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !(mc.player.getVehicle() instanceof PipiPets.Pet pet) || !mc.options.getCameraType().isFirstPerson()) return;
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(pet.getType()).getPath();
        String skin = id.startsWith("pet_") ? id.substring(4) : id;
        PetModels.Model model = PetModels.of(pet, skin);
        if (model == null) return;
        float[] b = model.lastPose(pet, "body");   // {rotX, rotY, rotZ, posX, posY, posZ, ...} in renderer convention, pixels
        if (b == null) return;
        e.setPitch(e.getPitch() + b[0] * PITCH);
        if (ROLL != 0) e.setRoll(e.getRoll() + b[2] * ROLL);
        float scale = PipiPets.size(skin) * pet.getScale() * (pet.isShiny() ? PipiPets.SHINY_SCALE : 1f) * 1.014f / 16f;
        double dy = b[4] * scale * BOB;
        if (Math.abs(dy) < 1e-4 || broken) return;
        try {
            if (setPosition == null) {
                setPosition = Camera.class.getDeclaredMethod("setPosition", Vec3.class);
                setPosition.setAccessible(true);
            }
            Camera cam = e.getCamera();
            setPosition.invoke(cam, cam.getPosition().add(0, dy, 0));
        } catch (ReflectiveOperationException | RuntimeException ex) {
            broken = true;   // keep the angle sway even if the position bob is unavailable
        }
    }
}
