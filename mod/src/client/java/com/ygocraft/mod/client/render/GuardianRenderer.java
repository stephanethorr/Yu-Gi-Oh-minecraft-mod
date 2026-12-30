package com.ygocraft.mod.client.render;

import com.ygocraft.mod.entity.ShadowGuardianEntity;
import com.ygocraft.mod.entity.YgoEntities;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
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
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;

/**
 * Le Gardien : un géant encapuchonné (épaulières, collier d'or, longue tunique, cape), agrandi par son attribut
 * d'échelle. Texture de {@code tools/GuardianArt}.
 */
public final class GuardianRenderer extends MobRenderer<ShadowGuardianEntity, LivingEntityRenderState, GuardianRenderer.Model> {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("ygocraft", "textures/entity/shadow_guardian.png");
    private static final ModelLayerLocation LAYER =
            new ModelLayerLocation(Identifier.fromNamespaceAndPath("ygocraft", "shadow_guardian"), "main");

    public GuardianRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new Model(ctx.bakeLayer(LAYER)), 0.9f);
    }

    @Override public LivingEntityRenderState createRenderState() { return new LivingEntityRenderState(); }

    @Override public Identifier getTextureLocation(LivingEntityRenderState state) { return TEXTURE; }

    public static final class Model extends EntityModel<LivingEntityRenderState> {
        private final ModelPart head, rightArm, leftArm, rightLeg, leftLeg, cape;

        Model(ModelPart root) {
            super(root);
            head = root.getChild("head");
            rightArm = root.getChild("right_arm");
            leftArm = root.getChild("left_arm");
            rightLeg = root.getChild("right_leg");
            leftLeg = root.getChild("left_leg");
            cape = root.getChild("cape");
        }

        static LayerDefinition layer() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition root = mesh.getRoot();
            root.addOrReplaceChild("head", CubeListBuilder.create()
                    .texOffs(0, 0).addBox(-4, -8, -4, 8, 8, 8)
                    .texOffs(32, 0).addBox(-5, -10, -4.6f, 10, 10, 10), PartPose.offset(0, -2, 0));
            root.addOrReplaceChild("body", CubeListBuilder.create()
                    .texOffs(0, 20).addBox(-5, -2, -2.5f, 10, 14, 5)
                    .texOffs(34, 20).addBox(-6, -2.5f, -3.5f, 12, 3, 7)        // collier
                    .texOffs(34, 31).addBox(-2, 0.5f, -3.6f, 4, 5, 1)          // pendentif
                    .texOffs(40, 40).addBox(-5.5f, 10, -3, 11, 13, 6), PartPose.ZERO);
            for (int side : new int[]{-1, 1}) {
                String name = side < 0 ? "right" : "left";
                root.addOrReplaceChild(name + "_arm", CubeListBuilder.create()
                        .texOffs(0, 40).addBox(-2, -2, -2, 4, 16, 4)
                        .texOffs(72, 0).addBox(-3, -3.5f, -3.5f, 6, 4, 7), PartPose.offset(side * 7, 0.5f, 0));
                root.addOrReplaceChild(name + "_leg", CubeListBuilder.create()
                        .texOffs(20, 40).addBox(-2, 0, -2, 4, 12, 4), PartPose.offset(side * 2.2f, 12, 0));
            }
            root.addOrReplaceChild("cape", CubeListBuilder.create()
                    .texOffs(76, 20).addBox(-6, 0, 0, 12, 24, 1), PartPose.offset(0, -1.5f, 3.2f));
            return LayerDefinition.create(mesh, 128, 128);
        }

        @Override
        public void setupAnim(LivingEntityRenderState state) {
            super.setupAnim(state);
            float t = state.ageInTicks, walk = state.walkAnimationPos * 0.6f, speed = Math.min(state.walkAnimationSpeed, 1f);
            head.yRot = state.yRot * (float) Math.PI / 180;
            head.xRot = state.xRot * (float) Math.PI / 180;
            rightLeg.xRot = (float) Math.cos(walk) * speed;
            leftLeg.xRot = -rightLeg.xRot;
            rightArm.xRot = -rightLeg.xRot * 0.6f;
            leftArm.xRot = -0.55f + (float) Math.sin(t * 0.05f) * 0.05f;       // il présente son bras de duel
            rightArm.zRot = 0.07f + (float) Math.sin(t * 0.06f) * 0.03f;
            leftArm.zRot = -rightArm.zRot;
            cape.xRot = 0.1f + speed * 0.5f + (float) Math.sin(t * 0.04f) * 0.04f;
        }
    }

    public static void init() {
        ModelLayerRegistry.registerModelLayer(LAYER, Model::layer);
        EntityRendererRegistry.register(YgoEntities.SHADOW_GUARDIAN, GuardianRenderer::new);
    }
}
