package com.ygocraft.core.duel;

import com.ygocraft.core.catalog.CardCatalog;
import com.ygocraft.core.catalog.CardPrinting;
import com.ygocraft.core.rules.Banlist;
import com.ygocraft.engine.DuelDeck;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.effect.CardScriptRegistry;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;

/**
 * Decks de test aléatoires (commande /ygo duel, tests) : 40 cartes du Main Deck, max 3 exemplaires,
 * uniquement des cartes jouables (Monstres Normaux ou cartes déjà scriptées).
 */
public final class TestDecks {
    private TestDecks() {}

    public static DuelDeck random(CardCatalog catalog, CardScriptRegistry scripts, RandomGenerator rng) {
        return random(catalog, scripts, rng, set -> true);
    }

    /** Comme ci-dessous, en respectant la banlist du serveur (interdites, limitées, semi-limitées). */
    public static DuelDeck random(CardCatalog catalog, CardScriptRegistry scripts, RandomGenerator rng,
                                  java.util.function.Predicate<com.ygocraft.core.catalog.CardSetInfo> setFilter, Banlist banlist) {
        return random(allowed(catalog, scripts, setFilter, banlist), rng, banlist);
    }

    /** @param setFilter extensions autorisées (ex. seulement celles débloquées sur le serveur) */
    public static DuelDeck random(CardCatalog catalog, CardScriptRegistry scripts, RandomGenerator rng,
                                  java.util.function.Predicate<com.ygocraft.core.catalog.CardSetInfo> setFilter) {
        return random(allowed(catalog, scripts, setFilter, Banlist.NONE), rng, Banlist.NONE);
    }

    private static List<Long> allowed(CardCatalog catalog, CardScriptRegistry scripts,
                                      java.util.function.Predicate<com.ygocraft.core.catalog.CardSetInfo> setFilter, Banlist banlist) {
        java.util.Set<Long> pool = new java.util.LinkedHashSet<>();   // Set : une liste rendait chaque deck quadratique
        for (var set : catalog.sets()) {
            if (!setFilter.test(set)) continue;
            for (CardPrinting p : catalog.printingsInSet(set.code())) {
                CardData c = catalog.get(p.cardId());
                if (!c.isExtraDeck() && (c.isNormalMonster() || scripts.has(c.id()))) pool.add(c.id());
            }
        }
        // shortcut: si les interdictions ne laissent pas 14 cartes, le deck de prêt les ignore plutôt que de planter
        List<Long> legal = pool.stream().filter(id -> banlist.maxCopies(id, 3) > 0).toList();
        if (legal.size() >= 14) return legal;
        if (pool.size() < 14) throw new IllegalStateException("Not enough playable cards for a test deck: " + pool.size());
        return List.copyOf(pool);
    }

    private static DuelDeck random(List<Long> pool, RandomGenerator rng, Banlist banlist) {
        // shortcut: pool entièrement interdit (repli ci-dessus) = limites ignorées, sinon le tirage ne finirait pas
        Banlist applied = pool.stream().mapToInt(id -> banlist.maxCopies(id, 3)).sum() < 40 ? Banlist.NONE : banlist;
        Map<Long, Integer> copies = new HashMap<>();
        List<Long> main = new ArrayList<>();
        while (main.size() < 40) {
            long id = pool.get(rng.nextInt(pool.size()));
            if (copies.merge(id, 1, Integer::sum) <= applied.maxCopies(id, 3)) main.add(id);
        }
        return new DuelDeck(main, List.of());
    }
}
