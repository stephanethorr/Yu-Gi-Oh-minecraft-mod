package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import com.ygocraft.engine.card.CardData;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/** Fuzz des cartes de GLAS (et de sa Special Edition), avec les monstres qu'elles citent. */
class GlasFuzzTest {
    private static final List<String> EXTRA = List.of("Elemental HERO Neos", "Neo-Spacian Dark Panther", "Neo-Spacian Glow Moss",
            "Elemental HERO Avian", "Elemental HERO Burstinatrix", "Elemental HERO Sparkman", "Elemental HERO Clayman", "Elemental HERO Bladedge",
            "Drillroid", "The Six Samurai - Zanji", "The Six Samurai - Yariza", "Dark Magician", "Alien Grey", "Sangan", "Mystical Space Typhoon");

    @Test
    void glasDecksSurviveRandomDuels() {
        List<CardData> pool = new ArrayList<>();
        List<Long> extra = new ArrayList<>();
        for (CardData c : RealDuel.catalog().all())
            if (GlasScriptsCards.ids().contains(c.id()) || EXTRA.contains(c.name()))
                if (c.isExtraDeck()) extra.add(c.id()); else pool.add(c);
        FocusFuzzTest.run(120, 404_001, rng -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 40) ids.add(pool.get(rng.nextInt(pool.size())).id());
            return new DuelDeck(ids, extra);
        });
    }

    static final class GlasScriptsCards {
        static java.util.Set<Long> ids() {
            java.util.Set<Long> ids = new java.util.HashSet<>(com.ygocraft.cards.glas.GlasScripts.SCRIPTED);
            RealDuel.scripts();
            ids.addAll(com.ygocraft.cards.glas.GlasScripts.SCRIPTED);
            ids.add(30312361L);
            ids.add(7736719L);
            return ids;
        }
    }
}
