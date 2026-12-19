package com.example.minichaos.client;

import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;

/** Fresh hierarchical plush rig: head-owned bangs and hair locks swing independently. */
public final class MuichiroPlushModel {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(
            new ResourceLocation("mini_chaos", "muichiro_plush"), "main");

    public final ModelPart root;
    public final ModelPart head;
    public final ModelPart leftArm;
    public final ModelPart rightArm;
    public final ModelPart frontHair;
    public final ModelPart leftHair;
    public final ModelPart rightHair;
    public final ModelPart rearHair;
    private boolean blink;
    private boolean smile;

    public MuichiroPlushModel(ModelPart bakedRoot) {
        root = bakedRoot;
        head = root.getChild("head");
        leftArm = root.getChild("left_arm");
        rightArm = root.getChild("right_arm");
        frontHair = head.getChild("front_hair");
        leftHair = head.getChild("left_hair");
        rightHair = head.getChild("right_hair");
        rearHair = head.getChild("rear_hair");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create(),
                PartPose.offset(0.0F, 14.0F, 0.0F));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create(),
                PartPose.offset(-3.18F, 8.65F, -0.80F));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create(),
                PartPose.offset(3.18F, 8.65F, -0.80F));
        head.addOrReplaceChild("front_hair", CubeListBuilder.create(),
                PartPose.offset(0.0F, 3.75F, -0.10F));
        head.addOrReplaceChild("left_hair", CubeListBuilder.create(),
                PartPose.offset(-5.0F, -0.65F, 0.45F));
        head.addOrReplaceChild("right_hair", CubeListBuilder.create(),
                PartPose.offset(5.0F, -0.65F, 0.45F));
        head.addOrReplaceChild("rear_hair", CubeListBuilder.create(),
                PartPose.offset(0.0F, -0.8F, 3.05F));
        return LayerDefinition.create(mesh, 16, 16);
    }

    public void animate(float age, boolean blink, boolean smile) {
        float breath = (float)Math.sin(age * 0.075F);
        root.y = breath * 0.055F;
        head.xRot = (float)Math.sin(age * 0.021F) * 0.025F;
        head.yRot = (float)Math.sin(age * 0.017F) * 0.045F;
        head.zRot = (float)Math.sin(age * 0.027F) * 0.018F;
        leftArm.xRot = 0.045F + breath * 0.020F;
        rightArm.xRot = 0.045F - breath * 0.020F;
        leftArm.zRot = 0.25F + breath * 0.018F;
        rightArm.zRot = -0.25F - breath * 0.018F;
        frontHair.zRot = (float)Math.sin(age * 0.042F) * 0.018F;
        frontHair.xRot = (float)Math.sin(age * 0.035F) * 0.014F;
        leftHair.zRot = (float)Math.sin(age * 0.046F) * 0.035F;
        rightHair.zRot = -(float)Math.sin(age * 0.046F) * 0.035F;
        leftHair.xRot = (float)Math.sin(age * 0.031F) * 0.018F;
        rightHair.xRot = -(float)Math.sin(age * 0.031F) * 0.018F;
        rearHair.yRot = (float)Math.sin(age * 0.024F) * 0.022F;
        this.blink = blink;
        this.smile = smile;
    }

    public boolean blink() { return blink; }
    public boolean smile() { return smile; }
}
