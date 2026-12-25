package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/** Parties de bots avec les cartes du lot C de STBL (dont des Duels en Équipe). */
class StblCFuzzTest {
    private static final String[] BLACKWING = {"Blackwing - Etesian of Two Swords", "Blackwing - Aurora the Northern Lights",
            "Blackwing - Abrolhos the Megaquake", "Blackback", "Blackwing - Boobytrap", "Blackwing - Boreas the Sharp",
            "Blackwing - Brisote the Tailwind", "Blackwing - Calima the Haze", "Blackboost", "Blackwing - Gale the Whirlwind",
            "Blackwing - Blizzard the Far North", "Blackwing - Bora the Spear", "Blackwing - Shura the Blue Flame",
            "Anarchist Monk Ranshin", "Rescue Warrior", "Defenders Intersect", "Vanity's Emptiness", "Terminal World", "Big One Warrior",
            "Kuriboh", "Man-Eater Bug", "Dark Hole", "Fissure", "Mystical Space Typhoon", "Monster Reborn", "Raigeki", "Call of the Haunted"};
    private static final String[] DRAGUNITY = {"Dragunity Militum", "Dragunity Primus Pilus", "Dragunity Brandistock", "Dragunity Javelin",
            "Dragunity Corsesca", "Dragunity Partisan", "Dragunity Pilum", "Dragunity Angusticlavii", "Dragunity Arma Leyvaten",
            "Dragunity Arma Mystletainn", "Dragunity Aklys", "Dragon Ravine", "Dragon Mastery", "Dragunity Dux", "Dragunity Phalanx",
            "Dragunity Legionnaire", "Dragunity Darkspear", "Dragunity Tribus", "Malefic World", "Malefic Cyber End Dragon",
            "Malefic Blue-Eyes White Dragon", "Malefic Stardust Dragon", "Red-Eyes Black Dragon", "Summoned Skull", "Dark Hole", "Fissure",
            "Mystical Space Typhoon", "Monster Reborn", "Solemn Judgment"};
    private static final String[] EXTRA = {"Blackwing Armor Master", "Dragunity Knight - Vajrayana", "Dragunity Knight - Gae Dearg",
            "Dragunity Knight - Trident", "Dragunity Knight - Barcha", "Stardust Dragon", "Gaia Knight, the Force of Earth",
            "Gaia Drake, the Universal Force"};

    private static DuelDeck deck(String[] main, SplittableRandom rng) {
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 40) ids.add(RealDuel.card(main[rng.nextInt(main.length)]).id());
        List<Long> extra = new ArrayList<>();
        for (String n : EXTRA) for (int i = 0; i < 2; i++) if (extra.size() < 15) extra.add(RealDuel.card(n).id());
        return new DuelDeck(ids, extra);
    }

    @Test
    void randomBlackwingDuels() { FocusFuzzTest.run(150, 1_210_301, rng -> deck(BLACKWING, rng)); }

    @Test
    void randomDragunityDuels() { FocusFuzzTest.run(150, 1_210_601, rng -> deck(DRAGUNITY, rng)); }

    @Test
    void teamDuelsWithTheseCards() {
        FocusFuzzTest.run(30, 1_210_901, rng -> deck(rng.nextBoolean() ? BLACKWING : DRAGUNITY, rng), true);
    }
}
