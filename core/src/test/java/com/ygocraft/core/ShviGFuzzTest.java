package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

/** Parties de bots sur les cartes du lot G (Shining Victories, SR02, PGL3, MIL1). */
class ShviGFuzzTest {
    private static final String[] MAIN = {"Divine Dragon Lord Felgrand", "Paladin of Felgrand", "Guardian of Felgrand",
            "Ruins of the Divine Dragon Lords", "Return of the Dragon Lords", "The Winged Dragon of Ra - Immortal Phoenix",
            "The Winged Dragon of Ra", "The Winged Dragon of Ra - Sphere Mode", "Fire King Island", "Fire King Avatar Garunix",
            "Cattle Call", "Curse of Dragonfire", "Trap Hole of Spikes", "Dwarf Star Dragon Planeter", "Magical Cavalry of Cxulub",
            "Finite Cards", "Infinite Cards", "Harpie Lady", "Blue-Eyes White Dragon", "Red-Eyes Black Dragon", "Dark Magician",
            "Blackwing - Gale the Whirlwind", "Blackwing - Bora the Spear", "Junk Synchron", "Gaia The Fierce Knight",
            "Spiral Spear Strike", "Polymerization", "Monster Reborn", "Dark Hole", "Mystical Space Typhoon", "Foolish Burial"};
    private static final String[] EXTRA = {"Number 77: The Seven Sins", "Number 35: Ravenous Tarantula", "Number 84: Pain Gainer",
            "Stardust Sifr Divine Dragon", "Assault Blackwing - Chidori the Rain Sprinkling", "Sky Galloping Gaia the Dragon Champion",
            "Stardust Charge Warrior", "Blackwing Armor Master", "Stardust Dragon", "Formula Synchron"};

    @Test
    void botsPlayTheLot() {
        FocusFuzzTest.run(400, 2_70_101L, random -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(MAIN[random.nextInt(MAIN.length)]).id());
            return new DuelDeck(ids, java.util.Arrays.stream(EXTRA).flatMap(n -> java.util.stream.Stream.of(n, n))
                    .limit(15).map(n -> RealDuel.card(n).id()).toList());
        });
    }
}
