package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

/** Fuzz de bots sur les cartes du lot D (DT05 et EXVC). */
class Dt05DFuzzTest extends FocusFuzzTest {
    private static final String[] MAIN = {"Gem-Knight Alexandrite", "Gem-Armadillo", "Gem-Merchant", "Laval Miller",
            "Soaring Eagle Above the Searing Land", "Laval Warrior", "Prominence, Molten Swordsman", "Laval Forest Sprite",
            "Kayenn, the Master Magma Blacksmith", "Laval Burner", "Laval Judgment Lord", "Gem-Knight Fusion", "Searing Fire Wall",
            "Gem-Enhancement", "Molten Whirlwind Wall", "Aurora Paragon", "Mara of the Nordic Alfar", "Salvage Warrior", "Debunk",
            "Eternal Drought", "Gem-Knight Garnet", "Gem-Knight Sapphire", "Gem-Knight Tourmaline", "Laval Miller", "Laval Warrior",
            "Ljosalf of the Nordic Alfar", "Tyr of the Nordic Champions", "Kuriboh", "Torpedo Fish", "Dark Hole", "Change of Heart", "Book of Moon"};
    private static final String[] EXTRA = {"Gem-Knight Ruby", "Gem-Knight Aquamarine", "Gem-Knight Topaz", "Lavalval Dragon",
            "Laval the Greater", "Loki, Lord of the Aesir"};

    @Test
    void randomPlayersWithLotDCardsNeverBreakTheEngine() {
        run(Integer.getInteger("ygocraft.fuzz.dt05d", 400), 1_240_001, rng -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(MAIN[rng.nextInt(MAIN.length)]).id());
            List<Long> extra = new ArrayList<>();
            for (String n : EXTRA) extra.add(RealDuel.card(n).id());
            return new DuelDeck(ids, extra);
        });
    }
}
