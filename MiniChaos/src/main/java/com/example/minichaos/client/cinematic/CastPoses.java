package com.example.minichaos.client.cinematic;

import com.example.minichaos.client.AtomicVfx;
import com.example.minichaos.client.HollowPurpleVfx;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

import javax.annotation.Nullable;

import static com.example.minichaos.client.cinematic.AbilityTimelines.ss;

/**
 * Casting poses applied through the item's ArmPose, which runs inside setupAnim
 * (changes made before rendering would be overwritten by the vanilla animation).
 */
public final class CastPoses {
    private static final HumanoidModel.ArmPose CAST = HumanoidModel.ArmPose.create("MINI_CHAOS_CAST", true,
            (model, entity, arm) -> apply(model, entity));

    /**
     * Must run while items are being constructed. ArmPose is an extensible enum: adding a constant
     * after the player model has already switched over it crashes with ArrayIndexOutOfBounds.
     */
    public static void bootstrap() {}

    @Nullable
    public static HumanoidModel.ArmPose pose(LivingEntity entity, ItemStack stack) {
        int id = entity.getId();
        return HollowPurpleVfx.active().containsKey(id) || AtomicVfx.active().containsKey(id)
                || com.example.minichaos.client.TengaiVfx.active().containsKey(id)
                || com.example.minichaos.client.PhoenixVfx.active().containsKey(id) ? CAST : null;
    }

    private static void apply(HumanoidModel<?> model, LivingEntity entity) {
        HollowPurpleVfx.Effect hollow = HollowPurpleVfx.active().get(entity.getId());
        if (hollow != null) {
            float t = hollow.ageTicks();
            float left = ss(6.0F, 30.0F, t), right = ss(70.0F, 92.0F, t);
            float together = ss(124.0F, 196.0F, t);
            float release = ss(282.0F, 288.0F, t), relax = ss(330.0F, 380.0F, t);
            float raise = -1.3F - 0.25F * together - 0.1F * release;
            model.leftArm.xRot = raise * left * (1.0F - relax);
            model.rightArm.xRot = raise * right * (1.0F - relax);
            model.leftArm.zRot = -0.55F * left * (1.0F - together);
            model.rightArm.zRot = 0.55F * right * (1.0F - together);
            model.leftArm.yRot = 0.45F * together * (1.0F - release);
            model.rightArm.yRot = -0.45F * together * (1.0F - release);
            return;
        }
        com.example.minichaos.client.PhoenixVfx.Effect phoenix =
                com.example.minichaos.client.PhoenixVfx.active().get(entity.getId());
        if (phoenix != null) { // blade drawn back over the shoulder, a driving cut, then the landing
            float t = phoenix.ageTicks();
            float raise = ss(12.0F, 40.0F, t), dash = ss(60.0F, 66.0F, t), land = ss(78.0F, 82.0F, t);
            float relax = 1.0F - ss(115.0F, 138.0F, t);
            float right = -2.55F * raise + 1.05F * dash + 1.15F * land;
            float left = -2.1F * raise + 0.6F * dash + 1.15F * land;
            model.rightArm.xRot = right * relax;
            model.leftArm.xRot = left * relax;
            model.rightArm.zRot = 0.45F * raise * (1.0F - dash) * relax;
            model.leftArm.yRot = 0.85F * raise * (1.0F - land) * relax;
            model.rightArm.yRot = -0.25F * dash * relax;
            return;
        }
        com.example.minichaos.client.TengaiVfx.Effect tengai =
                com.example.minichaos.client.TengaiVfx.active().get(entity.getId());
        if (tengai != null) {   // both palms raised to the sky, then dropped with the impact
            float t = tengai.ageTicks();
            float raise = ss(0.0F, 40.0F, t) * (1.0F - ss(250.0F, 285.0F, t));
            model.rightArm.xRot = -2.55F * raise;
            model.leftArm.xRot = -2.55F * raise;
            model.rightArm.zRot = 0.28F * raise;
            model.leftArm.zRot = -0.28F * raise;
            return;
        }
        AtomicVfx.Effect atomic = AtomicVfx.active().get(entity.getId());
        if (atomic == null) return;
        float t = AbilityTimelines.atomicAge(atomic);
        // Gather at chest, raise overhead with anticipation, strike down, hold, recover.
        float hold = ss(0.0F, 40.0F, t), lift = ss(130.0F, 185.0F, t), strike = ss(195.0F, 202.0F, t);
        float relax = ss(300.0F, 390.0F, t);
        float right = -1.2F * hold - 1.75F * lift + 2.35F * strike;
        model.rightArm.xRot = right * (1.0F - relax);
        model.leftArm.xRot = (-1.0F * hold - 1.7F * lift + 2.2F * strike) * (1.0F - relax);
        model.rightArm.yRot = -0.35F * hold * (1.0F - relax);
        model.leftArm.yRot = 0.45F * hold * (1.0F - relax);
    }

    private CastPoses() {}
}
