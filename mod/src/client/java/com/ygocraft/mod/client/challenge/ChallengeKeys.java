package com.ygocraft.mod.client.challenge;

import com.mojang.blaze3d.platform.InputConstants;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.mod.client.render.DuelDiskArmLayer;
import com.ygocraft.mod.item.YgoItems;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;

/**
 * Touche « Défier » (R par défaut, modifiable dans Options → Contrôles → YGOCraft) : en visant un joueur, ouvre le
 * choix Duel / Échange ; sans viser personne, fait exactement comme le Duel Disk utilisé dans le vide (liste des
 * joueurs à portée, 1 vs 1 / 2 vs 2). Le serveur revérifie tout (Duel Disks, portée, disponibilité). Pendant un duel, la même
 * touche sert au « retour à la réalité » : elle ferme l'écran de duel (le duel continue) puis y ramène.
 */
public final class ChallengeKeys {
    private ChallengeKeys() {}

    public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("ygocraft", "main"));
    public static KeyMapping challenge;

    public static void init() {
        challenge = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.ygocraft.challenge", InputConstants.Type.KEYBOARD,
                InputConstants.KEY_R, CATEGORY));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (challenge.consumeClick()) onPress(mc);
        });
    }

    static void onPress(Minecraft mc) {
        if (mc.player == null || mc.gui.screen() != null) return;
        // pendant un duel : la touche ramène dans le duel (« retour à la réalité » dans l'autre sens) ;
        // aucun défi ne peut être lancé tant qu'un duel est en cours
        if (com.ygocraft.mod.client.screen.DuelAwayHud.duelActive()) {
            com.ygocraft.mod.client.screen.DuelAwayHud.resume(mc);
            return;
        }
        if (!(mc.crosshairPickEntity instanceof Player target) || target == mc.player) {
            // personne en vue : comme le clic droit dans le vide avec le Duel Disk (le serveur revérifie le Disk)
            if (!hasDisk(mc.player)) mc.player.sendOverlayMessage(Component.translatable("ygocraft.challenge.error.no_disk"));
            else send(new Message.DiskPlayersRequest());
            return;
        }
        if (!hasDisk(mc.player)) {
            mc.player.sendOverlayMessage(Component.translatable("ygocraft.challenge.error.no_disk"));
            return;
        }
        if (!DuelDiskArmLayer.isWearing(target.getUUID())) {
            mc.player.sendOverlayMessage(Component.translatable("ygocraft.challenge.error.target_no_disk", target.getName()));
            return;
        }
        mc.gui.setScreen(new ChallengeChoiceScreen(target.getName().getString(), target.getUUID().toString()));
    }

    static boolean hasDisk(Player p) {
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).getItem() == YgoItems.DUEL_DISK) return true;
        return false;
    }

    /** Pour les tests : comme un appui sur la touche en visant ce joueur. */
    public static void testChallenge(String targetName, String targetUuid) {
        Minecraft.getInstance().gui.setScreen(new ChallengeChoiceScreen(targetName, targetUuid));
    }

    static void send(Message.C2S m) { com.ygocraft.mod.client.network.YgoClientNetworking.send(m); }
}
