package com.example.minichaos.client;

import com.example.minichaos.MiniChaos;
import com.example.minichaos.registry.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;

/** Puts exactly one gauntlet (and the summoned sword) on the arm that holds the item. */
public final class GauntletRig {
    /** The main hand wins; a second copy in the other hand is never drawn. */
    @Nullable
    private static HumanoidArm wornArm(Player player) {
        if (player.getMainHandItem().is(ModItems.CHAOS_GLOVE.get())) return player.getMainArm();
        if (player.getOffhandItem().is(ModItems.CHAOS_GLOVE.get())) return player.getMainArm().getOpposite();
        return null;
    }

    static int coreColor(@Nullable Player player) {
        if (player == null) return 0xA455FF;
        int id = player.getId();
        int selected = player == Minecraft.getInstance().player ? ClientAbilityState.selectedId() : -1;
        if (selected == 0 || AtomicVfx.active().containsKey(id)) return 0x8FB4FF;
        if (selected == 1 || HollowPurpleVfx.active().containsKey(id)) return 0xA13BFF;
        if (selected == 2 || UnlimitedBladeWorksVfx.active().containsKey(id)) return 0xFF3B4A;
        if (selected == 3 || TengaiVfx.active().containsKey(id)) return 0xFF8A1E;
        if (selected == 4 || PhoenixVfx.active().containsKey(id)) return 0xFFB428;
        return 0xA455FF;
    }

    private static final int NONE = 0, COSMIC = 1, PHOENIX = 2;
    private static final Map<Integer, Summon> SUMMONS = new HashMap<>();

    /** A weapon grows out of the fist, and dissolves again before another may appear. */
    private static final class Summon {
        int kind = NONE;
        float shown;
        long last = System.nanoTime();
    }

    private static int wantedWeapon(Player player) {
        boolean self = player == Minecraft.getInstance().player;
        if (PhoenixVfx.active().containsKey(player.getId()) || self && ClientAbilityState.isPhoenixReady()) return PHOENIX;
        if (AtomicVfx.active().containsKey(player.getId()) || self && ClientAbilityState.isAtomicReady()) return COSMIC;
        return NONE;
    }

    /** Draws the summoned blade; the pose origin is 0.265 above the grip, blade towards +y. */
    private static void drawWeapon(PoseStack pose, MultiBufferSource buffers, int light, Player player) {
        Summon s = SUMMONS.computeIfAbsent(player.getId(), id -> new Summon());
        long now = System.nanoTime();
        float step = Math.min(0.1F, (now - s.last) / 1.0e9F);
        s.last = now;
        int wanted = wantedWeapon(player);
        if (s.kind != wanted) {
            s.shown -= step * 3.2F;
            if (s.shown <= 0.0F) {
                s.shown = 0.0F;
                s.kind = wanted;
            }
        } else if (s.kind != NONE) {
            s.shown = Math.min(1.0F, s.shown + step * 2.0F);
        }
        if (s.kind == NONE || s.shown <= 0.0F) return;
        float p = s.shown * s.shown * (3.0F - 2.0F * s.shown);
        pose.pushPose();
        pose.translate(0.0D, -0.265D, 0.0D); // the grip stays put while the blade grows
        pose.scale(0.55F + 0.45F * p, Math.max(0.03F, p), 0.55F + 0.45F * p);
        if (s.kind == COSMIC) {
            pose.translate(0.0D, 0.265D, 0.0D);
            CosmicSword.draw(pose, buffers, time(), light, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
        } else {
            pose.mulPose(Axis.YP.rotationDegrees(70.0F));
            pose.scale(0.62F, 0.62F, 0.62F);
            GauntletModel.PHOENIX_SWORD.render(pose, buffers, light, false, 0xFF8A1E, time());
        }
        pose.popPose();
        if (p < 0.98F) {
            pose.pushPose();
            pose.translate(0.0D, -0.265D, 0.0D);
            GauntletModel.halo(pose, buffers, p * 13.0F, 2.6F * (1.0F - p) + 1.0F,
                    s.kind == COSMIC ? 0xA9B8FF : 0xFF8020, time());
            pose.popPose();
        }
    }

    private static float time() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? 0.0F : (mc.level.getGameTime() % 24000L) + mc.getFrameTime();
    }

    /** Third person: parented to the arm bone, so it follows every animation without clipping. */
    private static final class Layer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
        Layer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
                           float limbSwing, float limbSwingAmount, float partialTick, float age,
                           float headYaw, float headPitch) {
            HumanoidArm arm = wornArm(player);
            if (arm == null || player.isInvisible()) return;
            boolean right = arm == HumanoidArm.RIGHT;
            ModelPart part = right ? getParentModel().rightArm : getParentModel().leftArm;
            boolean slim = "slim".equals(player.getModelName());
            pose.pushPose();
            part.translateAndRotate(pose);
            pose.translate((right ? -1.0D : 1.0D) * (slim ? 0.5D : 1.0D) / 16.0D, 10.0D / 16.0D, 0.0D);
            GauntletModel.GAUNTLET.render(pose, buffers, light, !right, coreColor(player), time());
            // Grip in the fist; the blade points forward, square to the forearm.
            pose.translate(0.0D, 1.2D / 16.0D, 0.0D);
            pose.mulPose(Axis.XP.rotationDegrees(-80.0F));
            pose.scale(1.55F, 1.55F, 1.55F);
            pose.translate(0.0D, 0.265D, 0.0D);
            drawWeapon(pose, buffers, light, player);
            pose.popPose();
        }
    }

    @Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Setup {
        @SubscribeEvent
        public static void addLayers(EntityRenderersEvent.AddLayers event) {
            for (String skin : event.getSkins()) {
                LivingEntityRenderer<?, ?> renderer = event.getSkin(skin);
                if (renderer instanceof PlayerRenderer player) player.addLayer(new Layer(player));
            }
        }
    }

    @Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
    public static final class FirstPerson {
        @SubscribeEvent
        public static void renderHand(RenderHandEvent event) {
            if (!event.getItemStack().is(ModItems.CHAOS_GLOVE.get())) return;
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer player = mc.player;
            if (player == null) return;
            event.setCanceled(true);
            // only one gauntlet: ignore an off-hand duplicate
            if (event.getHand() == InteractionHand.OFF_HAND && player.getMainHandItem().is(ModItems.CHAOS_GLOVE.get())) return;
            HumanoidArm arm = event.getHand() == InteractionHand.MAIN_HAND ? player.getMainArm()
                    : player.getMainArm().getOpposite();
            boolean right = arm == HumanoidArm.RIGHT;
            float side = right ? 1.0F : -1.0F;
            float swing = (float) Math.sin(Math.sqrt(event.getSwingProgress()) * Math.PI);
            double x = side * (0.52D - 0.12D * swing), y = -0.46D - event.getEquipProgress() * 0.6D, z = -0.78D - 0.16D * swing;
            MultiBufferSource buffers = event.getMultiBufferSource();
            int light = event.getPackedLight();
            PoseStack pose = event.getPoseStack();

            pose.pushPose();
            pose.translate(x, y, z);
            pose.mulPose(Axis.YP.rotationDegrees(side * 14.0F));
            pose.mulPose(Axis.XP.rotationDegrees(-70.0F));
            pose.mulPose(Axis.YP.rotationDegrees(side * 90.0F)); // back of the hand (and core) towards the camera
            GauntletModel.GAUNTLET.render(pose, buffers, light, !right, coreColor(player), time());
            // the player's own arm continues behind the gauntlet
            if (mc.getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer renderer) {
                pose.translate(side * 6.0D / 16.0D, -12.0D / 16.0D, 0.0D);
                if (right) renderer.renderRightHand(pose, buffers, light, player);
                else renderer.renderLeftHand(pose, buffers, light, player);
            }
            pose.popPose();

            pose.pushPose();
            pose.translate(x, y + 0.04D, z - 0.05D);
            pose.mulPose(Axis.ZP.rotationDegrees(side * (14.0F - 60.0F * swing)));
            pose.mulPose(Axis.XP.rotationDegrees(-24.0F - 55.0F * swing));
            pose.scale(1.1F, 1.1F, 1.1F);
            pose.translate(0.0D, 0.265D, 0.0D);
            drawWeapon(pose, buffers, light, player);
            pose.popPose();
        }
    }

    private GauntletRig() {}
}
