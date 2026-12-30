package com.ygocraft.core;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

/** Parties de bots sur le lot E (DRLG / PRIO) : les Xyz sont Invocables avec des monstres de Niveaux 2 à 6. */
class DrlgEFuzzTest {
    private static final String[] MAIN = {"Beaver Warrior", "Gogogo Golem", "Gogogo Giant", "Cyber Dragon", "Kuriboh", "Sangan",
            "Mystical Elf", "Summoned Skull", "Dark Magician", "Blue-Eyes White Dragon", "Dark Hole", "Raigeki", "Monster Reborn",
            "Pot of Greed", "Jar of Greed", "Mystical Space Typhoon", "Dian Keto the Cure Master", "Axe of Despair",
            "Rank-Up-Magic Quick Chaos", "Rank-Up-Magic Admiration of the Thousands", "Rank-Up-Magic - The Seventh One",
            "Don Thousand's Throne", "Xyz Universe", "Trap Hole", "Call of the Haunted"};
    private static final String[] EXTRA = {"Number 73: Abyss Splash", "Number C73: Abyss Supra Splash", "Number C5: Chaos Chimera Dragon",
            "Number C106: Giant Red Hand", "Number 106: Giant Hand", "Number 101: Silent Honor ARK", "Number C101: Silent Honor DARK",
            "Number 103: Ragnazero", "Number C103: Ragnafinity", "Number C102: Archfiend Seraph", "Number 102: Star Seraph Sentry",
            "Number 80: Rhapsody in Berserk", "Number C80: Requiem in Berserk", "Number 43: Manipulator of Souls",
            "Number C43: High Manipulator of Chaos", "Number 48: Shadow Lich", "Number 72: Shogi Rook", "Constellar Pleiades",
            "Number 17: Leviathan Dragon", "Number 39: Utopia", "Number C39: Utopia Ray"};

    @Test
    void botsPlayLotECardsWithoutBreaking() {
        FocusFuzzTest.run(300, 1_270_101, rng -> {
            List<Long> ids = new ArrayList<>(), ex = new ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(MAIN[rng.nextInt(MAIN.length)]).id());
            for (String n : EXTRA) if (rng.nextInt(3) > 0) ex.add(RealDuel.card(n).id());
            return new com.ygocraft.engine.DuelDeck(ids, ex);
        });
    }
}
