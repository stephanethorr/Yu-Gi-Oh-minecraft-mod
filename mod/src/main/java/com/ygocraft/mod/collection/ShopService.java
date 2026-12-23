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
 * Boutique de boosters classiques (+ Booster aléatoire à moitié prix). Ouverte seulement par un PNJ marchand ou la
 * Boutique portable ({@link ShopAccess}, revérifié à chaque requête). Le client demande, le serveur décide :
 * catégorie autorisée, booster non désactivé, extension débloquée, solde suffisant. L'achat (débit + tirage + ajout)
 * est atomique (BoosterShop).
 */
public final class ShopService {
    private ShopService() {}

    public static final String E_DISABLED = "ygocraft.shop.error.disabled";

    public static BoosterOpener opener() {
        var data = CardDataReloader.data();
        return new BoosterOpener(data.catalog(), com.ygocraft.mod.config.ServerConfigLoader.unlockPolicy(), data.rarities());
    }

    /** Refusé : la boutique ne s'ouvre que par un PNJ marchand ou la Boutique portable. */
    public static final String E_NO_ACCESS = "ygocraft.shop.error.no_access";

    /** Clic droit sur un PNJ marchand (Marchand des opérateurs, villageois Marchand de boosters). */
    public static void openAt(ServerPlayer player, net.minecraft.world.entity.Entity merchant) {
        ShopAccess.grantEntity(player, merchant);
        send(player, true, "");
    }

    /** Clic droit avec la Boutique portable. */
    public static void openPortable(ServerPlayer player) {
        ShopAccess.grantPortable(player);
        send(player, true, "");
    }

    /** Met à jour l'écran (solde, liste) ; la liste n'est remplie que si la boutique est accessible. */
    public static void refresh(ServerPlayer player) { send(player, true, ""); }

    /** Bouton « Retour » de l'écran : remet le catalogue, seulement si la boutique est encore accessible. */
    public static void onRequest(ServerPlayer player) {
        send(player, true, ShopAccess.allowed(player) ? "" : E_NO_ACCESS);
    }

    /** Le Booster aléatoire (moitié prix) ou un booster en vente, d'après l'id demandé par le client. */
    private static BoosterDefinition resolve(String id, BoosterOpener opener) {
        ServerConfig.Boosters cfg = ServerConfigLoader.get().boosters();
        if (com.ygocraft.core.booster.SealedBoosters.RANDOM_ID.equals(id))
            return ShopListing.randomBooster(CardDataReloader.data().boosters().values(), opener,
                    new HashSet<>(cfg.allowedCategories()), cfg.disabled()).orElse(null);
        BoosterDefinition def = CardDataReloader.data().boosters().get(id);
        return def == null || opener.isRetired(def) ? null : def;   // spécial retiré de la vente (règle 16)
    }

    public static void onBuy(ServerPlayer player, Message.BuyBooster buy) {
        if (!ShopAccess.allowed(player)) { send(player, false, E_NO_ACCESS); return; }
        ServerConfig.Boosters cfg = ServerConfigLoader.get().boosters();
        PlayerProfile profile = ProfileManager.get().online(player.getUUID()).orElse(null);
        BoosterDefinition def = resolve(buy.boosterId(), opener());
        if (profile == null || def == null || !cfg.shopEnabled() || cfg.disabled().contains(def.id())) {
            send(player, false, E_DISABLED);
            return;
        }
        BoosterOpener opener = opener().withLuck(com.ygocraft.mod.millennium.MillenniumService.boosterLuck(player));   // 7 objets du Millénium
        if (opener.pool(def).isEmpty()) { send(player, false, BoosterShop.E_LOCKED); return; }   // cadenas
        // x1 / x5 / x10 / x Max : tout le lot est revalidé ici (solde, plafond), tout ou rien
        BoosterShop.Purchase result = new BoosterShop(opener, new HashSet<>(cfg.allowedCategories()))
                .buy(profile, def, buy.count(), new SplittableRandom());
        if (!result.success()) { send(player, false, result.errorKey()); return; }
        YgoCraftMod.LOG.info("{} opened {} x{} ({} cards)", player.getName().getString(), def.id(), result.packs(), result.cards().size());
        int perPack = Math.max(1, result.cards().size() / result.packs());
        for (int i = 0; i < result.packs(); i++)                      // un événement par paquet (API)
            com.ygocraft.mod.api.YgoEvents.BOOSTER_OPENED.invoker().onOpen(player.getUUID(), def.id(),
                    result.cards().subList(i * perPack, Math.min(result.cards().size(), (i + 1) * perPack)));
        for (var c : result.cards())
            com.ygocraft.mod.api.YgoEvents.CARD_GRANTED.invoker().onGrant(player.getUUID(), c.cardId(), 1, "booster:" + def.id());
        YgoNetworking.send(player, new Message.BoosterOpened(def.id(), profile.wallet(),
                result.cards().stream().map(c -> new Message.OpenedCard(c.cardId(), c.rarity())).toList(), result.packs()));
    }



    /**
     * Ouvre un booster scellé (objet trouvé dans un coffre) : gratuit, mais seulement s'il est encore disponible
     * (extension débloquée, booster non désactivé). @return null si ouvert, sinon la clé du message d'erreur
     */
    public static String openSealed(ServerPlayer player, String boosterId) { return openSealed(player, boosterId, 1); }

    /**
     * Ouvre {@code count} boosters scellés identiques d'un coup (Maj + clic droit : toute la pile tenue), au plus
     * {@code BoosterShop.MAX_BULK} ; même écran d'ouverture groupée que l'achat x5 / x10 de la boutique.
     * @return null si ouverts, sinon la clé du message d'erreur
     */
    public static String openSealed(ServerPlayer player, String boosterId, int count) {
        count = Math.clamp(count, 1, BoosterShop.MAX_BULK);
        PlayerProfile profile = ProfileManager.get().online(player.getUUID()).orElse(null);
        if (profile == null) return "ygocraft.command.error.profile_loading";
        BoosterOpener opener = opener();
        List<BoosterDefinition> available = com.ygocraft.core.booster.SealedBoosters.available(
                CardDataReloader.data().boosters().values(), opener, ServerConfigLoader.get().boosters().disabled());
        BoosterDefinition def = com.ygocraft.core.booster.SealedBoosters.resolve(boosterId, available).orElse(null);
        if (def == null) return "ygocraft.booster.unavailable";
        SplittableRandom rng = new SplittableRandom();
        List<com.ygocraft.core.catalog.CardPrinting> cards = new java.util.ArrayList<>();
        BoosterOpener lucky = opener.withLuck(com.ygocraft.mod.millennium.MillenniumService.boosterLuck(player));   // 7 objets du Millénium
        for (int i = 0; i < count; i++) cards.addAll(lucky.open(def, rng));
        profile.lock().lock();
        try { for (var c : cards) profile.addCards(c.cardId(), 1); } finally { profile.lock().unlock(); }
        YgoCraftMod.LOG.info("{} opened {} sealed {} ({} cards)", player.getName().getString(), count, def.id(), cards.size());
        com.ygocraft.mod.api.YgoEvents.BOOSTER_OPENED.invoker().onOpen(player.getUUID(), def.id(), cards);
        for (var c : cards)
            com.ygocraft.mod.api.YgoEvents.CARD_GRANTED.invoker().onGrant(player.getUUID(), c.cardId(), 1, "sealed:" + def.id());
        send(player, true, "");                                // ouvre l'écran (boutique) puis l'animation d'ouverture
        YgoNetworking.send(player, new Message.BoosterOpened(def.id(), profile.wallet(),
                cards.stream().map(c -> new Message.OpenedCard(c.cardId(), c.rarity())).toList(), count));
        return null;
    }
    /** Aperçu du contenu d'un booster en vente (cartes débloquées du pool, nombre possédé). */
    public static void onContents(ServerPlayer player, Message.BoosterContentsRequest req) {
        if (!ShopAccess.allowed(player)) return;
        PlayerProfile profile = ProfileManager.get().online(player.getUUID()).orElse(null);
        BoosterDefinition def = resolve(req.boosterId(), opener());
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
        List<Message.ShopItem> items = cfg.shopEnabled() && ShopAccess.allowed(player)   // ouverture d'un booster scellé : rien à vendre
                ? ShopListing.items(CardDataReloader.data().boosters().values(), opener(), new HashSet<>(cfg.allowedCategories()), cfg.disabled())
                : List.of();
        YgoNetworking.send(player, new Message.ShopState(open, profile.wallet(), items, error));
    }
}
