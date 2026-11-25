package com.ygocraft.mod.collection;

import com.ygocraft.core.booster.BoosterDefinition;
import com.ygocraft.core.booster.BoosterOpener;
import com.ygocraft.core.booster.BoosterShop;
import com.ygocraft.core.booster.ShopListing;
import com.ygocraft.core.config.ServerConfig;
import com.ygocraft.core.profile.PlayerProfile;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.mod.YgoCraftMod;
import com.ygocraft.mod.config.ServerConfigLoader;
import com.ygocraft.mod.data.CardDataReloader;
import com.ygocraft.mod.network.YgoNetworking;
import com.ygocraft.mod.profile.ProfileManager;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.SplittableRandom;

/**
 * Boutique de boosters classiques. Le client demande, le serveur décide : catégorie autorisée, booster non
 * désactivé, extension débloquée, solde suffisant. L'achat (débit + tirage + ajout) est atomique (BoosterShop).
 */
public final class ShopService {
    private ShopService() {}

    public static final String E_DISABLED = "ygocraft.shop.error.disabled";

    public static BoosterOpener opener() {
        var data = CardDataReloader.data();
        return new BoosterOpener(data.catalog(), ServerConfigLoader.get().unlock().policy(LocalDate.now()), data.rarities());
    }

    public static void openFor(ServerPlayer player) { send(player, true, ""); }

    /** Depuis le Classeur ou le bouton « Retour » : ouvre (ou met à jour) l'écran de la boutique. */
    public static void onRequest(ServerPlayer player) { send(player, true, ""); }

    public static void onBuy(ServerPlayer player, Message.BuyBooster buy) {
        ServerConfig.Boosters cfg = ServerConfigLoader.get().boosters();
        PlayerProfile profile = ProfileManager.get().online(player.getUUID()).orElse(null);
        BoosterDefinition def = CardDataReloader.data().boosters().get(buy.boosterId());
        if (profile == null || def == null || !cfg.shopEnabled() || cfg.disabled().contains(def.id())) {
            send(player, false, E_DISABLED);
            return;
        }
        BoosterOpener opener = opener();
        if (opener.pool(def).isEmpty()) { send(player, false, E_DISABLED); return; }
        BoosterShop.Purchase result = new BoosterShop(opener, new HashSet<>(cfg.allowedCategories()))
                .buy(profile, def, new SplittableRandom());
        if (!result.success()) { send(player, false, result.errorKey()); return; }
        YgoCraftMod.LOG.info("{} opened {} ({} cards)", player.getName().getString(), def.id(), result.cards().size());
        com.ygocraft.mod.api.YgoEvents.BOOSTER_OPENED.invoker().onOpen(player.getUUID(), def.id(), result.cards());
        for (var c : result.cards())
            com.ygocraft.mod.api.YgoEvents.CARD_GRANTED.invoker().onGrant(player.getUUID(), c.cardId(), 1, "booster:" + def.id());
        YgoNetworking.send(player, new Message.BoosterOpened(def.id(), profile.wallet(),
                result.cards().stream().map(c -> new Message.OpenedCard(c.cardId(), c.rarity())).toList()));
    }


    /** Aperçu du contenu d'un booster en vente (cartes débloquées du pool, nombre possédé). */
    public static void onContents(ServerPlayer player, Message.BoosterContentsRequest req) {
        PlayerProfile profile = ProfileManager.get().online(player.getUUID()).orElse(null);
        BoosterDefinition def = CardDataReloader.data().boosters().get(req.boosterId());
        ServerConfig.Boosters cfg = ServerConfigLoader.get().boosters();
        if (profile == null || def == null || cfg.disabled().contains(def.id())) return;
        java.util.Map<Long, Integer> owned;
        profile.lock().lock();
        try { owned = java.util.Map.copyOf(profile.collectionView()); } finally { profile.lock().unlock(); }
        YgoNetworking.send(player, new Message.BoosterContents(def.id(), ShopListing.contents(def, opener(), owned)));
    }
    private static void send(ServerPlayer player, boolean open, String error) {
        PlayerProfile profile = ProfileManager.get().online(player.getUUID()).orElse(null);
        if (profile == null) {
            player.sendSystemMessage(Component.translatable("ygocraft.command.error.profile_loading"));
            return;
        }
        ServerConfig.Boosters cfg = ServerConfigLoader.get().boosters();
        List<Message.ShopItem> items = cfg.shopEnabled()
                ? ShopListing.items(CardDataReloader.data().boosters().values(), opener(), new HashSet<>(cfg.allowedCategories()), cfg.disabled())
                : List.of();
        YgoNetworking.send(player, new Message.ShopState(open, profile.wallet(), items, error));
    }
}
