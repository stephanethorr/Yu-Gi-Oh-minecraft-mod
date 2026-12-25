package com.ygocraft.core;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Duels de bots avec les cartes du lot G (STBL / STOR / DP10) et ce qui les déclenche. */
class StblGFuzzTest {
    private static void fuzz(int duels, long seed, String... cards) {
        List<Long> extra = new ArrayList<>();
        for (String n : new String[]{"Formula Synchron", "Junk Gardna", "Legendary Six Samurai - Shi En", "Stardust Dragon", "Black Rose Dragon", "Junk Warrior"})
            for (int i = 0; i < 2; i++) extra.add(RealDuel.card(n).id());
        FocusFuzzTest.run(duels, seed, rng -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
            return new com.ygocraft.engine.DuelDeck(ids, extra);
        });
    }

    @Test
    void sixSamurai() {
        String s = "Legendary Six Samurai - ";
        fuzz(250, 760_001, s + "Kizan", s + "Enishi", s + "Kageki", s + "Shinai", s + "Mizuho", "Kagemusha of the Six Samurai",
                "Shien's Squire", "Shien's Smoke Signal", "Six Strike - Triple Impact", "Asceticism of the Six Samurai", "Temple of the Six",
                "Musakani Magatama", "Shien's Scheme", "Shien's Daredevil", "Six Strike - Thunder Blast", "Gateway of the Six",
                "Six Samurai United", "Mystical Space Typhoon", "Dark Hole", "Sakuretsu Armor", "Book of Moon", "Hand of the Six Samurai");
    }

    @Test
    void synchroAndOthers() {
        fuzz(250, 770_001, "Necro Linker", "Synchro Soldier", "Tuning", "Bri Synchron", "Synchro Gift", "Synchro Material", "Stardust Phantom",
                "Yaksha", "Droll & Lock Bird", "Barrier Resonator", "Attack Gainer", "Boost Warrior", "Psi-Blocker", "Hope for Escape",
                "Blood Sucker", "Token Stampede", "Stardust Shimmer", "Junk Synchron", "Kuriboh", "Sabersaurus", "Summoned Skull",
                "Scapegoat", "Pot of Greed", "Smashing Ground", "Effect Veiler");
    }
}
