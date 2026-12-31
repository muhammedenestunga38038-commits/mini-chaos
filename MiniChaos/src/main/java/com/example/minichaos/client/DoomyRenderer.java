package com.example.minichaos.client;

import com.example.minichaos.MiniChaos;
import com.example.minichaos.entity.DoomyEntity;
import com.example.minichaos.registry.ModEntities;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** A straw training dummy on a post, with a target painted on its chest. */
public class DoomyRenderer extends MobRenderer<DoomyEntity, DoomyRenderer.Model> {
    private static final ModelLayerLocation LAYER =
            new ModelLayerLocation(new ResourceLocation(MiniChaos.MOD_ID, "doomy"), "main");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(MiniChaos.MOD_ID, "textures/entity/doomy.png");

    public DoomyRenderer(EntityRendererProvider.Context context) {
        super(context, new Model(context.bakeLayer(LAYER)), 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(DoomyEntity entity) {
        return TEXTURE;
    }

    public static class Model extends EntityModel<DoomyEntity> {
        private final ModelPart root;

        Model(ModelPart root) {
            this.root = root;
        }

        static LayerDefinition create() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition root = mesh.getRoot();
            // entity model space: y grows downwards, feet at y = 24
            root.addOrReplaceChild("base", CubeListBuilder.create().texOffs(0, 48).addBox(-6, 22, -6, 12, 2, 12),
                    PartPose.ZERO);
            root.addOrReplaceChild("post", CubeListBuilder.create().texOffs(48, 0).addBox(-1.5F, 10, -1.5F, 3, 12, 3),
                    PartPose.ZERO);
            root.addOrReplaceChild("torso", CubeListBuilder.create().texOffs(0, 0).addBox(-5, -2, -3, 10, 13, 6),
                    PartPose.ZERO);
            root.addOrReplaceChild("arms", CubeListBuilder.create().texOffs(0, 36).addBox(-13, 0, -1.5F, 26, 3, 3),
                    PartPose.ZERO);
            root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 19).addBox(-4, -10, -4, 8, 8, 8),
                    PartPose.ZERO);
            // Santa hat fitted to the 8x8x8 head (top at y = -10): fur brim, leaning cone, pom-pom
            root.addOrReplaceChild("hat_brim", CubeListBuilder.create().texOffs(0, 64).addBox(-4.6F, -11.0F, -4.6F, 9.2F, 2.2F, 9.2F),
                    PartPose.ZERO);
            root.addOrReplaceChild("hat_low", CubeListBuilder.create().texOffs(0, 78).addBox(-3.6F, -13.6F, -3.6F, 7.2F, 2.8F, 7.2F),
                    PartPose.ZERO);
            root.addOrReplaceChild("hat_mid", CubeListBuilder.create().texOffs(30, 78).addBox(-2.6F, -2.6F, -2.6F, 5.2F, 3.0F, 5.2F),
                    PartPose.offsetAndRotation(0.6F, -13.6F, 0.0F, 0.0F, 0.0F, 0.28F));
            root.addOrReplaceChild("hat_tip", CubeListBuilder.create().texOffs(0, 90).addBox(-1.5F, -2.4F, -1.5F, 3.0F, 2.8F, 3.0F),
                    PartPose.offsetAndRotation(1.6F, -15.8F, 0.0F, 0.0F, 0.0F, 0.75F));
            root.addOrReplaceChild("hat_pom", CubeListBuilder.create().texOffs(40, 66).addBox(-1.5F, -1.5F, -1.5F, 3.0F, 3.0F, 3.0F),
                    PartPose.offset(4.0F, -17.0F, 0.0F));
            return LayerDefinition.create(mesh, 64, 96);
        }

        @Override
        public void setupAnim(DoomyEntity entity, float limbSwing, float limbSwingAmount, float age, float yaw, float pitch) {
            // a short shudder when struck
            root.zRot = entity.hurtTime > 0 ? (float) Math.sin(entity.hurtTime * 1.6F) * 0.04F : 0.0F;
        }

        @Override
        public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay,
                                   float red, float green, float blue, float alpha) {
            root.render(pose, buffer, light, overlay, red, green, blue, alpha);
        }
    }

    @Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        @SubscribeEvent
        public static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
            event.registerLayerDefinition(LAYER, Model::create);
        }

        @SubscribeEvent
        public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerEntityRenderer(ModEntities.DOOMY.get(), DoomyRenderer::new);
        }
    }
}
