package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** Parties de bots sur les cartes du lot B (Nordic, Aesir et cartes isolées). */
class StblBFuzzTest {
    @Test
    void randomPlayersWithStblBNeverBreakTheEngine() {
        String[][] decks = {
                {"Tanngrisnir of the Nordic Beasts", "Guldfaxe of the Nordic Beasts", "Garmr of the Nordic Beasts", "Tanngnjostr of the Nordic Beasts",
                        "Ljosalf of the Nordic Alfar", "Svartalf of the Nordic Alfar", "Dverg of the Nordic Alfar", "Valkyrie of the Nordic Ascendant",
                        "Mimir of the Nordic Ascendant", "Tyr of the Nordic Champions", "Vanadis of the Nordic Ascendant", "Gleipnir, the Fetters of Fenrir",
                        "The Nordic Lights", "Nordic Relic Draupnir", "Nordic Relic Brisingamen", "Nordic Relic Laevateinn", "Nordic Relic Gungnir",
                        "Nordic Relic Megingjord", "Dark Hole", "Monster Reborn", "Mystical Space Typhoon", "Maxx \"C\""},
                {"Gotterdammerung", "March Towards Ragnarok", "Divine Relic Mjollnir", "Solemn Authority", "Odin's Eye", "Tyrant's Temper",
                        "Tyrant's Tirade", "Darkfall", "Star Siphon", "D2 Shield", "Chaos Hunter", "Reed Butterfly", "Forbidden Lance",
                        "Resonator Engine", "Dark Resonator", "Flare Resonator", "Foolish Return", "Maxx \"C\"", "Summoned Skull", "Junk Synchron",
                        "Tanngrisnir of the Nordic Beasts", "Vanadis of the Nordic Ascendant", "Raigeki", "Tyr of the Nordic Champions"}};
        String[] extra = {"Thor, Lord of the Aesir", "Loki, Lord of the Aesir", "Odin, Father of the Aesir", "Stardust Dragon", "Junk Warrior",
                "Colossal Fighter"};
        FocusFuzzTest.run(400, 815_150, rng -> {
            String[] cards = decks[rng.nextInt(decks.length)];
            java.util.List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
            return new com.ygocraft.engine.DuelDeck(ids, java.util.Arrays.stream(extra).map(n -> RealDuel.card(n).id()).toList());
        });
    }
}
