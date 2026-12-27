package com.ygocraft.mod.collection;

import com.ygocraft.core.profile.CollectionQuery;
import com.ygocraft.core.profile.PlayerProfile;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.mod.data.CardDataReloader;
import com.ygocraft.mod.network.YgoNetworking;
import com.ygocraft.mod.profile.ProfileManager;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;

/**
 * Envoie la collection page par page au Classeur. Toujours calculé sur le serveur à partir du profil :
 * le client ne peut ni lire la collection d'un autre joueur, ni modifier la sienne.
 */
public final class CollectionService {
    private CollectionService() {}

    public static void openFor(ServerPlayer player) {
        BanlistSync.send(player);                                  // icônes interdite / limitée à jour avant l'écran
        send(player, true, 0, CollectionQuery.Filter.ALL);
    }

    public static void onRequest(ServerPlayer player, Message.CollectionRequest req) {
        send(player, false, req.page(), req.filter(), req.pageSize());   // le Filter borne déjà la recherche (64 caractères)
    }

    private static void send(ServerPlayer player, boolean open, int page, CollectionQuery.Filter filter) {
        send(player, open, page, filter, CollectionQuery.PAGE_SIZE);
    }

    private static void send(ServerPlayer player, boolean open, int page, CollectionQuery.Filter filter, int pageSize) {
        PlayerProfile profile = ProfileManager.get().online(player.getUUID()).orElse(null);
        if (profile == null) {
            player.sendSystemMessage(Component.translatable("ygocraft.command.error.profile_loading"));
            return;
        }
        Map<Long, Integer> snapshot;
        long wallet;
        profile.lock().lock();
        try {
            snapshot = new HashMap<>(profile.collectionView());
            wallet = profile.wallet();
        } finally {
            profile.lock().unlock();
        }
        CollectionQuery.Page p = CollectionQuery.query(snapshot, CardDataReloader.catalog(),
                filter, page, pageSize);
        YgoNetworking.send(player, new Message.CollectionPage(open, p.page(), p.pageCount(), p.matching(), p.totalCards(),
                p.uniqueCards(), wallet, filter, p.availableAttributes(), p.availableRaces(), p.availableLevels(),
                p.entries().stream().map(e -> new Message.CollectionEntry(e.cardId(), e.count())).toList(),
                p.availableSets(), p.availableRarities(), com.ygocraft.core.economy.SurplusSale.totalSurplus(snapshot)));
    }
}
