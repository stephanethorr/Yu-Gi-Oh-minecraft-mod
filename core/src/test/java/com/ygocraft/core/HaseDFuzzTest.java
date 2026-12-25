package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

/** Duels au hasard avec les cartes du lot D (HASE → PHSW) et ce qui les déclenche. */
class HaseDFuzzTest {
    static final String[] LOT = {
        "Elemental HERO Flash", "Phantom Magician", "Mask Change", "A Hero Lives", "Cyber Larva", "Gladiator Beast Lanista", "Pain Painter",
        "Rescue Rabbit", "Blood Mefist", "Treaty on Uniform Nomenclature", "Fiery Fervor", "Icy Crevasse", "Parallel World Fusion",
        "Blue-Blooded Oni", "Airorca", "Piercing Moray", "Raigeki Bottle", "Past Image", "Skystarray", "Underworld Egg Clutch", "Future Glow",
        "Plasma Ball", "Cross Attack", "Star Changer", "Pinecono", "United Front", "Curse of the Circle", "Daybreaker", "Asleep at the Switch",
        "Big Jaws", "Thunder Short"};
    static final String[] SUPPORT = {"Elemental HERO Avian", "Elemental HERO Sparkman", "Elemental HERO Burstinatrix", "Elemental HERO Clayman",
        "Polymerization", "Gladiator Beast Laquari", "Gladiator Beast Andal", "Psychic Commander", "7 Colored Fish", "Vampire Lord",
        "Pyramid Turtle", "Mystical Space Typhoon", "Dark Hole", "Fissure", "Monster Reborn", "Dian Keto the Cure Master", "Gene-Warped Warwolf",
        "Gene-Warped Warwolf"};
    static final String[] EXTRA = {"Elemental HERO Escuridao", "Vision HERO Trinity", "Elemental HERO Nova Master", "Masked HERO Goka",
        "Masked HERO Vapor", "Vision HERO Adoration", "Elemental HERO Great Tornado", "Baby Tiragon", "Number 39: Utopia"};

    @Test
    void randomDuelsWithTheLotNeverBreakTheEngine() {
        FocusFuzzTest.run(400, 911_001, rng -> {
            List<Long> main = new ArrayList<>();
            for (int i = 0; i < 26; i++) main.add(RealDuel.card(LOT[rng.nextInt(LOT.length)]).id());
            for (int i = 0; i < 14; i++) main.add(RealDuel.card(SUPPORT[rng.nextInt(SUPPORT.length)]).id());
            List<Long> extra = new ArrayList<>();
            for (String n : EXTRA) extra.add(RealDuel.card(n).id());
            return new DuelDeck(main, extra);
        });
    }
}
