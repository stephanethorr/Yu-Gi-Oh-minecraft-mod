package com.ygocraft.mod.duel;

import com.ygocraft.core.protocol.Message;
import com.ygocraft.mod.config.ServerConfigLoader;
import com.ygocraft.mod.item.YgoItems;
import com.ygocraft.mod.trade.TradeManager;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

/**
 * Défis lancés avec la touche « Défier » (R par défaut) en visant un joueur : duel ou échange. Les deux joueurs doivent
 * avoir un Duel Disk dans leur inventaire et être à portée ; la cible reçoit un écran de proposition (pas un message de
 * chat). Les retours pour celui qui défie s'affichent au-dessus de la barre d'objets.
 */
public final class ChallengeService {
    private ChallengeService() {}

    public static void onRequest(ServerPlayer from, Message.ChallengeRequest req) {
        ServerPlayer to;
        try {
            to = from.level().getServer().getPlayerList().getPlayer(UUID.fromString(req.targetUuid()));
        } catch (IllegalArgumentException e) {
            to = null;
        }
        if (req.kind() == Message.ChallengeKind.TAG_DUEL) return;                // 2v2 : via la liste du Duel Disk
        if (to == null || req.kind() == null) { feedback(from, Component.translatable("ygocraft.challenge.error.gone")); return; }
        if (!hasDisk(from)) { feedback(from, Component.translatable("ygocraft.challenge.error.no_disk")); return; }
        if (!hasDisk(to)) { feedback(from, Component.translatable("ygocraft.challenge.error.target_no_disk", to.getName())); return; }
        // un duel en cours : ni proposition envoyée, ni proposition reçue (duel comme échange)
        if (DuelManager.get().isBusy(from.getUUID())) { feedback(from, Component.translatable("ygocraft.challenge.error.you_in_duel")); return; }
        if (DuelManager.get().isBusy(to.getUUID())) { feedback(from, Component.translatable("ygocraft.challenge.error.target_in_duel", to.getName())); return; }
        String key;
        if (req.kind() == Message.ChallengeKind.DUEL) {
            key = DuelManager.get().challengeWithDisk(from, to, true);
        } else {
            int range = ServerConfigLoader.get().duel().duelDiskMaxRange();
            if (from.level() != to.level() || from.distanceTo(to) > range) {
                feedback(from, Component.translatable("ygocraft.disk.error.too_far", to.getName(), range));
                return;
            }
            key = TradeManager.get().invite(from, to, true);
        }
        if (key != null) feedback(from, Component.translatable(key, to.getName()));
    }

    public static void onAnswer(ServerPlayer player, Message.ChallengeAnswer ans) {
        if (ans.kind() == null) return;
        if (ans.kind() == Message.ChallengeKind.TAG_DUEL) { DiskLobbyManager.onAnswer(player, ans.accept()); return; }
        boolean duel = ans.kind() == Message.ChallengeKind.DUEL;
        if (ans.accept()) {
            String key = duel ? DuelManager.get().accept(player) : TradeManager.get().accept(player);
            if (key != null) feedback(player, Component.translatable(key));
            return;
        }
        UUID fromId = duel ? DuelManager.get().decline(player) : TradeManager.get().decline(player);
        ServerPlayer from = fromId == null ? null : player.level().getServer().getPlayerList().getPlayer(fromId);
        if (from != null) feedback(from, Component.translatable(duel ? "ygocraft.challenge.refused_duel" : "ygocraft.challenge.refused_trade",
                player.getName()));
    }

    /** Un Duel Disk (de n'importe quelle couleur) quelque part dans l'inventaire. */
    public static boolean hasDisk(ServerPlayer p) {
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).getItem() == YgoItems.DUEL_DISK) return true;
        return false;
    }

    private static void feedback(ServerPlayer p, Component c) { p.sendSystemMessage(c, true); }
}
