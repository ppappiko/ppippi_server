package dev.pipi.facilities;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.entity.HumanoidArm;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderArmEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

/**
 * 치장 옷: PipiLife sends "PIPI_COS:<uuid>:<hat>:<clothes>:<shoes>:<back>" (set id or "-"). The set's model cos_<set>.bbmodel (dev/art/make-cosmetics.mjs,
 * a figure 32 units tall facing -z) is hung bone by bone on the player's own model, over the skin; armour under it is hidden (PipiTravel CosmeticBridge -> hides).
 */
@EventBusSubscriber(modid = "pipifacilities", value = Dist.CLIENT)
public final class Cosmetics {
    private Cosmetics() {}
    static final int HAT = 0, CLOTHES = 1, SHOES = 2, BACK = 3, MOUNT = 4;
    /** Root bones of each slot in a cos_ model. */
    static final String[][] BONES = {{"head"}, {"body", "skirt_f", "skirt_b", "arm_l", "arm_r", "leg_l", "leg_r"}, {"foot_l", "foot_r"}, {"back", "cape"}};
    private static final Map<UUID, String[]> WORN = new ConcurrentHashMap<>();
    /** The wardrobe window tries things on its own player only, while it draws it. */
    static String[] preview;

    static String[] worn(UUID id) {
        var me = Minecraft.getInstance().player;
        return preview != null && me != null && me.getUUID().equals(id) ? preview : WORN.get(id);
    }

    /** Called by PipiTravel for every armour piece: slot = head / chest / legs / feet. */
    public static boolean hides(UUID id, String slot) {
        String[] w = worn(id);
        if (w == null) return false;
        return switch (slot) { case "head" -> w[HAT] != null; case "chest", "legs" -> w[CLOTHES] != null; case "feet" -> w[SHOES] != null; default -> false; };
    }

    @SubscribeEvent
    public static void chat(ClientChatReceivedEvent.System event) {
        String text = event.getMessage().getString();
        if (!text.startsWith("PIPI_COS:")) return;
        event.setCanceled(true);
        String[] p = text.split(":");
        if (p.length != 6) return;
        try {
            UUID id = UUID.fromString(p[1]);
            String[] w = new String[4];
            boolean any = false;
            for (int i = 0; i < 4; i++) if (p[2 + i].matches("[a-z0-9_]+")) { w[i] = p[2 + i]; any = true; }
            if (any) WORN.put(id, w); else WORN.remove(id);
        } catch (IllegalArgumentException ignored) { }
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { WORN.clear(); preview = null; }

    @SubscribeEvent
    public static void open(ScreenEvent.Opening event) {
        if (event.getNewScreen() instanceof net.minecraft.client.gui.screens.inventory.ContainerScreen chest && !(chest instanceof WardrobeScreen)
            && (WardrobeScreen.TITLE.equals(chest.getTitle().getString()) || WardrobeScreen.SHOP_TITLE.equals(chest.getTitle().getString())) && Minecraft.getInstance().player != null)
            event.setNewScreen(new WardrobeScreen(chest.getMenu(), Minecraft.getInstance().player.getInventory(), chest.getTitle()));
    }

    /** The jacket / sleeve / trouser layer of the skin would stick through the clothes. The renderer sets these again before every player it draws. */
    @SubscribeEvent
    public static void layers(RenderPlayerEvent.Pre event) {
        String[] w = worn(event.getEntity().getUUID());
        if (w == null || w[CLOTHES] == null || PetModels.get("cos_" + w[CLOTHES]) == null) return;
        PlayerModel<?> m = event.getRenderer().getModel();
        m.jacket.visible = m.leftPants.visible = m.rightPants.visible = false;
        if (!w[CLOTHES].equals("ostrich")) m.leftSleeve.visible = m.rightSleeve.visible = false;   // the ballet dress leaves the arms bare
    }

    /** First person: the sleeve on the bare hand (same pose as PlayerRenderer.renderHand). */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void hand(RenderArmEvent event) {
        String[] w = worn(event.getPlayer().getUUID());
        PetModels.Model m = w == null || w[CLOTHES] == null ? null : PetModels.get("cos_" + w[CLOTHES]);
        if (m == null) return;
        int side = event.getArm() == HumanoidArm.RIGHT ? 1 : -1;
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(-5 * side / 16f, 2 / 16f, 0);
        pose.mulPose(Axis.ZP.rotation(.1f * side));
        part(m, side > 0 ? "arm_r" : "arm_l", 5 * side, 22, 0, slim(event.getPlayer()) ? side : 0, pose,
            event.getMultiBufferSource().getBuffer(RenderType.entityCutoutNoCull(m.texture)), OverlayTexture.NO_OVERLAY, event.getPackedLight());
        pose.popPose();
    }

    private static boolean slim(AbstractClientPlayer player) { return player.getSkin().model() == PlayerSkin.Model.SLIM; }

    /** Draws a bone of the figure at the origin of the current (player model) space; x, y, z = the joint in figure coordinates. narrow = side of a slim arm. */
    private static void part(PetModels.Model m, String bone, float x, float y, float z, int narrow, PoseStack pose, VertexConsumer vc, int overlay, int light) {
        pose.pushPose();
        pose.mulPose(Axis.ZP.rotationDegrees(180));   // figure (y up) -> player model space (y down); both face -z
        pose.scale(1 / 16f, 1 / 16f, 1 / 16f);
        pose.translate(-x, -y, -z);
        if (narrow != 0) { pose.translate(4 * narrow, 0, 0); pose.scale(.79f, 1, 1); pose.translate(-4 * narrow, 0, 0); }
        m.drawPart(bone, pose, vc, overlay, light);
        pose.popPose();
    }

    private static final class Layer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
        Layer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) { super(parent); }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
                           float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
            String[] w = worn(player.getUUID());
            if (w == null || player.isInvisible() || player.isSpectator()) return;
            dress(getParentModel(), w, slim(player), pose, m -> buffers.getBuffer(RenderType.entityCutoutNoCull(m.texture)), LivingEntityRenderer.getOverlayCoords(player, 0), light);
        }

        static void dress(PlayerModel<?> p, String[] w, boolean thin, PoseStack pose, java.util.function.Function<PetModels.Model, VertexConsumer> buffer, int overlay, int light) {
            for (int slot = 0; slot < 4; slot++) {
                PetModels.Model m = w[slot] == null ? null : PetModels.get("cos_" + w[slot]);
                if (m == null) continue;
                VertexConsumer vc = buffer.apply(m);
                switch (slot) {
                    case HAT -> on(p.head, m, "head", 0, 24, 0, 0, pose, vc, overlay, light);
                    case CLOTHES -> {
                        int slim = thin ? 1 : 0;
                        on(p.body, m, "body", 0, 24, 0, 0, pose, vc, overlay, light);
                        on(p.rightArm, m, "arm_r", 5, 22, 0, slim, pose, vc, overlay, light);
                        on(p.leftArm, m, "arm_l", -5, 22, 0, -slim, pose, vc, overlay, light);
                        on(p.rightLeg, m, "leg_r", 2, 12, 0, 0, pose, vc, overlay, light);
                        on(p.leftLeg, m, "leg_l", -2, 12, 0, 0, pose, vc, overlay, light);
                        // skirts hang from the hip: the front panel goes with the leg in front, the back panel with the one behind
                        skirt(p, m, "skirt_f", Math.min(0, Math.min(p.rightLeg.xRot, p.leftLeg.xRot)), pose, vc, overlay, light);
                        skirt(p, m, "skirt_b", Math.max(0, Math.max(p.rightLeg.xRot, p.leftLeg.xRot)), pose, vc, overlay, light);
                    }
                    case SHOES -> {
                        on(p.rightLeg, m, "foot_r", 2, 12, 0, 0, pose, vc, overlay, light);
                        on(p.leftLeg, m, "foot_l", -2, 12, 0, 0, pose, vc, overlay, light);
                    }
                    default -> {
                        on(p.body, m, "back", 0, 24, 0, 0, pose, vc, overlay, light);
                        // a cape swings with the steps and lifts off the saddle when its wearer sits
                        float swing = p.riding ? .65f : Math.clamp(Math.max(Math.abs(p.rightLeg.xRot), Math.abs(p.leftLeg.xRot)) * .45f, 0f, .5f);
                        pose.pushPose();
                        p.body.translateAndRotate(pose);
                        pose.translate(0, 1 / 16f, 3 / 16f);
                        pose.mulPose(Axis.XP.rotation(swing));
                        part(m, "cape", 0, 23, 3, 0, pose, vc, overlay, light);
                        pose.popPose();
                    }
                }
            }
        }

        private static void on(ModelPart joint, PetModels.Model m, String bone, float x, float y, float z, int narrow, PoseStack pose, VertexConsumer vc, int overlay, int light) {
            pose.pushPose();
            joint.translateAndRotate(pose);
            part(m, bone, x, y, z, narrow, pose, vc, overlay, light);
            pose.popPose();
        }

        private static void skirt(PlayerModel<?> p, PetModels.Model m, String bone, float turn, PoseStack pose, VertexConsumer vc, int overlay, int light) {
            pose.pushPose();
            pose.translate((p.rightLeg.x + p.leftLeg.x) / 32f, (p.rightLeg.y + p.leftLeg.y) / 32f, (p.rightLeg.z + p.leftLeg.z) / 32f);
            pose.mulPose(Axis.XP.rotation(turn));
            if (p.riding && turn < 0) pose.scale(1.15f, 1, 1);   // over both knees
            part(m, bone, 0, 12, 0, 0, pose, vc, overlay, light);
            pose.popPose();
        }
    }

    // ------------------------------------------------------------------ pictures in the window
    /** One piece of a set (slot 0..3) or its mount skin (4), turned by angle, fitted into the box. */
    static void draw(GuiGraphics g, String set, int slot, float cx, float cy, float w, float h, float angle, float time, boolean dark) {
        PetModels.Model m = PetModels.get((slot == MOUNT ? "skin_" : "cos_") + set);
        if (m == null) return;
        float[] b = slot == MOUNT ? m.bounds() : m.bounds(BONES[slot]);
        if (b[0] > b[3]) return;
        float dx = b[3] - b[0], dy = b[4] - b[1], dz = b[5] - b[2], k = Math.min(w / (dx * .9f + dz * .5f), h / (dy + (dx + dz) * .13f));
        g.flush();
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(cx, cy, 120);
        pose.scale(k, -k, k);
        pose.mulPose(Axis.XP.rotationDegrees(14));
        pose.mulPose(Axis.YP.rotationDegrees(180 + angle));
        pose.translate(-(b[0] + b[3]) / 2, -(b[1] + b[4]) / 2, -(b[2] + b[5]) / 2);
        Lighting.setupForEntityInInventory();
        VertexConsumer vc = g.bufferSource().getBuffer(RenderType.entityCutoutNoCull(m.texture));
        int light = dark ? 0x600060 : 0xF000F0;
        if (slot == MOUNT) m.draw(MOUNT_KEY.computeIfAbsent(set + (time > 0), x -> new Object()), Math.max(0, time), time > 0 ? 1 : 0, false, pose, vc, OverlayTexture.NO_OVERLAY, light);
        else for (String bone : BONES[slot]) m.drawPart(bone, pose, vc, OverlayTexture.NO_OVERLAY, light);
        g.flush();
        Lighting.setupFor3DItems();
        pose.popPose();
    }
    private static final Map<String, Object> MOUNT_KEY = new java.util.HashMap<>();

    @EventBusSubscriber(modid = "pipifacilities", bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Setup {
        @SubscribeEvent
        public static void addLayers(EntityRenderersEvent.AddLayers event) {
            for (PlayerSkin.Model skin : event.getSkins()) if (event.getSkin(skin) instanceof PlayerRenderer renderer) renderer.addLayer(new Layer(renderer));
        }
    }
}
