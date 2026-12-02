package com.ygocraft.mod.collection;

import com.ygocraft.core.duel.DuelReadiness;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Liste des cartes interdites / limitées changée par le serveur alors qu'un joueur a déjà un deck actif : le joueur
 * est prévenu (à la connexion et au rechargement de la config) avec les cartes en cause, et aucun duel ne peut
 * partir avec ce deck tant qu'il n'est pas corrigé (la vérification {@link DuelReadiness} refuse déjà le duel).
 */
public final class BanlistNotice {
    private BanlistNotice() {}

    /** @return true si le joueur a été prévenu */
    public static boolean check(ServerPlayer player) {
        var r = com.ygocraft.mod.duel.DuelManager.get().readiness(player, false);
        var problems = DuelReadiness.banlistProblems(r);
        if (problems.isEmpty()) return false;
        player.sendSystemMessage(Component.translatable("ygocraft.banlist.changed", r.deck().name())
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        DeckService.describe(r.deck(), problems).forEach(player::sendSystemMessage);
        player.sendSystemMessage(Component.translatable("ygocraft.banlist.fix_hint").withStyle(ChatFormatting.YELLOW));
        return true;
    }
}
