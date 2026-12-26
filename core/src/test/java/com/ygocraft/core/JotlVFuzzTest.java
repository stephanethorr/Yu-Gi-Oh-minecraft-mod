package com.ygocraft.core;

import com.ygocraft.core.catalog.CardJsonParser;
import com.ygocraft.engine.DuelDeck;
import com.ygocraft.engine.card.CardData;
import org.junit.jupiter.api.Test;

import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

/** Fuzz croisé : toutes les cartes de JOTL (les six lots) dans les mêmes duels, avec de quoi les faire tourner. */
class JotlVFuzzTest {
    private static final String[] SUPPORT = {"Junk Synchron", "Quickdraw Synchron", "Monster Reborn", "Dark Hole", "Mystical Space Typhoon",
            "Mirror Force", "Compulsory Evacuation Device", "Breakthrough Skill", "Fiendish Chain", "Book of Moon", "Exiled Force",
            "Man-Eater Bug", "Mystical Elf", "Marauding Captain", "Call of the Haunted", "Creature Swap", "Ookazi"};
    private static final String[] SUPPORT_EXTRA = {"Number 39: Utopia", "Number C39: Utopia Ray", "Number C39: Utopia Ray V",
            "Number 17: Leviathan Dragon", "Gem-Knight Pearl"};

    private static List<CardData> jotl() throws Exception {
        try (Reader r = Files.newBufferedReader(LobDataAndBotTest.DATA.resolve("cards/jotl.json"), StandardCharsets.UTF_8)) {
            return CardJsonParser.parseCards(r, "cards/jotl.json").cards();
        }
    }

    private static void run(int duels, long seed) throws Exception {
        List<CardData> main = new ArrayList<>(), extra = new ArrayList<>();
        for (CardData c : jotl()) {
            CardData card = RealDuel.card(c.name());
            boolean fromExtra = card.isMonster() && (card.monster().isXyz() || card.monster().frame().name().matches("SYNCHRO|FUSION"));
            (fromExtra ? extra : main).add(card);
        }
        for (String n : SUPPORT_EXTRA) extra.add(RealDuel.card(n));
        FocusFuzzTest.run(duels, seed, rng -> {
            List<Long> ids = new ArrayList<>(), ex = new ArrayList<>();
            Map<Long, Integer> copies = new HashMap<>();
            while (ids.size() < 40) {
                CardData c = rng.nextInt(4) == 0 ? RealDuel.card(SUPPORT[rng.nextInt(SUPPORT.length)]) : main.get(rng.nextInt(main.size()));
                if (copies.merge(c.id(), 1, Integer::sum) <= 3) ids.add(c.id());
            }
            while (ex.size() < 15) {
                long id = extra.get(rng.nextInt(extra.size())).id();
                if (copies.merge(id, 1, Integer::sum) <= 3) ex.add(id);
            }
            return new DuelDeck(ids, ex);
        });
    }

    @Test
    void botsPlayEveryLotTogether() throws Exception { run(500, 2_026_001); }

    /** Deuxième série de graines. */
    @Test
    void botsPlayEveryLotTogetherAgain() throws Exception { run(500, 7_777_001); }
}
