package com.ygocraft.mod.api;

import com.ygocraft.core.booster.BoosterShop;
import com.ygocraft.core.catalog.CardCatalog;
import com.ygocraft.core.economy.EconomyRules;
import com.ygocraft.core.profile.PlayerProfile;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.mod.YgoCraftMod;
import com.ygocraft.mod.collection.ShopService;
import com.ygocraft.mod.config.ServerConfigLoader;
import com.ygocraft.mod.data.CardDataReloader;
import com.ygocraft.mod.profile.ProfileManager;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;

import java.util.HashSet;
import java.util.Optional;
import java.util.UUID;

/** Implémentation de {@link YgoApi}, publiée au démarrage du serveur. */
public final class YgoApiImpl implements YgoApi {
    public static void init() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> YgoApi.Holder.set(new YgoApiImpl()));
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
}
