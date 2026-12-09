package com.ygocraft.mod.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.ygocraft.core.millennium.Millennium;
import com.ygocraft.mod.client.millennium.ClientMillennium;
import com.ygocraft.mod.item.YgoItems;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * Objets du Millénium équipés et affichés : ils flottent en cercle derrière le dos du joueur (comme des orbes),
 * tournent lentement et ondulent, toujours lumineux. Liste des objets affichés envoyée par le serveur.
 */
public final class MillenniumOrbitLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    /** Repère de la couche : y vers le bas, l'arrière du joueur vers +z (unités = blocs). */
    private static final float CENTER_Y = 0.30f, BEHIND = 0.62f, RADIUS = 0.56f, SCALE = 0.36f;
    private static final int FULL_BRIGHT = 0xF000F0;

    private final ItemStackRenderState[] states = new ItemStackRenderState[Millennium.COUNT];
    private final ItemStack[] stacks = new ItemStack[Millennium.COUNT];

    public MillenniumOrbitLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
        for (int i = 0; i < states.length; i++) states[i] = new ItemStackRenderState();
    }

    public static void init() {
        LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof AvatarRenderer<?> avatar) helper.register(new MillenniumOrbitLayer(avatar));
        });
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        if (state.isInvisible) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Entity entity = mc.level.getEntity(state.id);
        if (entity == null) return;
        int shown = ClientMillennium.shownFor(entity.getUUID());
        if (shown == 0) return;
        int count = Integer.bitCount(shown);
        float t = state.ageInTicks;
        float spin = t * 0.012f;                                   // un tour en ~26 s
        int k = 0;
        for (Millennium.Item item : Millennium.Item.values()) {
            if ((shown & item.bit()) == 0) continue;
            int i = item.ordinal();
            if (stacks[i] == null) stacks[i] = new ItemStack(YgoItems.MILLENNIUM[i]);
            mc.getItemModelResolver().updateForTopItem(states[i], stacks[i], ItemDisplayContext.NONE, mc.level, null, 0);
            if (states[i].isEmpty()) { k++; continue; }
            double a = spin + 2 * Math.PI * k / count - Math.PI / 2;
            float x = (float) (Math.cos(a) * RADIUS);
            float y = CENTER_Y - (float) (Math.sin(a) * RADIUS) + (float) Math.sin(t * 0.08f + k * 1.3f) * 0.035f;
            pose.pushPose();
            pose.translate(x, y, BEHIND + (float) Math.sin(t * 0.05f + k) * 0.02f);
            pose.rotate(Axis.ZP, (float) Math.PI);          // modèle : haut vers le haut, face avant vers l'arrière
            pose.rotate(Axis.YP, (float) Math.sin(t * 0.03f + k * 0.9f) * 0.35f);   // léger balancement
            pose.scale(SCALE, SCALE, SCALE);
            states[i].submit(pose, collector, FULL_BRIGHT, OverlayTexture.NO_OVERLAY, state.outlineColor);
            pose.popPose();
            k++;
        }
    }
}
