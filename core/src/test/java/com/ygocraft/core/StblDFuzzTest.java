package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Bots sur les cartes du lot D (STBL / STOR). */
class StblDFuzzTest {
    private static final String[] WATT = {"Wattkiwi", "Watthopper", "Wattdragonfly", "Wattsquirrel", "Wattcastle", "Wattjustment",
            "Wattkeeper", "Wattberyx", "Wattmole", "Watthydra", "Wattkey", "D.D. Sprite", "Needle Ball", "Wattgiraffe", "Wattfox",
            "Cyber Shield", "Harpie Lady", "Harpie Lady Sisters", "Troposphere", "Closed Forest", "Tokkosho of Ghost Destroying",
            "Koa'ki Ring", "Iron Core of Koa'ki Meiru", "Mystical Space Typhoon", "Dark Hole", "Solemn Judgment", "Book of Moon"};
    private static final String[] GENEX = {"Genex Ally Duradark", "Genex Ally Axel", "Genex Ally Remote", "Genex Ally Powercell",
            "Genex Ally Changer", "Genex Ally Volcannon", "Genex Ally Solid", "Genex Ally Triarm", "Genex Ally Chemistrer",
            "Genex Ally Birdman", "Genex Ally Bellflame", "Genex Ally Crusher", "Genex Ally Reliever", "Genex Ally Triforce",
            "Genex Controller", "Genex Undine", "Genex Furnace", "Genex Worker", "Genex Neutron", "Genex Turbine", "Solemn Judgment"};
    private static final String[] FLAMVELL = {"Neo Flamvell Origin", "Neo Flamvell Hedgehog", "Neo Flamvell Shaman",
            "Neo Flamvell Garuda", "Neo Flamvell Sabre", "Ancient Flamvell Deity", "Flamvell Poun", "Flamvell Baby",
            "Flamvell Firedog", "Flamvell Commando", "Dark Hole", "Monster Reborn", "Soul Release"};
    private static final List<String> EXTRA = List.of("Genex Ally Axel", "Genex Ally Triarm", "Genex Ally Triforce",
            "Watthydra", "Ancient Flamvell Deity");

    private static DuelDeck deck(String[] pool, SplittableRandom rng) {
        List<Long> ids = new ArrayList<>(), extra = new ArrayList<>();
        for (String name : EXTRA) for (int i = 0; i < 3; i++) extra.add(RealDuel.card(name).id());
        while (ids.size() < 40) {
            String n = pool[rng.nextInt(pool.length)];
            if (!EXTRA.contains(n)) ids.add(RealDuel.card(n).id());
        }
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        return new DuelDeck(ids, extra);
    }

    @Test
    void watt() { FocusFuzzTest.run(150, 41_000, rng -> deck(WATT, rng)); }

    @Test
    void genex() { FocusFuzzTest.run(150, 42_000, rng -> deck(GENEX, rng)); }

    @Test
    void flamvell() { FocusFuzzTest.run(150, 43_000, rng -> deck(FLAMVELL, rng)); }
}
