package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

/** Parties de bots avec les cartes du lot F de BP01 (et de quoi les déclencher). */
class Bp01FFuzzTest {
    private static final String[] LOT = {"Constellar Sheratan", "Constellar Aldebaran", "Constellar Algiedi", "Constellar Pollux", "Constellar Zubeneschamali", "Constellar Virgo", "Evilswarm Zahak", "Evilswarm Ketos", "Evilswarm O'lantern", "Evilswarm Mandragora", "Evilswarm Hraesvelg", "Constellar Star Chart", "Infestation Infection", "Constellar Kaus", "Uniflora, Mystical Beast of the Forest", "Infernity General", "Imairuka", "Dust Knight"};
    private static final String[] HELP = {"Dark Hole", "Mystical Space Typhoon", "Raigeki Break", "Monster Reborn", "Book of Moon", "Mirror Force",
            "Constellar Kaus", "Constellar Sheratan", "Evilswarm Ketos", "Evilswarm Zahak", "Summoned Skull", "Des Koala", "Infernity Beetle", "Infernity Necromancer", "7 Colored Fish"};
    private static final String[] EXTRA = {"Constellar Hyades", "Constellar Pleiades", "Evilswarm Nightmare", "Evilswarm Bahamut", "Sword Breaker", "Superdreadnought Rail Cannon Gustav Max"};

    private static void fuzz(int duels, long seed, boolean tag) {
        FocusFuzzTest.run(duels, seed, rng -> {
            List<Long> main = new ArrayList<>(), extra = new ArrayList<>();
            while (main.size() < 40) main.add(RealDuel.card(rng.nextInt(3) < 2 ? LOT[rng.nextInt(LOT.length)] : HELP[rng.nextInt(HELP.length)]).id());
            while (extra.size() < 15) extra.add(RealDuel.card(EXTRA[rng.nextInt(EXTRA.length)]).id());
            return new DuelDeck(main, extra);
        }, tag);
    }

    @Test
    void duels() { fuzz(400, 9_600_000, false); }

    @Test
    void tagDuels() { fuzz(60, 9_700_000, true); }
}
