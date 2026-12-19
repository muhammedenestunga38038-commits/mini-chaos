package com.example.minichaos.client;

import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.resources.ResourceLocation;

/** Larger seated chibi plush. The front facial pieces are deliberately layered in front of the fringe. */
public final class MuichiroPlushModel {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(new ResourceLocation("mini_chaos", "muichiro_plush"), "main");
    public final ModelPart root, torso, lap, leftLeg, rightLeg, leftArm, rightArm, head, headBase;
    public final ModelPart hairBack, hairCap, bangs, leftLock, rightLock, leftTip, rightTip;
    public final ModelPart eyeOutlines, eyeSclera, eyeIris, eyePupils, eyeGlints, eyesClosed, cheeks, nose, mouthSmall, mouthSmile, flowers, collar, buttons, bow, chestMark, hands;
    public float hairWave;

    public MuichiroPlushModel(ModelPart root) {
        this.root=root;
        torso=root.getChild("torso"); lap=root.getChild("lap");
        leftLeg=root.getChild("left_leg"); rightLeg=root.getChild("right_leg");
        leftArm=root.getChild("left_arm"); rightArm=root.getChild("right_arm");
        head=root.getChild("head"); headBase=head.getChild("head_base");
        hairBack=head.getChild("hair_back"); hairCap=head.getChild("hair_cap"); bangs=head.getChild("bangs");
        leftLock=head.getChild("left_lock"); rightLock=head.getChild("right_lock");
        leftTip=head.getChild("left_tip"); rightTip=head.getChild("right_tip");
        eyeOutlines=head.getChild("eye_outlines"); eyeSclera=head.getChild("eye_sclera"); eyeIris=head.getChild("eye_iris");
        eyePupils=head.getChild("eye_pupils"); eyeGlints=head.getChild("eye_glints"); eyesClosed=head.getChild("eyes_closed");
        cheeks=head.getChild("cheeks"); nose=head.getChild("nose"); mouthSmall=head.getChild("mouth_small"); mouthSmile=head.getChild("mouth_smile");
        flowers=head.getChild("flowers"); collar=root.getChild("collar"); buttons=root.getChild("buttons");
        bow=root.getChild("bow"); chestMark=root.getChild("chest_mark"); hands=root.getChild("hands");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh=new MeshDefinition();
        PartDefinition root=mesh.getRoot();
        // Compact seated legs, clearly visible feet, and a soft rounded lap.
        root.addOrReplaceChild("left_leg",CubeListBuilder.create().texOffs(0,0)
                .addBox(-5.25F,-3.05F,-4.8F,4.85F,3.05F,6.4F),PartPose.ZERO);
        root.addOrReplaceChild("right_leg",CubeListBuilder.create().texOffs(0,0)
                .addBox(.40F,-3.05F,-4.8F,4.85F,3.05F,6.4F),PartPose.ZERO);
        root.addOrReplaceChild("lap",CubeListBuilder.create().texOffs(0,0)
                .addBox(-4.9F,-4.1F,-2.8F,9.8F,2.6F,5.0F),PartPose.ZERO);
        root.addOrReplaceChild("torso",CubeListBuilder.create().texOffs(0,0)
                .addBox(-4.25F,-9.0F,-2.7F,8.5F,7.15F,5.7F),PartPose.ZERO);
        root.addOrReplaceChild("left_arm",CubeListBuilder.create().texOffs(0,0)
                .addBox(-1.2F,-.5F,-1.35F,3.25F,5.3F,3.25F),PartPose.offsetAndRotation(-3.75F,-8.0F,-2.1F,.12F,.02F,-.38F));
        root.addOrReplaceChild("right_arm",CubeListBuilder.create().texOffs(0,0)
                .addBox(-2.05F,-.5F,-1.35F,3.25F,5.3F,3.25F),PartPose.offsetAndRotation(3.75F,-8.0F,-2.1F,.12F,-.02F,.38F));
        root.addOrReplaceChild("collar",CubeListBuilder.create().texOffs(0,0)
                .addBox(-2.65F,-8.95F,-3.12F,5.3F,1.15F,.68F),PartPose.ZERO);
        root.addOrReplaceChild("buttons",CubeListBuilder.create().texOffs(0,0)
                .addBox(-.22F,-7.15F,-3.02F,.44F,.44F,.18F)
                .addBox(-.22F,-5.88F,-3.02F,.44F,.44F,.18F)
                .addBox(-.22F,-4.62F,-3.02F,.44F,.44F,.18F),PartPose.ZERO);
        root.addOrReplaceChild("bow",CubeListBuilder.create().texOffs(0,0)
                .addBox(-1.9F,-3.35F,-3.12F,1.52F,.68F,.34F)
                .addBox(.38F,-3.35F,-3.12F,1.52F,.68F,.34F)
                .addBox(-.34F,-3.46F,-3.18F,.68F,.82F,.46F),PartPose.ZERO);
        root.addOrReplaceChild("chest_mark",CubeListBuilder.create().texOffs(0,0)
                .addBox(1.35F,-5.5F,-3.06F,.44F,1.05F,.14F)
                .addBox(1.78F,-5.13F,-3.06F,.40F,.18F,.14F)
                .addBox(1.78F,-4.79F,-3.06F,.40F,.18F,.14F),PartPose.ZERO);
        root.addOrReplaceChild("hands",CubeListBuilder.create().texOffs(0,0)
                .addBox(-1.10F,-6.25F,-3.48F,1.12F,1.28F,1.18F)
                .addBox(-.02F,-6.25F,-3.48F,1.12F,1.28F,1.18F)
                .addBox(-.22F,-5.87F,-3.55F,.44F,.58F,1.00F),PartPose.ZERO);

        PartDefinition head=root.addOrReplaceChild("head",CubeListBuilder.create(),PartPose.offset(0,-8.35F,0));
        head.addOrReplaceChild("hair_back",CubeListBuilder.create().texOffs(0,0)
                .addBox(-6.95F,-7.75F,3.05F,13.9F,15.6F,2.35F)
                .addBox(-6.65F,5.6F,2.75F,3.2F,3.0F,2.7F)
                .addBox(3.45F,5.6F,2.75F,3.2F,3.0F,2.7F),PartPose.ZERO);
        head.addOrReplaceChild("head_base",CubeListBuilder.create().texOffs(0,0)
                .addBox(-6.5F,-8.25F,-4.28F,13.0F,9.55F,8.55F),PartPose.ZERO);
        head.addOrReplaceChild("hair_cap",CubeListBuilder.create().texOffs(0,0)
                .addBox(-6.95F,-9.05F,-4.18F,13.9F,3.0F,8.45F)
                .addBox(-5.55F,-9.35F,-3.55F,11.1F,.72F,6.8F),PartPose.ZERO);
        // Fringe is kept above the eyes; the lower tips stop before the eye line.
        head.addOrReplaceChild("bangs",CubeListBuilder.create().texOffs(0,0)
                .addBox(-5.65F,-6.55F,-4.55F,11.3F,1.62F,1.05F)
                .addBox(-3.75F,-5.18F,-4.58F,2.0F,.42F,.72F)
                .addBox(-1.05F,-5.32F,-4.60F,2.1F,.54F,.74F)
                .addBox(1.75F,-5.12F,-4.56F,1.9F,.42F,.70F),PartPose.ZERO);
        head.addOrReplaceChild("left_lock",CubeListBuilder.create().texOffs(0,0)
                .addBox(-7.0F,-6.65F,-2.95F,2.15F,12.7F,4.25F)
                .addBox(-6.9F,5.45F,-2.35F,1.85F,2.15F,3.55F),PartPose.ZERO);
        head.addOrReplaceChild("right_lock",CubeListBuilder.create().texOffs(0,0)
                .addBox(4.85F,-6.65F,-2.95F,2.15F,12.7F,4.25F)
                .addBox(5.05F,5.45F,-2.35F,1.85F,2.15F,3.55F),PartPose.ZERO);
        head.addOrReplaceChild("left_tip",CubeListBuilder.create().texOffs(0,0)
                .addBox(-6.85F,6.0F,-2.15F,1.95F,2.3F,3.55F),PartPose.ZERO);
        head.addOrReplaceChild("right_tip",CubeListBuilder.create().texOffs(0,0)
                .addBox(4.9F,6.0F,-2.15F,1.95F,2.3F,3.55F),PartPose.ZERO);

        // Large, bright eyes project in front of the face and are rendered after the fringe.
        head.addOrReplaceChild("eye_outlines",CubeListBuilder.create().texOffs(0,0)
                .addBox(-4.45F,-4.85F,-4.57F,3.20F,3.05F,.24F)
                .addBox(1.25F,-4.85F,-4.57F,3.20F,3.05F,.24F),PartPose.ZERO);
        head.addOrReplaceChild("eye_sclera",CubeListBuilder.create().texOffs(0,0)
                .addBox(-4.18F,-4.62F,-4.70F,2.72F,2.62F,.18F)
                .addBox(1.46F,-4.62F,-4.70F,2.72F,2.62F,.18F),PartPose.ZERO);
        head.addOrReplaceChild("eye_iris",CubeListBuilder.create().texOffs(0,0)
                .addBox(-3.82F,-4.38F,-4.81F,2.02F,2.42F,.18F)
                .addBox(1.80F,-4.38F,-4.81F,2.02F,2.42F,.18F),PartPose.ZERO);
        head.addOrReplaceChild("eye_pupils",CubeListBuilder.create().texOffs(0,0)
                .addBox(-3.27F,-4.05F,-4.91F,1.02F,1.72F,.14F)
                .addBox(2.35F,-4.05F,-4.91F,1.02F,1.72F,.14F),PartPose.ZERO);
        head.addOrReplaceChild("eye_glints",CubeListBuilder.create().texOffs(0,0)
                .addBox(-3.15F,-3.88F,-5.00F,.48F,.58F,.10F)
                .addBox(2.47F,-3.88F,-5.00F,.48F,.58F,.10F)
                .addBox(-2.42F,-3.18F,-4.99F,.22F,.24F,.08F)
                .addBox(3.20F,-3.18F,-4.99F,.22F,.24F,.08F),PartPose.ZERO);
        head.addOrReplaceChild("eyes_closed",CubeListBuilder.create().texOffs(0,0)
                .addBox(-4.32F,-3.45F,-4.86F,2.72F,.28F,.22F)
                .addBox(1.60F,-3.45F,-4.86F,2.72F,.28F,.22F),PartPose.ZERO);
        head.addOrReplaceChild("cheeks",CubeListBuilder.create().texOffs(0,0)
                .addBox(-5.18F,-1.75F,-4.60F,1.45F,.60F,.18F)
                .addBox(3.73F,-1.75F,-4.60F,1.45F,.60F,.18F),PartPose.ZERO);
        head.addOrReplaceChild("nose",CubeListBuilder.create().texOffs(0,0)
                .addBox(-.18F,-2.05F,-4.78F,.36F,.24F,.16F),PartPose.ZERO);
        head.addOrReplaceChild("mouth_small",CubeListBuilder.create().texOffs(0,0)
                .addBox(-.34F,-1.00F,-4.73F,.68F,.26F,.16F),PartPose.ZERO);
        head.addOrReplaceChild("mouth_smile",CubeListBuilder.create().texOffs(0,0)
                .addBox(-.52F,-1.06F,-4.75F,1.04F,.28F,.16F)
                .addBox(-.34F,-1.30F,-4.75F,.68F,.16F,.16F),PartPose.ZERO);
        head.addOrReplaceChild("flowers",CubeListBuilder.create().texOffs(0,0)
                .addBox(-5.55F,-5.10F,-5.66F,.52F,.36F,.20F)
                .addBox(-5.32F,-5.36F,-5.66F,.36F,.52F,.20F)
                .addBox(-5.47F,-5.30F,-5.72F,.36F,.36F,.22F)
                .addBox(5.03F,-5.10F,-5.66F,.52F,.36F,.20F)
                .addBox(5.22F,-5.36F,-5.66F,.36F,.52F,.20F)
                .addBox(5.16F,-5.30F,-5.72F,.36F,.36F,.22F),PartPose.ZERO);
        return LayerDefinition.create(mesh,128,128);
    }

    public void animate(float age, boolean blink, boolean smile) {
        root.y=.06F+(float)Math.sin(age*.075F)*.045F;
        head.xRot=(float)Math.sin(age*.023F)*.045F;
        head.yRot=(float)Math.sin(age*.018F)*.055F;
        head.zRot=(float)Math.sin(age*.031F)*.024F;
        leftArm.xRot=.12F+(float)Math.sin(age*.075F)*.048F;
        rightArm.xRot=.12F-(float)Math.sin(age*.075F)*.048F;
        leftLock.zRot=(float)Math.sin(age*.05F)*.038F;
        rightLock.zRot=-(float)Math.sin(age*.05F)*.038F;
        hairWave=(float)Math.sin(age*.043F)*.045F + (float)Math.sin(age*.017F)*.018F;
        eyeOutlines.visible=!blink; eyeSclera.visible=!blink; eyeIris.visible=!blink;
        eyePupils.visible=!blink; eyeGlints.visible=!blink; eyesClosed.visible=blink;
        mouthSmall.visible=!smile; mouthSmile.visible=smile;
    }
}
