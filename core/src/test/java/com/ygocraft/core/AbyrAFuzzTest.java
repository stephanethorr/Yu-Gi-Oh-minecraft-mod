package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** ABYR / CBLZ lot A : bots avec les cartes du lot et leurs partenaires. */
class AbyrAFuzzTest {
    static final String[] FOCUS = {"Mermail Abysslinde", "Mermail Abyssgunde", "Mermail Abysshilde", "Mermail Abyssturge",
            "Mermail Abysspike", "Mermail Abysslung", "Mermail Abyssmegalo", "Abyss Warrior", "Fishborg Planter", "Abyss-scale of the Kraken",
            "Lemuria, the Forgotten City", "Abyss-squall", "Abyss-sphere", "Abyss-strom", "Mermail Abyssmander", "Uminotaurus",
            "Fishborg Launcher", "Attack the Moon!", "Cash Back", "Spear Shark", "Double Shark", "Hyper-Ancient Shark Megalodon",
            "Mermail Abyssdine", "Mermail Abyssnose", "Mermail Abyssleed", "Abyss-scale of Cetus", "Abyss-scorn", "Mermail Abyssteus",
            "After the Storm", "Jurrac Impact"};
    static final String[] FILLER = {"Root Water", "Root Water", "7 Colored Fish", "Deep Sea Diva", "Giant Soldier of Stone", "Black Tyranno",
            "Dark Hole", "Mystical Space Typhoon", "Ring of Destruction", "Premature Burial", "Snatch Steal", "Gemini Elf", "Umi"};
    static final String[] EXTRA = {"Number C32: Shark Drake Veiss", "Number 32: Shark Drake", "Mermail Abyssgaios", "Abyss Dweller",
            "Bahamut Shark", "Mermail Abysstrite", "Gagagigo the Risen", "Mermail Abysstrite", "Bahamut Shark", "Abyss Dweller"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 30) ids.add(RealDuel.card(FOCUS[rng.nextInt(FOCUS.length)]).id());
        while (ids.size() < 40) ids.add(RealDuel.card(FILLER[rng.nextInt(FILLER.length)]).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        return new DuelDeck(ids, java.util.Arrays.stream(EXTRA).map(n -> RealDuel.card(n).id()).toList());
    }

    @Test
    void botsPlayTheLot() {
        FocusFuzzTest.run(400, 9000, AbyrAFuzzTest::deck);
    }
}
