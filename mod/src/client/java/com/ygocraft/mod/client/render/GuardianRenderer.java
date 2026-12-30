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
 * Le Gardien : un colosse encapuchonné (collier d'or, tunique noire, cape), agrandi par son attribut d'échelle. Texture de {@code tools/GuardianArt}.
 */
public final class GuardianRenderer extends MobRenderer<ShadowGuardianEntity, LivingEntityRenderState, GuardianRenderer.Model> {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("ygocraft", "textures/entity/shadow_guardian.png");
    private static final ModelLayerLocation LAYER =
            new ModelLayerLocation(Identifier.fromNamespaceAndPath("ygocraft", "shadow_guardian"), "main");

    public GuardianRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new Model(ctx.bakeLayer(LAYER)), 1.6f);
    }

    @Override public LivingEntityRenderState createRenderState() { return new LivingEntityRenderState(); }

    @Override public Identifier getTextureLocation(LivingEntityRenderState state) { return TEXTURE; }

    /**
     * Colosse aux proportions voulues démesurées : pectoraux et épaules énormes, bras et poings massifs, taille
     * resserrée, cuisses épaisses, tête de taille normale. Unités de modèle ; le sol est à y = 24.
     */
    public static final class Model extends EntityModel<LivingEntityRenderState> {
        private final ModelPart body, head, rightArm, leftArm, rightLeg, leftLeg, cape;

        Model(ModelPart root) {
            super(root);
            body = root.getChild("body");
            head = body.getChild("head");
            rightArm = body.getChild("right_arm");
            leftArm = body.getChild("left_arm");
            cape = body.getChild("cape");
            rightLeg = root.getChild("right_leg");
            leftLeg = root.getChild("left_leg");
        }

        static LayerDefinition layer() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition root = mesh.getRoot();
            PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
                    .texOffs(0, 0).addBox(-11, -12, -5.5f, 22, 11, 11)          // buste
                    .texOffs(176, 24).addBox(-10.5f, -11, -7.2f, 10, 7, 2)      // pectoraux
                    .texOffs(176, 24).addBox(0.5f, -11, -7.2f, 10, 7, 2)
                    .texOffs(0, 24).addBox(-8, -15, -4, 16, 3, 9)               // trapèzes
                    .texOffs(66, 0).addBox(-13, -13.5f, -6, 26, 5, 13)          // pèlerine
                    .texOffs(50, 24).addBox(-6.5f, -1, -4, 13, 8, 8)            // taille
                    .texOffs(92, 24).addBox(-7, 4, -4.5f, 14, 2, 9)             // ceinture
                    .texOffs(138, 24).addBox(-9, -12.5f, -8.3f, 18, 14, 1)      // collier
                    .texOffs(0, 75).addBox(-9.5f, 5.5f, -5, 19, 9, 10)         // jupe de la tunique, presque aux genoux
                    .texOffs(144, 44).addBox(-5, 6, -6.1f, 10, 17, 1)           // tablier devant
                    .texOffs(144, 44).addBox(-5, 6, 5.1f, 10, 17, 1), PartPose.ZERO);
            body.addOrReplaceChild("head", CubeListBuilder.create()
                    .texOffs(224, 0).addBox(-4, -8, -4, 8, 8, 8)
                    .texOffs(184, 0).addBox(-5, -10, -4.7f, 10, 10, 10)        // capuche
                    .texOffs(66, 0).addBox(-3.5f, -11.5f, -2, 7, 2, 8)           // sa pointe, retombant en arrière
                    .texOffs(66, 0).addBox(-2, -12.5f, 2, 4, 2, 6), PartPose.offset(0, -13, -2.5f));
            for (int side : new int[]{-1, 1}) {
                String name = side < 0 ? "right" : "left";
                body.addOrReplaceChild(name + "_arm", CubeListBuilder.create()
                        .texOffs(144, 0).addBox(-5, -4, -5, 10, 10, 10)         // épaule et manche
                        .texOffs(0, 44).addBox(-5.5f, 5, -5.5f, 11, 4, 11)      // revers
                        .texOffs(200, 24).addBox(-4, 9, -4, 8, 10, 8)           // avant-bras
                        .texOffs(44, 44).addBox(-4.5f, 19, -4.5f, 9, 8, 9),     // poing
                        PartPose.offset(side * 15, -8, 0));
                root.addOrReplaceChild(name + "_leg", CubeListBuilder.create()
                        .texOffs(80, 44).addBox(-4.5f, 0, -4.5f, 9, 10, 9)
                        .texOffs(116, 44).addBox(-3.5f, 9, -3.5f, 7, 9, 7), PartPose.offset(side * 5.2f, 6, 0));
            }
            body.addOrReplaceChild("cape", CubeListBuilder.create()
                    .texOffs(166, 44).addBox(-12, 0, 0, 24, 30, 1), PartPose.offset(0, -12, 7.2f));
            return LayerDefinition.create(mesh, 256, 128);
        }

        @Override
        public void setupAnim(LivingEntityRenderState state) {
            super.setupAnim(state);                                             // il ne marche jamais : il respire
            float breath = (float) Math.sin(state.ageInTicks * 0.05f);
            head.yRot = state.yRot * (float) Math.PI / 180;
            head.xRot = state.xRot * (float) Math.PI / 180;
            body.y += breath * 0.35f;
            rightArm.zRot = 0.17f + breath * 0.02f;                             // bras écartés par la carrure
            leftArm.zRot = -rightArm.zRot;
            rightArm.xRot = leftArm.xRot = -0.12f;
            rightLeg.xScale = rightLeg.zScale = leftLeg.xScale = leftLeg.zScale = 0.8f;    // jambes affinées
            cape.xRot = 0.1f + (float) Math.sin(state.ageInTicks * 0.04f) * 0.04f;
        }
    }

    public static void init() {
        ModelLayerRegistry.registerModelLayer(LAYER, Model::layer);
        EntityRendererRegistry.register(YgoEntities.SHADOW_GUARDIAN, GuardianRenderer::new);
    }
}
