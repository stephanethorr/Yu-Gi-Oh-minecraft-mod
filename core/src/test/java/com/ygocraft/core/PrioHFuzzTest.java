package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/** Parties de bots sur les cartes du lot H de PRIO / DRLG. */
class PrioHFuzzTest {

    private static final List<String> MAIN = List.of("Magic Hand", "Fire Hand", "Ice Hand", "Prominence Hand", "Battlin' Boxer Big Bandage", "Battlin' Boxer Veil", "Last Counter", "Starduston", "Berserker Soul", "Madolche Anjelly", "Sabatiel - The Philosopher's Stone", "Pilica, Descendant of Gusto", "Double Dragon Descent", "Dawn Knight", "Shadow Impulse", "Special Schedule", "Battle Fusion", "Diamond Core of Koa'ki Meiru", "Express Train Trolley Olley", "Lionhearted Locomotive", "Winged Kuriboh", "Battlin' Boxer Switchitter", "Battlin' Boxer Sparrer", "White Duston", "Red Duston", "Gusto Egul", "Madolche Mewfeuille", "Koa'ki Meiru Sandman", "Reinforcement of the Army", "Marauding Captain", "Dark Hole", "Heavy Storm", "Raigeki Break", "Compulsory Evacuation Device", "Summoned Skull", "Ancient Gear Gadjiltron Dragon", "Machina Force", "Polymerization");

    private static final List<String> EXTRA = List.of("Gem-Knight Pearl", "Daigusto Gulldos", "Number 107: Galaxy-Eyes Tachyon Dragon", "Number 91: Thunder Spark Dragon", "Flame Swordsman", "Magical Android");

    private static DuelDeck deck(SplittableRandom rng) {
        List<Long> main = new ArrayList<>();
        for (String n : MAIN) { main.add(RealDuel.card(n).id()); main.add(RealDuel.card(n).id()); }
        while (main.size() > 40) main.remove(rng.nextInt(main.size()));
        List<Long> extra = new ArrayList<>();
        for (String n : EXTRA) extra.add(RealDuel.card(n).id());
        return new DuelDeck(main, extra);
    }

    @Test
    void botsPlayTheLotWithoutErrors() {
        FocusFuzzTest.run(400, 93_000L, PrioHFuzzTest::deck);
    }
}
