package com.ygocraft.core;

import com.ygocraft.core.duel.BotDecks;
import com.ygocraft.core.duel.BotDifficulty;
import com.ygocraft.core.duel.DuelBot;
import com.ygocraft.core.rules.Banlist;
import com.ygocraft.engine.DuelConfig;
import com.ygocraft.engine.DuelDeck;
import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.SubmitResult;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.SplittableRandom;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

/** Niveau Légende : chaque comportement nouveau, puis ses duels contre le Maître. */
class BotLegendTest {
    static RealDuel myTurn() { return BotRulesTest.myTurn(); }

    static List<Action> turn(RealDuel d) { return BotRulesTest.playTurn(d, BotDifficulty.LEGEND, 1); }

    @Test
    void findsTheLethalThroughAWall() {
        RealDuel d = myTurn();
        d.monster("Summoned Skull", 0);                                  // 2500
        d.monster("La Jinn the Mystical Genie of the Lamp", 0, BattlePosition.FACE_UP_DEFENSE);   // 1800
        d.monster("Giant Soldier of Stone", 1);                          // 1300 ATK, en attaque
        d.e.state().setLifePoints(1, 2900);                              // 1200 sur le mur + 1800 direct
        var actions = turn(d);
        assertTrue(d.e.state().isOver() && d.e.state().winner() == 0, "létal raté : " + actions);
    }

    @Test
    void equipsAfterSummoningOnTheBestMonster() {
        RealDuel d = myTurn();
        CardInstance sword = d.hand("Black Pendant", 0);
        d.monster("Giant Soldier of Stone", 0);
        CardInstance elf = d.hand("Gemini Elf", 0);
        var actions = turn(d);
        assertEquals(elf.uid, d.e.state().card(sword.uid).equippedToUid(), actions.toString());
    }

    @Test
    void drawsBeforeAnythingElse() {
        RealDuel d = myTurn();
        d.hand("Raigeki", 0);
        d.monster("Summoned Skull", 1);
        CardInstance pot = d.hand("Pot of Greed", 0);
        Action first = new DuelBot(BotDifficulty.LEGEND, 1).choose(d.e, 0);
        assertTrue(first instanceof Action.Activate a && a.uid() == pot.uid, first.toString());
    }

    @Test
    void keepsMirrorForceForSeveralAttackers() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance attacker = d.monster("Summoned Skull", 0);
        d.setCard("Mirror Force", 1);
        CardInstance single = d.setCard("Sakuretsu Armor", 1);
        d.ok(0, new Action.NextPhase());
        d.passAll();
        d.ok(0, new Action.DeclareAttack(attacker.uid, Action.DeclareAttack.DIRECT));
        DuelBot bot = new DuelBot(BotDifficulty.LEGEND, 1);
        for (int i = 0; i < 10 && d.decision() instanceof PendingDecision.RespondWindow w; i++)
            d.ok(w.player(), w.player() == 1 ? bot.choose(d.e, 1) : new Action.Pass());
        assertEquals(ZoneType.GRAVEYARD, d.e.state().card(single.uid).zone(), "Sakuretsu d'abord");
    }

    /** Information cachée : changer l'identité d'un monstre Posé adverse ne change pas le choix. */
    @Test
    void neverReadsFaceDownCards() {
        String[] hidden = {"Blue-Eyes White Dragon", "Man-Eater Bug"};
        String[] seen = new String[2];
        for (int i = 0; i < 2; i++) {
            RealDuel d = myTurn();
            d.monster("Summoned Skull", 0);
            d.monster("La Jinn the Mystical Genie of the Lamp", 0);
            d.monster(hidden[i], 1, BattlePosition.FACE_DOWN_DEFENSE);
            d.ok(0, new Action.NextPhase());
            d.passAll();
            seen[i] = new DuelBot(BotDifficulty.LEGEND, 1).choose(d.e, 0).toString();
        }
        assertEquals(seen[0], seen[1]);
    }

    @Test
    void deckRespectsBanlistAndIsStronger() {
        var cards = RealDuel.catalog();
        var ban = new Banlist(java.util.Set.of(12580477L), java.util.Set.of(55144522L), java.util.Set.of());
        for (long seed = 1; seed <= 5; seed++) {
            var d = BotDecks.build(cards, RealDuel.scripts(), new SplittableRandom(seed), s -> true, BotDifficulty.LEGEND, ban).deck();
            assertEquals(40, d.main().size());
            assertFalse(d.main().contains(12580477L));
            assertTrue(d.main().stream().filter(id -> id == 55144522L).count() <= 1);
            assertTrue(d.main().stream().allMatch(id -> java.util.Collections.frequency(d.main(), id) <= 3));
        }
    }

    // ------------------------------------------------------------------ duels

    static int refused;

    static int play(BotDifficulty l0, BotDifficulty l1, DuelDeck d0, DuelDeck d1, long seed) {
        DuelEngine e = new DuelEngine(RealDuel.catalog(), RealDuel.scripts(), DuelConfig.STANDARD, seed);
        e.start(d0, d1, (int) (seed % 2));
        DuelBot[] bots = {new DuelBot(l0, seed * 31), new DuelBot(l1, seed * 17)};
        for (int n = 0; !e.state().isOver() && n < 8000; n++) {
            int p = e.pendingDecision().player();
            SubmitResult r = e.submit(p, bots[p].choose(e, p));
            if (!r.accepted()) { refused++; r = e.submit(p, new Action.NextPhase()); }
            if (!r.accepted()) r = e.submit(p, new Action.Pass());
            assertTrue(r.accepted(), "bot bloqué, seed " + seed);
        }
        return e.state().isOver() ? e.state().winner() : 2;
    }

    /** Duels miroirs : chaque niveau joue les deux decks de la paire. @return {victoires Légende, défaites} */
    static int[] versusMaster(int pairs, boolean sameDecks, Banlist ban) {
        int[] score = new int[2];
        for (long seed = 1; seed <= pairs; seed++) {
            var rng = new SplittableRandom(seed);
            var cards = RealDuel.catalog();
            DuelDeck legend = BotDecks.build(cards, RealDuel.scripts(), rng, s -> true, BotDifficulty.LEGEND, ban).deck();
            DuelDeck master = BotDecks.build(cards, RealDuel.scripts(), rng, s -> true, BotDifficulty.MASTER, ban).deck();
            // jeu seul : les deux bots reçoivent le même deck, celui du Maître puis celui de la Légende
            DuelDeck a = sameDecks ? (seed % 2 == 0 ? legend : master) : legend, b = sameDecks ? a : master;
            int w = play(BotDifficulty.LEGEND, BotDifficulty.MASTER, a, b, seed);
            if (w == 0) score[0]++; else if (w == 1) score[1]++;
            w = play(BotDifficulty.MASTER, BotDifficulty.LEGEND, b, a, seed);         // sièges échangés
            if (w == 1) score[0]++; else if (w == 0) score[1]++;
        }
        return score;
    }

    @Test
    void beatsTheMasterClearly() {
        refused = 0;
        var recommended = recommendedBanlist();
        int[] full = versusMaster(100, false, Banlist.NONE), banned = versusMaster(100, false, recommended),
                play = versusMaster(1000, true, Banlist.NONE);
        String out = "Légende contre Maître : decks propres " + full[0] + "-" + full[1] + " ; avec la liste conseillée "
                + banned[0] + "-" + banned[1] + " ; mêmes decks " + play[0] + "-" + play[1] + " ; actions refusées " + refused;
        System.out.println(out);
        assertTrue(full[0] > full[1] * 2, out);
        assertTrue(banned[0] > banned[1] * 3 / 2, out);
        assertTrue(play[0] > play[1], out);
    }

    private static Banlist recommendedBanlist() {
        try {
            String json = java.nio.file.Files.readString(LobDataAndBotTest.DATA.resolve("../../../ygocraft/banlist.recommended.json"));
            java.util.function.Function<String, java.util.Set<Long>> ids = key -> {
                var m = java.util.regex.Pattern.compile("\"" + key + "\": \\[([^\\]]*)\\]").matcher(json);
                assertTrue(m.find(), key);
                return java.util.Arrays.stream(m.group(1).split(",")).map(String::trim).filter(x -> !x.isEmpty())
                        .map(Long::valueOf).collect(java.util.stream.Collectors.toSet());
            };
            return new Banlist(ids.apply("forbidden"), ids.apply("limited"), ids.apply("semi_limited"));
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    @Test
    void destroysWithItsMonstersEffect() {
        RealDuel d = myTurn();
        CardInstance breaker = d.hand("Breaker the Magical Warrior", 0);
        CardInstance set = d.setCard("Sakuretsu Armor", 1);
        var actions = turn(d);
        assertEquals(ZoneType.GRAVEYARD, d.e.state().card(set.uid).zone(), breaker.data.name() + " : " + actions);
    }

    @Test
    void takesControlOfTheEffectMonsterFirst() {
        RealDuel d = myTurn();
        d.monster("Summoned Skull", 1);                                  // 2500, sans effet
        CardInstance jinzo = d.monster("Jinzo", 1);                      // 2400, à effet
        CardInstance heart = d.hand("Change of Heart", 0);
        Action first = new DuelBot(BotDifficulty.LEGEND, 1).choose(d.e, 0);
        assertTrue(first instanceof Action.Activate a && a.uid() == heart.uid && a.targetUids().equals(List.of(jinzo.uid)),
                first.toString());
    }
}
