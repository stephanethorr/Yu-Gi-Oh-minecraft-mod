package com.ygocraft.mod.client.render;

import com.ygocraft.mod.entity.YgoEntities;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;

/** Le spectre : capuche, tunique noire en lambeaux, sans jambes, mains pâles tendues (texture de {@code ShadowArt}). */
public final class WraithRenderer extends MobRenderer<com.ygocraft.mod.entity.WraithEntity, LivingEntityRenderState, WraithRenderer.Model> {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("ygocraft", "textures/entity/wraith.png");
    private static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath("ygocraft", "wraith"), "main");

    public WraithRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new Model(ctx.bakeLayer(LAYER)), 0.4f);
    }

    @Override public LivingEntityRenderState createRenderState() { return new LivingEntityRenderState(); }

    @Override public Identifier getTextureLocation(LivingEntityRenderState state) { return TEXTURE; }

    public static final class Model extends EntityModel<LivingEntityRenderState> {
        private final ModelPart body, head, rightArm, leftArm;

        Model(ModelPart root) {
            super(root);
            body = root.getChild("body");
            head = body.getChild("head");
            rightArm = body.getChild("right_arm");
            leftArm = body.getChild("left_arm");
        }

        static LayerDefinition layer() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition body = mesh.getRoot().addOrReplaceChild("body", CubeListBuilder.create()
                    .texOffs(16, 16).addBox(-4, 0, -2, 8, 12, 4)
                    .texOffs(0, 34).addBox(-5, 9, -3, 10, 12, 6), PartPose.offset(0, -1, 0));
            body.addOrReplaceChild("head", CubeListBuilder.create()
                    .texOffs(0, 0).addBox(-4, -8, -4, 8, 8, 8)
                    .texOffs(32, 0).addBox(-4, -8, -4, 8, 8, 8, new CubeDeformation(0.9f)), PartPose.ZERO);
            for (int side : new int[]{-1, 1}) {
                body.addOrReplaceChild(side < 0 ? "right_arm" : "left_arm", CubeListBuilder.create()
                        .texOffs(40, 16).addBox(-2, -1, -2, 4, 10, 4)          // manche
                        .texOffs(52, 34).addBox(-1, 9, -1, 2, 5, 2),           // main décharnée
                        PartPose.offset(side * 6, 1.5f, 0));
            }
            return LayerDefinition.create(mesh, 64, 64);
        }

        @Override
        public void setupAnim(LivingEntityRenderState state) {
            super.setupAnim(state);
            float t = state.ageInTicks;
            body.y += (float) Math.sin(t * 0.09f) * 1.5f;                       // il flotte
            body.xRot = 0.08f + Math.min(state.walkAnimationSpeed, 1f) * 0.25f;
            head.yRot = state.yRot * (float) Math.PI / 180;
            head.xRot = state.xRot * (float) Math.PI / 180;
            rightArm.xRot = -0.9f + (float) Math.sin(t * 0.07f) * 0.12f;
            leftArm.xRot = -0.9f - (float) Math.sin(t * 0.07f) * 0.12f;
            rightArm.zRot = 0.18f;
            leftArm.zRot = -0.18f;
        }
    }

    public static void init() {
        ModelLayerRegistry.registerModelLayer(LAYER, Model::layer);
        EntityRendererRegistry.register(YgoEntities.WRAITH, WraithRenderer::new);
    }
}
