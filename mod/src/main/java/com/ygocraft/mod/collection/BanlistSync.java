package com.ygocraft.mod.collection;

import com.ygocraft.core.protocol.Message;
import com.ygocraft.mod.config.ServerConfigLoader;
import com.ygocraft.mod.network.YgoNetworking;
import net.minecraft.server.level.ServerPlayer;

/**
 * Envoie au client la liste de cartes interdites / limitées réellement appliquée par le serveur, pour les icônes du
 * Classeur et du constructeur de deck (rond rouge barré, « 1 », « 2 »). Envoyée à la connexion, au rechargement de
 * la config et à chaque ouverture du Classeur. La liste est publique : elle ne révèle rien de caché.
 */
public final class BanlistSync {
    private BanlistSync() {}

    public static void send(ServerPlayer player) {
        YgoNetworking.send(player, new Message.BanlistState(ServerConfigLoader.get().effectiveBanlist(com.ygocraft.mod.data.CardDataReloader.catalog())));
    }
}
