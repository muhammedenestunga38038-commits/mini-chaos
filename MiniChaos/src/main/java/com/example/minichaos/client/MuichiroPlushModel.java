package com.example.minichaos.client;

import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.resources.ResourceLocation;

/** Clean seated chibi silhouette built from independent, softly layered model parts. */
public final class MuichiroPlushModel {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(new ResourceLocation("mini_chaos", "muichiro_plush"), "main");
    public final ModelPart root, torso, lap, leftLeg, rightLeg, leftArm, rightArm, head, headBase;
    public final ModelPart hairBack, hairCap, bangs, leftLock, rightLock, leftTip, rightTip;
    public final ModelPart eyeOutlines, eyeSclera, eyeIris, eyePupils, eyeGlints, eyesClosed, cheeks, nose, mouthSmall, mouthSmile, flowers, collar, buttons, bow, chestMark, hands;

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
        root.addOrReplaceChild("left_leg",CubeListBuilder.create().texOffs(0,0)
                .addBox(-5.2F,-3.1F,-4.4F,4.8F,3.2F,6.3F),PartPose.ZERO);
        root.addOrReplaceChild("right_leg",CubeListBuilder.create().texOffs(0,0)
                .addBox(.4F,-3.1F,-4.4F,4.8F,3.2F,6.3F),PartPose.ZERO);
        root.addOrReplaceChild("lap",CubeListBuilder.create().texOffs(0,0)
                .addBox(-4.7F,-4.1F,-2.4F,9.4F,2.5F,4.6F),PartPose.ZERO);
        root.addOrReplaceChild("torso",CubeListBuilder.create().texOffs(0,0)
                .addBox(-4.1F,-9.0F,-2.3F,8.2F,7.0F,5.2F),PartPose.ZERO);
        root.addOrReplaceChild("left_arm",CubeListBuilder.create().texOffs(0,0)
                .addBox(-1.1F,-.5F,-1.2F,3.0F,5.2F,3.0F),PartPose.offsetAndRotation(-3.6F,-8.0F,-1.9F,0.12F,0.02F,-.38F));
        root.addOrReplaceChild("right_arm",CubeListBuilder.create().texOffs(0,0)
                .addBox(-1.9F,-.5F,-1.2F,3.0F,5.2F,3.0F),PartPose.offsetAndRotation(3.6F,-8.0F,-1.9F,0.12F,-.02F,.38F));
        root.addOrReplaceChild("collar",CubeListBuilder.create().texOffs(0,0)
                .addBox(-2.5F,-8.9F,-2.75F,5.0F,1.15F,.65F),PartPose.ZERO);
        root.addOrReplaceChild("buttons",CubeListBuilder.create().texOffs(0,0)
                .addBox(-.22F,-7.1F,-2.66F,.44F,.44F,.18F)
                .addBox(-.22F,-5.8F,-2.66F,.44F,.44F,.18F)
                .addBox(-.22F,-4.5F,-2.66F,.44F,.44F,.18F),PartPose.ZERO);
        root.addOrReplaceChild("bow",CubeListBuilder.create().texOffs(0,0)
                .addBox(-1.8F,-3.25F,-2.75F,1.45F,.62F,.32F)
                .addBox(.35F,-3.25F,-2.75F,1.45F,.62F,.32F)
                .addBox(-.32F,-3.34F,-2.82F,.64F,.78F,.42F),PartPose.ZERO);
        root.addOrReplaceChild("chest_mark",CubeListBuilder.create().texOffs(0,0)
                .addBox(1.25F,-5.4F,-2.67F,.42F,.95F,.12F)
                .addBox(1.68F,-5.05F,-2.67F,.38F,.18F,.12F)
                .addBox(1.68F,-4.72F,-2.67F,.38F,.18F,.12F),PartPose.ZERO);
        root.addOrReplaceChild("hands",CubeListBuilder.create().texOffs(0,0)
                .addBox(-1.00F,-6.15F,-3.08F,1.02F,1.18F,1.10F)
                .addBox(-.02F,-6.15F,-3.08F,1.02F,1.18F,1.10F)
                .addBox(-.20F,-5.80F,-3.18F,.40F,.55F,.95F),PartPose.ZERO);

        PartDefinition head=root.addOrReplaceChild("head",CubeListBuilder.create(),PartPose.offset(0,-8.0F,0));
        head.addOrReplaceChild("head_base",CubeListBuilder.create().texOffs(0,0)
                .addBox(-5.5F,-8.0F,-3.9F,11.0F,8.2F,7.8F),PartPose.ZERO);
        head.addOrReplaceChild("hair_back",CubeListBuilder.create().texOffs(0,0)
                .addBox(-5.9F,-7.7F,2.6F,11.8F,15.4F,2.5F),PartPose.ZERO);
        head.addOrReplaceChild("hair_cap",CubeListBuilder.create().texOffs(0,0)
                .addBox(-5.9F,-8.55F,-3.9F,11.8F,2.8F,8.0F),PartPose.ZERO);
        head.addOrReplaceChild("bangs",CubeListBuilder.create().texOffs(0,0)
                .addBox(-4.9F,-6.35F,-4.35F,9.8F,2.55F,1.25F)
                .addBox(-3.2F,-4.45F,-4.42F,2.0F,1.55F,.82F)
                .addBox(-.9F,-4.55F,-4.45F,2.1F,1.75F,.86F)
                .addBox(1.55F,-4.35F,-4.40F,1.8F,1.45F,.8F),PartPose.ZERO);
        head.addOrReplaceChild("left_lock",CubeListBuilder.create().texOffs(0,0)
                .addBox(-6.35F,-6.9F,-2.55F,2.15F,12.6F,4.2F)
                .addBox(-5.95F,5.7F,-1.75F,1.6F,1.8F,3.3F),PartPose.ZERO);
        head.addOrReplaceChild("right_lock",CubeListBuilder.create().texOffs(0,0)
                .addBox(4.2F,-6.9F,-2.55F,2.15F,12.6F,4.2F)
                .addBox(4.35F,5.7F,-1.75F,1.6F,1.8F,3.3F),PartPose.ZERO);
        head.addOrReplaceChild("left_tip",CubeListBuilder.create().texOffs(0,0)
                .addBox(-6.25F,6.0F,-1.8F,1.85F,2.0F,3.45F),PartPose.ZERO);
        head.addOrReplaceChild("right_tip",CubeListBuilder.create().texOffs(0,0)
                .addBox(4.4F,6.0F,-1.8F,1.85F,2.0F,3.45F),PartPose.ZERO);

        head.addOrReplaceChild("eye_outlines",CubeListBuilder.create().texOffs(0,0)
                .addBox(-3.95F,-4.75F,-4.16F,2.55F,3.15F,.26F)
                .addBox(1.4F,-4.75F,-4.16F,2.55F,3.15F,.26F),PartPose.ZERO);
        head.addOrReplaceChild("eye_sclera",CubeListBuilder.create().texOffs(0,0)
                .addBox(-3.72F,-4.52F,-4.29F,2.08F,2.70F,.16F)
                .addBox(1.64F,-4.52F,-4.29F,2.08F,2.70F,.16F),PartPose.ZERO);
        head.addOrReplaceChild("eye_iris",CubeListBuilder.create().texOffs(0,0)
                .addBox(-3.45F,-4.25F,-4.34F,1.68F,2.45F,.20F)
                .addBox(1.9F,-4.25F,-4.34F,1.68F,2.45F,.20F),PartPose.ZERO);
        head.addOrReplaceChild("eye_pupils",CubeListBuilder.create().texOffs(0,0)
                .addBox(-3.02F,-3.8F,-4.47F,.9F,1.55F,.14F)
                .addBox(2.33F,-3.8F,-4.47F,.9F,1.55F,.14F),PartPose.ZERO);
        head.addOrReplaceChild("eye_glints",CubeListBuilder.create().texOffs(0,0)
                .addBox(-2.88F,-3.65F,-4.58F,.42F,.52F,.10F)
                .addBox(2.47F,-3.65F,-4.58F,.42F,.52F,.10F),PartPose.ZERO);
        head.addOrReplaceChild("eyes_closed",CubeListBuilder.create().texOffs(0,0)
                .addBox(-3.95F,-3.20F,-4.38F,2.5F,.22F,.18F)
                .addBox(1.45F,-3.20F,-4.38F,2.5F,.22F,.18F),PartPose.ZERO);
        head.addOrReplaceChild("cheeks",CubeListBuilder.create().texOffs(0,0)
                .addBox(-4.55F,-2.15F,-4.17F,1.35F,.52F,.14F)
                .addBox(3.20F,-2.15F,-4.17F,1.35F,.52F,.14F),PartPose.ZERO);
        head.addOrReplaceChild("nose",CubeListBuilder.create().texOffs(0,0)
                .addBox(-.16F,-2.25F,-4.31F,.32F,.22F,.12F),PartPose.ZERO);
        head.addOrReplaceChild("mouth_small",CubeListBuilder.create().texOffs(0,0)
                .addBox(-.28F,-1.45F,-4.22F,.56F,.22F,.13F),PartPose.ZERO);
        head.addOrReplaceChild("mouth_smile",CubeListBuilder.create().texOffs(0,0)
                .addBox(-.48F,-1.55F,-4.22F,.96F,.26F,.13F)
                .addBox(-.32F,-1.78F,-4.22F,.64F,.14F,.13F),PartPose.ZERO);
        head.addOrReplaceChild("flowers",CubeListBuilder.create().texOffs(0,0)
                // Two small petal-shaped crosses with a raised centre, readable at Minecraft scale.
                .addBox(-4.88F,-5.17F,-4.27F,.48F,.34F,.18F)
                .addBox(-4.65F,-5.42F,-4.27F,.34F,.48F,.18F)
                .addBox(-4.82F,-5.38F,-4.27F,.34F,.34F,.20F)
                .addBox(4.24F,-5.17F,-4.27F,.48F,.34F,.18F)
                .addBox(4.45F,-5.42F,-4.27F,.34F,.48F,.18F)
                .addBox(4.40F,-5.38F,-4.27F,.34F,.34F,.20F),PartPose.ZERO);
        return LayerDefinition.create(mesh,16,16);
    }

    public void animate(float age, boolean blink, boolean smile) {
        root.y=.10F+(float)Math.sin(age*.075F)*.075F;
        head.xRot=(float)Math.sin(age*.023F)*.035F;
        head.yRot=(float)Math.sin(age*.018F)*.045F;
        head.zRot=(float)Math.sin(age*.031F)*.018F;
        leftArm.xRot=.12F+(float)Math.sin(age*.075F)*.035F;
        rightArm.xRot=.12F-(float)Math.sin(age*.075F)*.035F;
        leftLock.zRot=(float)Math.sin(age*.05F)*.018F;
        rightLock.zRot=-(float)Math.sin(age*.05F)*.018F;
        eyeOutlines.visible=!blink; eyeSclera.visible=!blink; eyeIris.visible=!blink; eyePupils.visible=!blink; eyeGlints.visible=!blink; eyesClosed.visible=blink;
        mouthSmall.visible=!smile; mouthSmile.visible=smile;
    }
}
