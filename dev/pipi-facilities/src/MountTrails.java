package dev.pipi.facilities;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.logging.LogUtils;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 탈것 치장 이펙트: a ridden pet that wears a mount skin leaves the pieces of its concept behind while it runs (TrailMoves; models: dev/art/make-mount-trails.mjs --apply).
 * Client only: every client works it out from the pet it sees, the server sends nothing. 비디오 설정의 입자 "최소"로 끌 수 있다.
 */
@EventBusSubscriber(modid = "pipifacilities", value = Dist.CLIENT)
public final class MountTrails {
    private MountTrails() {}
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("pipifacilities", "textures/entity/trails.png");
    private static final int LIMIT = 1500;
    private static final double SEEN = 64, RAD = Math.PI / 180;

    /** quads: 4 corners of x, y, z (16 = 1 block), u, v each. radius in blocks, for culling. */
    private record Model(boolean soft, float[] quads) {}
    private record Piece(TrailMoves.Part part, Model model, int k, double d, double born, double x, double y, double z, float turn, float size, int light, int owner) {}
    private static final class Track {
        String look; List<TrailMoves.Part> parts; double far; final double[] next; final int[] k; int seen;
        Track(String look, List<TrailMoves.Part> parts) { this.look = look; this.parts = parts; next = new double[parts.size()]; k = new int[parts.size()]; }
    }

    private static Map<String, Model> models;
    private static final Map<Integer, Track> TRACKS = new HashMap<>();
    private static final ArrayDeque<Piece> PIECES = new ArrayDeque<>();
    private static ClientLevel level;
    private static int now;

    private static Map<String, Model> models() {
        if (models != null) return models;
        Map<String, Model> out = new HashMap<>();
        try (var in = new InputStreamReader(Minecraft.getInstance().getResourceManager().open(ResourceLocation.fromNamespaceAndPath("pipifacilities", "trails/trails.json")), StandardCharsets.UTF_8)) {
            JsonObject all = JsonParser.parseReader(in).getAsJsonObject();
            for (Map.Entry<String, JsonElement> e : all.entrySet()) {
                JsonArray q = e.getValue().getAsJsonObject().getAsJsonArray("quads");
                float[] v = new float[q.size() * 20];
                for (int i = 0; i < q.size(); i++) for (int j = 0; j < 20; j++) v[i * 20 + j] = q.get(i).getAsJsonArray().get(j).getAsFloat();
                out.put(e.getKey(), new Model(e.getValue().getAsJsonObject().get("soft").getAsBoolean(), v));
            }
        } catch (Exception e) { LogUtils.getLogger().warn("[PipiFacilities] mount trails could not be loaded: {}", e.toString()); }
        return models = out;
    }

    private static void clear() { TRACKS.clear(); PIECES.clear(); }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != level) { level = mc.level; clear(); }
        if (level == null || mc.isPaused()) return;
        now++;
        for (Iterator<Piece> i = PIECES.iterator(); i.hasNext(); ) { Piece p = i.next(); if ((now - p.born) / 20 > p.part.life()) i.remove(); }
        if (mc.options.particles().get() == ParticleStatus.MINIMAL) { clear(); return; }
        Vec3 eye = mc.gameRenderer.getMainCamera().getPosition();
        for (Entity e : level.entitiesForRendering())
            if (e instanceof PipiPets.Pet pet && pet.isVehicle() && !pet.isInvisible() && pet.look().startsWith("skin_") && pet.distanceToSqr(eye) < SEEN * SEEN) run(pet);
        TRACKS.values().removeIf(t -> t.seen != now);
    }

    private static void run(PipiPets.Pet pet) {
        List<TrailMoves.Part> parts = TrailMoves.SETS.get(pet.look().substring(5));
        if (parts == null) return;
        Track t = TRACKS.get(pet.getId());
        if (t == null || !t.look.equals(pet.look())) TRACKS.put(pet.getId(), t = new Track(pet.look(), parts));
        t.seen = now;
        double dx = pet.getX() - pet.xo, dy = pet.getY() - pet.yo, dz = pet.getZ() - pet.zo, step = Math.sqrt(dx * dx + dz * dz);
        if (step < .03 || step > 4) return;   // standing, or moved by a warp
        float size = pet.getScale() * (pet.isShiny() ? PipiPets.SHINY_SCALE : 1f), turn = (float) Math.atan2(-dx, -dz);
        boolean ground = pet.onGround() || !level.noCollision(pet, pet.getBoundingBox().move(0, -.25, 0));
        double from = t.far;
        t.far += step / size;   // a bigger pet leaves bigger pieces further apart
        for (int i = 0; i < parts.size(); i++) {
            TrailMoves.Part part = parts.get(i);
            for (; t.next[i] <= t.far; t.next[i] += part.gap(), t.k[i]++) {
                if (part.ground() && !ground || PIECES.size() >= LIMIT) continue;
                Model model = models().get(part.model(t.k[i]));
                if (model == null) continue;
                double f = Math.clamp((t.next[i] - from) / (t.far - from), 0, 1), x = pet.xo + dx * f, y = pet.yo + dy * f, z = pet.zo + dz * f;   // on screen the pet passes this spot during the coming tick
                PIECES.add(new Piece(part, model, t.k[i], t.next[i], now + f, x, y, z, turn, size,
                    part.bright() ? LightTexture.FULL_BRIGHT : LevelRenderer.getLightColor(level, BlockPos.containing(x, y + .6, z)), pet.getId()));
            }
        }
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || PIECES.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        Vec3 eye = event.getCamera().getPosition();
        Entity ridden = mc.player == null || event.getCamera().isDetached() ? null : mc.player.getVehicle();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        RenderType hard = RenderType.entityCutoutNoCull(TEXTURE), soft = RenderType.entityTranslucent(TEXTURE);
        TrailMoves.Pose o = new TrailMoves.Pose();
        for (int pass = 0; pass < 2; pass++) {
            VertexConsumer vc = null;
            for (Piece p : PIECES) {
                if (p.model.soft != (pass == 1)) continue;
                double age = (now + partial - p.born) / 20, u = age / p.part.life();
                if (u < 0 || u >= 1) continue;
                double x = p.x - eye.x, y = p.y - eye.y, z = p.z - eye.z, far = x * x + y * y + z * z;
                if (far > SEEN * SEEN || ridden != null && p.owner == ridden.getId() && !p.part.ground() && far < 12) continue;   // first person: nothing flies through the rider's eyes
                if (!event.getFrustum().isVisible(new net.minecraft.world.phys.AABB(p.x, p.y, p.z, p.x, p.y, p.z).inflate(4 * p.size))) continue;
                p.part.move().at(age, u, p.k, p.d, o);
                if (o.s < .02 || o.wide < .02 || o.tall < .02) continue;
                if (vc == null) vc = buffers.getBuffer(pass == 0 ? hard : soft);
                draw(p, o, event.getPoseStack(), (float) x, (float) y, (float) z, vc);
            }
            if (vc != null) buffers.endBatch(pass == 0 ? hard : soft);
        }
    }

    private static void draw(Piece p, TrailMoves.Pose o, PoseStack pose, float x, float y, float z, VertexConsumer vc) {
        Matrix4f m = new Matrix4f(pose.last().pose()).translate(x, y, z).rotateY(p.turn).scale(p.size)
            .translate((float) o.x, (float) o.y, (float) o.z).rotateY((float) (o.ry * RAD)).rotateX((float) (o.rx * RAD)).rotateZ((float) (o.rz * RAD))
            .scale((float) (o.s * o.wide / 16), (float) (o.s * o.tall / 16), (float) (o.s * o.len / 16));
        float[] q = p.model.quads;
        Vector3f v = new Vector3f();
        for (int i = 0; i < q.length; i += 5) {
            m.transformPosition(q[i], q[i + 1], q[i + 2], v);
            vc.addVertex(v.x, v.y, v.z, -1, q[i + 3], q[i + 4], OverlayTexture.NO_OVERLAY, p.light, 0, 1, 0);   // the shading is painted on
        }
    }
}
