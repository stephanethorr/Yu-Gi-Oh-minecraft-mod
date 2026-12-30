package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Duelist Alliance et ses produits, lot F : bots avec les cartes du lot et leurs partenaires. */
class DueaFFuzzTest {
    static final String[] FOCUS = {"Golden Dragon Summoner", "Blue Dragon Summoner", "Red Sparrow Summoner", "White Tiger Summoner",
            "Green Turtle Summoner", "Superheavy Samurai Blue Brawler", "Superheavy Samurai Swordsman", "Superheavy Samurai Big Benkei",
            "Battleguard King", "Deskbot 001", "Battleguard Rage", "Battleguard Howling", "Superheavy Samurai Soulfire Suit",
            "Deskbot 002", "Stegocyber", "Dracocension", "Spy-C-Spy", "Chaos Seed", "Face-Off"};
    static final String[] FILLER = {"Celtic Guardian", "Alexandrite Dragon", "Suanni, Fire of the Yang Zing", "Moon Envoy", "Dark Blade",
            "Cyber Larva", "Science Soldier", "Monster Reborn", "Raigeki", "Dark Hole", "Book of Moon", "Kuriboh", "Skill Drain"};
    static final String[] EXTRA = {"Elemental HERO Great Tornado", "Barox"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 30) ids.add(RealDuel.card(FOCUS[rng.nextInt(FOCUS.length)]).id());
        while (ids.size() < 40) ids.add(RealDuel.card(FILLER[rng.nextInt(FILLER.length)]).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        return new DuelDeck(ids, java.util.Arrays.stream(EXTRA).map(n -> RealDuel.card(n).id()).toList());
    }

    @Test
    void botsPlayTheLot() {
        FocusFuzzTest.run(400, 67000, DueaFFuzzTest::deck);
    }

    @Test
    void botsPlayTheLotInTeams() {
        FocusFuzzTest.run(100, 67500, DueaFFuzzTest::deck, true);
    }
}
