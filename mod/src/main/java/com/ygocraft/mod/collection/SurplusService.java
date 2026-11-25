package com.ygocraft.mod.collection;

import com.ygocraft.core.economy.SurplusSale;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.mod.YgoCraftMod;
import com.ygocraft.mod.config.ServerConfigLoader;
import com.ygocraft.mod.network.YgoNetworking;
import com.ygocraft.mod.profile.ProfileManager;
import com.ygocraft.mod.trade.TradeManager;
import net.minecraft.server.level.ServerPlayer;

/**
 * Vente des exemplaires en trop (au-delà de 3) depuis le Classeur. Tout est revalidé ici, sous le verrou du profil ;
 * pendant un échange en cours, rien n'est vendu (les cartes proposées doivent rester disponibles).
 */
public final class SurplusService {
    private SurplusService() {}

    public static void onSell(ServerPlayer player, Message.SellSurplus msg) {
        var profile = ProfileManager.get().online(player.getUUID()).orElse(null);
        if (profile == null) {
            YgoNetworking.send(player, new Message.SurplusSold(0, 0, "ygocraft.command.error.profile_loading"));
            return;
        }
        boolean trading = TradeManager.get().isTrading(player.getUUID());
        long cap = ServerConfigLoader.get().economy().maxBalance();
        SurplusSale.Result r = msg.all()
                ? SurplusSale.sellAll(profile, id -> trading, cap)
                : SurplusSale.sell(profile, msg.cardId(), msg.wholeCard(), id -> trading, cap);
        if (r.sold() > 0)
            YgoCraftMod.LOG.info("Surplus sale: {} sold {} card(s) for {}", player.getName().getString(), r.sold(), r.credited());
        YgoNetworking.send(player, new Message.SurplusSold(r.sold(), r.credited(), r.errorKey()));
    }
}
