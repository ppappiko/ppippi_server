package dev.pipi.travel;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/**
 * 탑승 자세: riders of some PipiFacilities pets do not sit (Pet#shouldRiderSit = false), this poses their arms / legs.
 * 썬더쉽 = 양털 공 위에 서서 두 발로 굴린다 (팔 벌려 균형), 펭이 = 엎드린 펭귄 위에 보드 타듯 선다,
 * 포포 = 머리 위의 요정이 두 팔을 붙잡고 날고 다리는 대롱대롱. Called from the HumanoidModel#setupAnim mixin (tail).
 */
public final class RidePose {
    private RidePose() {}

    public static void apply(LivingEntity entity, HumanoidModel<?> m, float age) {
        Entity v = entity.getVehicle();
        if (v == null) return;
        var key = BuiltInRegistries.ENTITY_TYPE.getKey(v.getType());
        if (!"pipifacilities".equals(key.getNamespace())) return;
        boolean moving = (v instanceof LivingEntity le && le.walkAnimation.speed() > .015f) || v.getDeltaMovement().horizontalDistanceSqr() > 1e-4;
        switch (key.getPath()) {
            case "pet_thundersheep" -> {
                // the ball turns once per 0.6 s (12 ticks): one left + one right step per turn
                float step = moving ? (float) Math.sin(age * Math.PI * 2 / 12) * .6f : (float) Math.sin(age * .12f) * .08f;
                m.rightLeg.xRot = step; m.leftLeg.xRot = -step;
                m.rightLeg.zRot = .04f; m.leftLeg.zRot = -.04f;
                float wob = (float) Math.sin(age * (moving ? .35f : .15f)) * .18f;
                m.rightArm.xRot = -.15f; m.leftArm.xRot = -.15f;
                m.rightArm.zRot = 1.25f + wob; m.leftArm.zRot = -1.25f + wob;
            }
            case "pet_penguin" -> {
                float sway = (float) Math.sin(age * (moving ? .2f : .08f)) * (moving ? .22f : .1f);
                m.rightLeg.xRot = .1f; m.leftLeg.xRot = -.1f;
                m.rightLeg.zRot = .2f; m.leftLeg.zRot = -.2f;   // 다리를 벌리고 보드 위에
                m.rightArm.xRot = -.1f; m.leftArm.xRot = -.1f;
                m.rightArm.zRot = 1.05f + sway; m.leftArm.zRot = -1.05f + sway;
            }
            case "pet_fairy" -> {
                float tug = (float) Math.sin(age * .7f) * .07f;
                m.rightArm.xRot = -2.95f + tug; m.leftArm.xRot = -2.95f - tug;   // 두 팔을 위로 (요정이 붙잡고 있다)
                m.rightArm.yRot = 0; m.leftArm.yRot = 0;
                m.rightArm.zRot = -.12f; m.leftArm.zRot = .12f;
                float dangle = (float) Math.sin(age * .22f) * .3f, trail = moving ? .35f : 0;
                m.rightLeg.xRot = trail + dangle; m.leftLeg.xRot = trail - dangle;
                m.rightLeg.zRot = .05f; m.leftLeg.zRot = -.05f;
            }
            default -> { }
        }
    }
}
