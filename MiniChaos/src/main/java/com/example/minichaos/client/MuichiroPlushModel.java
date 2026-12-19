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
 * New Muichiro plush rig based on the approved seated chibi reference.
 * The geometry is built by MuichiroPlushRenderer; these parts provide stable
 * articulation pivots for breathing, head tilt, arms and independent hair locks.
 */
public final class MuichiroPlushModel {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(
            new ResourceLocation("mini_chaos", "muichiro_plush_rev29_final"), "main");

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
                PartPose.offset(0.0F, 12.25F, 0.0F));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create(),
                PartPose.offset(-3.12F, 6.55F, -0.42F));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create(),
                PartPose.offset(3.12F, 6.55F, -0.42F));
        head.addOrReplaceChild("front_hair", CubeListBuilder.create(),
                PartPose.offset(0.0F, 2.7F, -3.15F));
        head.addOrReplaceChild("left_hair", CubeListBuilder.create(),
                PartPose.offset(-4.75F, -1.0F, -0.05F));
        head.addOrReplaceChild("right_hair", CubeListBuilder.create(),
                PartPose.offset(4.75F, -1.0F, -0.05F));
        head.addOrReplaceChild("rear_hair", CubeListBuilder.create(),
                PartPose.offset(0.0F, -1.4F, 3.2F));
        return LayerDefinition.create(mesh, 16, 16);
    }

    public void animate(float age, boolean blink, boolean smile) {
        float breath = (float) Math.sin(age * 0.075F);
        root.y = breath * 0.035F;
        head.xRot = (float) Math.sin(age * 0.021F) * 0.022F;
        head.yRot = (float) Math.sin(age * 0.017F) * 0.038F;
        head.zRot = (float) Math.sin(age * 0.027F) * 0.014F;
        leftArm.xRot = 0.035F + breath * 0.018F;
        rightArm.xRot = 0.035F - breath * 0.018F;
        leftArm.zRot = 0.22F + breath * 0.014F;
        rightArm.zRot = -0.22F - breath * 0.014F;
        frontHair.zRot = (float) Math.sin(age * 0.042F) * 0.016F;
        leftHair.zRot = (float) Math.sin(age * 0.046F) * 0.028F;
        rightHair.zRot = -(float) Math.sin(age * 0.046F) * 0.028F;
        rearHair.yRot = (float) Math.sin(age * 0.024F) * 0.018F;
        this.blink = blink;
        this.smile = smile;
    }

    public boolean blink() { return blink; }
    public boolean smile() { return smile; }
}
