package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

/** Parties de bots avec les cartes du lot F d'ORCS (et de quoi les déclencher). */
class OrcsFFuzzTest {
    private static final String[] LOT = {"Laval Volcano Handmaiden", "Laval Cannon", "Vylon Sphere", "Vylon Tetra", "Vylon Stella", "Vylon Prism", "Vylon Hept", "Gishki Reliever", "Gishki Noellia", "Gusto Squirro", "Reeze, Whirlwind of Gusto", "Steelswarm Genome", "Steelswarm Sentinel", "Steelswarm Sting", "Steelswarm Longhorn", "Steelswarm Hercules", "Evigishki Tetrogre", "Vylon Component", "Vylon Element", "Forbidden Arts of the Gishki", "Pyroxene Fusion", "Infestation Ripples", "Infestation Tool", "Musto, Oracle of Gusto", "Constellar Belt", "Aquamirror Cycle"};
    private static final String[] HELP = {"Dark Hole", "Mystical Space Typhoon", "Raigeki Break", "Exiled Force", "Monster Reborn",
            "Axe of Despair", "Vylon Material", "Gene-Warped Warwolf", "Gishki Diviner", "Gusto Gulldo", "Gem-Knight Garnet", "Laval Miller",
            "Steelswarm Caller", "Mirror Force"};
    private static final String[] EXTRA = {"Gem-Knight Citrine", "Gem-Knight Prismaura", "Laval Stennon", "Vylon Alpha", "Vylon Omega", "Daigusto Sphreez", "Muzurhythm the String Djinn", "Temtempo the Percussion Djinn", "Melomelody the Brass Djinn", "Maestroke the Symphony Djinn", "Queen Dragun Djinn", "Vylon Sigma", "Gem-Knight Ruby", "Steelswarm Roach"};

    private static void fuzz(int duels, long seed, boolean tag) {
        FocusFuzzTest.run(duels, seed, rng -> {
            List<Long> main = new ArrayList<>(), extra = new ArrayList<>();
            while (main.size() < 40) main.add(RealDuel.card(rng.nextInt(3) < 2 ? LOT[rng.nextInt(LOT.length)] : HELP[rng.nextInt(HELP.length)]).id());
            while (extra.size() < 15) extra.add(RealDuel.card(EXTRA[rng.nextInt(EXTRA.length)]).id());
            return new DuelDeck(main, extra);
        }, tag);
    }

    @Test
    void duels() { fuzz(400, 4_600_000, false); }

    @Test
    void tagDuels() { fuzz(60, 4_700_000, true); }
}
