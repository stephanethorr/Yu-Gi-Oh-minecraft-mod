package com.ygocraft.mod.api;

import com.ygocraft.core.booster.BoosterShop;
import com.ygocraft.core.catalog.CardCatalog;
import com.ygocraft.core.profile.PlayerProfile;
import com.ygocraft.engine.effect.CardScriptRegistry;

import java.util.Optional;
import java.util.UUID;

/**
 * Point d'accès Java pour les autres mods (côté serveur). Implémenté par le mod au démarrage
 * du serveur ; {@link #get()} lève une exception avant {@code SERVER_STARTED}.
 *
 * Règle : les autres mods ne modifient JAMAIS un {@link PlayerProfile} sans passer par
 * {@link #grantCards}/{@link #addCurrency} (qui gèrent verrou, événements et sauvegarde).
 */
public interface YgoApi {
    /** Version de l'API (incrémentée à chaque changement incompatible). */
    int API_VERSION = 1;

    static YgoApi get() { return Holder.instance(); }

    CardCatalog cards();

    CardScriptRegistry scripts();

    Optional<PlayerProfile> onlineProfile(UUID player);

    void grantCards(UUID player, long cardId, int count, String source);

    boolean addCurrency(UUID player, long delta, String reason);

    BoosterShop shop();

    final class Holder {
        private static volatile YgoApi instance;
        private Holder() {}

        static YgoApi instance() {
            YgoApi i = instance;
            if (i == null) throw new IllegalStateException("YGOCraft API not ready (server not started)");
            return i;
        }

        /** Réservé à YGOCraft. */
        public static void set(YgoApi api) { instance = api; }
    }
}
