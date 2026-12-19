package com.example.minichaos.client;

import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;

/**
 * New plush rig: independent head, arms and hanging hair pivots. Geometry is supplied
 * by the smooth-mesh renderer, while this hierarchy owns the stable animation origins.
 */
public final class MuichiroPlushModel {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(
            new ResourceLocation("mini_chaos", "muichiro_plush"), "main");

    public final ModelPart root;
    public final ModelPart head;
    public final ModelPart leftArm;
    public final ModelPart rightArm;
    public final ModelPart leftHair;
    public final ModelPart rightHair;
    public final ModelPart rearHair;

    public MuichiroPlushModel(ModelPart bakedRoot) {
        root = bakedRoot;
        head = root.getChild("head");
        leftArm = root.getChild("left_arm");
        rightArm = root.getChild("right_arm");
        leftHair = root.getChild("left_hair");
        rightHair = root.getChild("right_hair");
        rearHair = root.getChild("rear_hair");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        // These are intentional empty pivot bones. The renderer supplies curved plush
        // geometry at their local origins so pivot corrections never distort the mesh.
        root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offset(0.0F, 13.0F, 0.0F));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(-3.15F, 9.45F, -1.55F));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(3.15F, 9.45F, -1.55F));
        root.addOrReplaceChild("left_hair", CubeListBuilder.create(), PartPose.offset(-5.35F, 12.8F, 0.35F));
        root.addOrReplaceChild("right_hair", CubeListBuilder.create(), PartPose.offset(5.35F, 12.8F, 0.35F));
        root.addOrReplaceChild("rear_hair", CubeListBuilder.create(), PartPose.offset(0.0F, 12.7F, 2.35F));
        return LayerDefinition.create(mesh, 16, 16);
    }

    public void animate(float age, boolean blink, boolean smile) {
        float breathe = (float) Math.sin(age * 0.075F);
        root.y = breathe * 0.10F;
        head.xRot = (float) Math.sin(age * 0.023F) * 0.035F;
        head.yRot = (float) Math.sin(age * 0.018F) * 0.065F;
        head.zRot = (float) Math.sin(age * 0.031F) * 0.022F;
        leftArm.xRot = 0.035F + breathe * 0.025F;
        rightArm.xRot = 0.035F - breathe * 0.025F;
        leftArm.zRot = 0.30F + breathe * 0.025F;
        rightArm.zRot = -0.30F - breathe * 0.025F;
        leftHair.zRot = (float) Math.sin(age * 0.050F) * 0.035F;
        rightHair.zRot = -(float) Math.sin(age * 0.050F) * 0.035F;
        rearHair.yRot = (float) Math.sin(age * 0.027F) * 0.025F;
        // Face state is exposed for the renderer's separate expression texture pass.
        this.blink = blink;
        this.smile = smile;
    }

    public boolean blink() { return blink; }
    public boolean smile() { return smile; }
    private boolean blink;
    private boolean smile;
}
