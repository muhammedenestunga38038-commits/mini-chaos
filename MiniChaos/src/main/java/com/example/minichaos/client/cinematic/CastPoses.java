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

    @Nullable
    public static HumanoidModel.ArmPose pose(LivingEntity entity, ItemStack stack) {
        int id = entity.getId();
        return HollowPurpleVfx.active().containsKey(id) || AtomicVfx.active().containsKey(id) ? CAST : null;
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
