package com.ygocraft.mod.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.ygocraft.core.protocol.Message;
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
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;

/**
 * Le Duel Disk porté à l'avant-bras gauche des joueurs qui en ont un dans leur inventaire (liste envoyée par le
 * serveur, voir {@code DiskWearTracker}), avec sa couleur. Rien n'est dessiné si le joueur tient déjà un Duel Disk
 * en main (le rendu « en main » s'en charge).
 */
public final class DuelDiskArmLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static volatile Map<String, Integer> wearers = Map.of();
    private static final Map<Integer, ItemStack> stacks = new HashMap<>();
    private final ItemStackRenderState itemState = new ItemStackRenderState();

    /**
     * Repère du modèle d'objet → repère du bras : la lame (x du modèle) sort vers l'extérieur du bras, le dessus du
     * plateau (y, emplacements de cartes) regarde vers l'avant, la longueur du bracelet (z) suit l'avant-bras.
     */
    // modèle → bras (repère du bras : Y le long du bras, +X vers l'extérieur du bras gauche, -Z vers l'avant, vérifié sur
    // les captures en jeu) : l'anneau et le boîtier sur le bras, la lame (X du modèle) le long de l'avant-bras, qui part
    // vers l'extérieur (Z du modèle → +X), ses zones de cartes (Y du modèle) tournées vers l'avant
    private static final Matrix4f ARM_FRAME = new Matrix4f(
            0, -1, 0, 0,
            0, 0, -1, 0,
            1, 0, 0, 0,
            0, 0, 0, 1);

    public DuelDiskArmLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) { super(parent); }

    public static void init() {
        LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof AvatarRenderer<?> avatar) helper.register(new DuelDiskArmLayer(avatar));
        });
    }

    public static void update(Message.DiskWearers msg) {
        Map<String, Integer> m = new HashMap<>();
        for (Message.DiskWearer w : msg.wearers()) m.put(w.playerUuid(), w.rgb());
        wearers = Map.copyOf(m);
    }

    /** Ce joueur porte-t-il un Duel Disk (d'après la dernière liste du serveur) ? */
    public static boolean isWearing(java.util.UUID player) { return wearers.containsKey(player.toString()); }

    /** Pour les tests : nombre de porteurs connus du client. */
    public static int knownWearers() { return wearers.size(); }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        if (state.isInvisible) return;
        // tenu en main, il reste dessiné ici : la main ne le dessine pas (modèle vide en main, items/duel_disk.json)
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Entity entity = mc.level.getEntity(state.id);
        if (entity == null) return;
        Integer rgb = wearers.get(entity.getUUID().toString());
        if (rgb == null) return;
        ItemStack stack = stacks.computeIfAbsent(rgb, c -> {
            ItemStack s = new ItemStack(YgoItems.DUEL_DISK);
            s.set(DataComponents.DYED_COLOR, new DyedItemColor(c));
            return s;
        });
        mc.getItemModelResolver().updateForTopItem(itemState, stack, ItemDisplayContext.NONE, mc.level, null, 0);
        if (itemState.isEmpty()) return;
        pose.pushPose();
        getParentModel().translateToHand(state, HumanoidArm.LEFT, pose);
        onForearm(pose, collector, light, itemState, state.outlineColor);
        pose.popPose();
    }

    /** Pose le Duel Disk sur l'avant-bras gauche ({@code pose} déjà placé sur la main). */
    static void onForearm(PoseStack pose, SubmitNodeCollector collector, int light, ItemStackRenderState disk, int outline) {
        pose.translate(0.0625f, 0.5f, 0.0f);               // milieu de l'avant-bras (centre du bras gauche)
        pose.mulPose(ARM_FRAME);
        pose.scale(1.0f, 1.0f, 1.0f);
        disk.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, outline);
    }

}
