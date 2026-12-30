package com.ygocraft.mod.api;

import com.ygocraft.core.booster.BoosterDefinition;
import com.ygocraft.core.booster.BoosterShop;
import com.ygocraft.core.booster.SealedBoosters;
import com.ygocraft.core.deck.Deck;
import com.ygocraft.core.deck.DeckProblem;
import com.ygocraft.core.catalog.CardCatalog;
import com.ygocraft.core.economy.EconomyRules;
import com.ygocraft.core.profile.PlayerProfile;
import com.ygocraft.core.profile.ProfileGrants;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.mod.YgoCraftMod;
import com.ygocraft.mod.collection.DeckService;
import com.ygocraft.mod.collection.ShopService;
import com.ygocraft.mod.config.ServerConfigLoader;
import com.ygocraft.mod.data.CardDataReloader;
import com.ygocraft.mod.duel.DuelManager;
import com.ygocraft.mod.item.SealedBoosterItem;
import com.ygocraft.mod.profile.BoosterDelivery;
import com.ygocraft.mod.profile.ProfileManager;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Implémentation de {@link YgoApi}, publiée au démarrage du serveur. */
public final class YgoApiImpl implements YgoApi {
    private static MinecraftServer server;

    public static void init() {
        // dès STARTING : l'API est prête quand les add-ons reçoivent SERVER_STARTED, quel que soit l'ordre des mods
        ServerLifecycleEvents.SERVER_STARTING.register(started -> {
            server = started;
            YgoApi.Holder.set(new YgoApiImpl());
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> YgoApi.Holder.set(null));
    }

    @Override public CardCatalog cards() { return CardDataReloader.catalog(); }

    @Override public CardScriptRegistry scripts() { return YgoCraftMod.SCRIPTS; }

    @Override public Optional<PlayerProfile> onlineProfile(UUID player) { return ProfileManager.get().online(player); }

    @Override public void grantCards(UUID player, long cardId, int count, String source) {
        PlayerProfile p = ProfileManager.get().online(player).orElseThrow(() -> new IllegalStateException("player not online: " + player));
        if (count <= 0 || cards().find(cardId).isEmpty()) throw new IllegalArgumentException("bad card grant " + cardId + " x" + count);
        p.lock().lock();
        try { p.addCards(cardId, count); } finally { p.lock().unlock(); }
        YgoEvents.CARD_GRANTED.invoker().onGrant(player, cardId, count, source);
    }

    @Override public boolean addCurrency(UUID player, long delta, String reason) {
        PlayerProfile p = ProfileManager.get().online(player).orElse(null);
        if (p == null) return false;
        YgoCraftMod.LOG.info("Economy (API, {}): {} for {}", reason, delta, player);
        if (delta >= 0) return EconomyRules.credit(p, delta, ServerConfigLoader.get().economy().maxBalance()) == delta;
        return EconomyRules.debit(p, -delta);
    }

    @Override public BoosterShop shop() {
        return new BoosterShop(ShopService.opener(), new HashSet<>(ServerConfigLoader.get().boosters().allowedCategories()));
    }

    @Override public DuelStart startDuel(DuelRequest request) { return startDuel(request, false); }

    @Override public DuelStart startDuel(DuelRequest request, boolean ignoreBanlist) {
        return DuelManager.get().startOrganized(request, ignoreBanlist);
    }

    @Override public TagDuelStart startTagDuel(TagDuelRequest request, boolean ignoreBanlist) {
        return DuelManager.get().startOrganizedTag(request, ignoreBanlist);
    }

    @Override public String spectate(ServerPlayer viewer, UUID duelist) { return DuelManager.get().spectateRemote(viewer, duelist); }

    @Override public boolean cancelDuel(String duelId, String reason) { return DuelManager.get().cancel(duelId, reason); }

    @Override public boolean isDueling(UUID player) { return duelOf(player).isPresent(); }

    @Override public Optional<String> duelOf(UUID player) { return DuelManager.get().playing(player); }

    @Override public List<BoosterDefinition> giveableBoosters() {
        var disabled = ServerConfigLoader.get().boosters().disabled();
        var opener = ShopService.opener();
        List<BoosterDefinition> out = new ArrayList<>(SealedBoosters.available(
                CardDataReloader.data().boosters().values(), opener, disabled));
        out.removeIf(opener::isRetired);                  // spéciaux retirés de la vente : plus offerts
        if (!disabled.contains(SealedBoosters.RANDOM_ID)) SealedBoosters.randomBooster(out).ifPresent(out::add);
        return List.copyOf(out);
    }

    @Override public boolean giveSealedBooster(ServerPlayer player, String boosterId, int count) {
        if (count <= 0 || count > ProfileGrants.MAX_BOOSTERS_PER_GRANT || player.hasDisconnected()) return false;
        BoosterDefinition def = giveableBoosters().stream().filter(d -> d.id().equals(boosterId)).findFirst().orElse(null);
        if (def == null) return false;
        int left = count - SealedBoosterItem.addToInventory(player, def, count);
        while (left > 0) {                                           // inventaire plein : au sol, à ses pieds
            var stack = SealedBoosterItem.create(def);
            stack.setCount(Math.min(left, stack.getMaxStackSize()));
            left -= stack.getCount();
            player.level().addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(
                    player.level(), player.getX(), player.getY(), player.getZ(), stack));
        }
        return true;
    }

    @Override public GrantResult grantOnce(UUID player, String grantId, long currency, Map<Long, Integer> cards,
                                           Map<String, Integer> boosters, String source) {
        PlayerProfile p = ProfileManager.get().online(player).orElse(null);
        if (p == null) return GrantResult.NOT_READY;
        Map<Long, Integer> given = cards == null ? Map.of() : new HashMap<>(cards);
        var opener = ShopService.opener();
        var status = ProfileGrants.apply(p, grantId, currency, given, boosters,
                ServerConfigLoader.get().economy().maxBalance(), id -> cards().find(id).isPresent(),
                id -> {                                                   // spéciaux retirés de la vente : plus offerts
                    var def = CardDataReloader.data().boosters().get(id);
                    return SealedBoosters.RANDOM_ID.equals(id) || def != null && !opener.isRetired(def);
                });
        if (status == ProfileGrants.Status.APPLIED) {
            YgoCraftMod.LOG.info("Grant (API, {}) {} to {}: currency {}, cards {}, boosters {}",
                    source, grantId, player, currency, given, boosters);
            BoosterDelivery.saveThenDeliver(p);
            given.forEach((id, n) -> YgoEvents.CARD_GRANTED.invoker().onGrant(player, id, n, source));
        }
        return GrantResult.valueOf(status.name());
    }

    @Override public List<DeckProblem> validateDeck(UUID player, Deck deck) { return validateDeck(player, deck, false); }

    @Override public List<DeckProblem> validateDeck(UUID player, Deck deck, boolean ignoreBanlist) {
        PlayerProfile p = ProfileManager.get().online(player)
                .orElseThrow(() -> new IllegalStateException("player not online: " + player));
        Map<Long, Integer> owned;
        p.lock().lock();
        try { owned = Map.copyOf(p.collectionView()); } finally { p.lock().unlock(); }
        return DeckService.validator(player, ignoreBanlist).validate(deck, id -> owned.getOrDefault(id, 0));
    }

    @Override public Optional<Deck> activeDeck(UUID player) {
        PlayerProfile p = ProfileManager.get().online(player).orElse(null);
        if (p == null) return Optional.empty();
        p.lock().lock();
        try {
            return p.activeDeckId() == null ? Optional.empty() : Optional.ofNullable(p.decks().get(p.activeDeckId()));
        } finally { p.lock().unlock(); }
    }

    @Override public String setActiveDeck(UUID player, String deckId) {
        ServerPlayer online = server.getPlayerList().getPlayer(player);
        PlayerProfile p = ProfileManager.get().online(player).orElse(null);
        if (online == null || p == null) return "ygocraft.api.error.player_offline";
        if (isDueling(player)) return "ygocraft.api.error.deck_in_duel";
        return DeckService.setActive(online, p, deckId);
    }
}
