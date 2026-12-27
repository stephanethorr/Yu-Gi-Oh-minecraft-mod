package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Return of the Duelist lot B (Prophecy / Spellbook, Xyz) + Shock Master + Merrowgeist. */
class ReduBTest {
    static final String SECRETS = "Spellbook of Secrets", POWER = "Spellbook of Power", WISDOM = "Spellbook of Wisdom",
            LIFE = "Spellbook of Life", LIBRARY = "Spellbook Library of the Crescent";

    /** Turn 1 of player 0, empty hand. */
    private static RealDuel main() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        return d;
    }

    private static CardInstance xyz(RealDuel d, String name, CardInstance... mats) {
        CardInstance x = extra(d, name, 0);
        d.ok(0, new Action.ProcedureSummon(x.uid, Arrays.stream(mats).map(m -> m.uid).toList(), Action.ANY_ZONE));
        d.ok(0, new Action.Select(List.of(0)));
        d.settle();
        return x;
    }

    /** Activates effect {@code key} with a cost choice, passes windows, then answers each question with those picks. */
    private static void use(RealDuel d, int p, CardInstance c, String key, List<CardInstance> targets, CardInstance... picks) {
        d.activate(p, c, key, targets.toArray(CardInstance[]::new));
        d.passThenPick(picks);
    }

    private static int level(RealDuel d, CardInstance c) { return d.e.effectiveLevel(now(d, c)); }

    private static boolean inHand(RealDuel d, int p, String name) { return d.e.state().player(p).hand().stream().anyMatch(c -> c.data.name().equals(name)); }

    private static String key(RealDuel d, int p, CardInstance c) { return d.offer(p, c).map(a -> a.effectKey()).orElse(null); }

    // ---------------------------------------------------------------- monsters

    @Test
    void magicianSearchesOnNormalSummonAndOnFlip() {
        RealDuel d = main();
        CardInstance m = d.hand("Spellbook Magician of Prophecy", 0);
        onDeck(d, SECRETS, 0);
        normal(d, 0, m);
        d.settle();
        assertTrue(inHand(d, 0, SECRETS));

        d = turn(3);
        emptyHand(d, 0);
        m = d.monster("Spellbook Magician of Prophecy", 0, DOWN);
        onDeck(d, SECRETS, 0);
        d.ok(0, new Action.FlipSummon(m.uid));
        d.settle();
        assertTrue(inHand(d, 0, SECRETS));
    }

    @Test
    void magicianDoesNothingWithoutSpellbook() {
        RealDuel d = main();
        CardInstance m = d.hand("Spellbook Magician of Prophecy", 0);
        normal(d, 0, m);
        d.settle();
        assertEquals(0, d.handSize(0));
    }

    @Test
    void amoresRevealsAndSummonsFromHandOncePerTurn() {
        RealDuel d = main();
        CardInstance a = d.monster("Amores of Prophecy", 0);
        CardInstance elf = d.hand("Gemini Elf", 0);
        d.hand("Dark Magician", 0);
        assertFalse(d.canUse(0, a), "no Spellbook to reveal");
        CardInstance s = d.hand(SECRETS, 0);
        use(d, 0, a, "summon", List.of(), s, elf);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, elf));
        assertEquals(ZoneType.HAND, zone(d, s), "revealed, not discarded");
        assertFalse(d.canUse(0, a));
    }

    @Test
    void temperanceNeedsASpellbookActivationAndBlocksOtherBigSummons() {
        RealDuel d = main();
        CardInstance t = d.monster("Temperance of Prophecy", 0);
        CardInstance high = onDeck(d, "High Priestess of Prophecy", 0);
        CardInstance wisdomHost = d.monster("Gemini Elf", 0);
        assertFalse(d.canUse(0, t), "no Spellbook Spell Card yet");
        CardInstance w = d.hand(WISDOM, 0);
        d.activate(0, w, "wise_spells", wisdomHost);
        d.passAll();
        assertTrue(d.canUse(0, t));
        use(d, 0, t, "summon", List.of(), high);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, high));
        assertEquals(ZoneType.GRAVEYARD, zone(d, t));
        // no other Level 5+ Special Summon this turn
        CardInstance destroyer = d.grave("Prophecy Destroyer", 0);
        for (int i = 0; i < 3; i++) d.grave(SECRETS, 0);
        assertFalse(d.canUse(0, destroyer));
    }

    @Test
    void temperanceRefusedAfterABigSpecialSummon() {
        RealDuel d = main();
        CardInstance t = d.monster("Temperance of Prophecy", 0);
        onDeck(d, "High Priestess of Prophecy", 0);
        CardInstance destroyer = d.grave("Prophecy Destroyer", 0);
        CardInstance a = d.grave(SECRETS, 0), b = d.grave(POWER, 0), c = d.grave(WISDOM, 0);
        d.activate(0, d.hand(WISDOM, 0), "wise_spells", t);
        d.passAll();
        use(d, 0, destroyer, "grave_summon", List.of(), a, b, c);
        assertFalse(d.canUse(0, t));
    }

    @Test
    void strengthRaisesLevelAndAtk() {
        RealDuel d = main();
        CardInstance s = d.monster("Strength of Prophecy", 0);
        CardInstance elf = d.monster("Gemini Elf", 0);
        assertFalse(d.canUse(0, s));
        CardInstance book = d.grave(SECRETS, 0);
        use(d, 0, s, "power", List.of(elf), book);
        assertEquals(2400, d.atk(elf));
        assertEquals(5, level(d, elf));
        assertTrue(d.e.state().player(0).graveyard().isEmpty());
        assertTrue(d.e.state().player(0).deck().stream().anyMatch(c -> c.data.name().equals(SECRETS)));
        d.endTurn();
        assertEquals(2400, d.atk(elf));
        assertEquals(5, level(d, elf));
    }

    @Test
    void charioteerDiscardsToRecover() {
        RealDuel d = main();
        CardInstance c = d.monster("Charioteer of Prophecy", 0);
        CardInstance dm = d.grave("Dark Magician", 0);
        assertFalse(d.canUse(0, c));
        CardInstance s = d.hand(SECRETS, 0);
        use(d, 0, c, "recover", List.of(dm), s);
        assertTrue(inHand(d, 0, "Dark Magician"));
        assertEquals(ZoneType.GRAVEYARD, zone(d, s));
    }

    @Test
    void highPriestessFromHandAndDestroy() {
        RealDuel d = main();
        CardInstance h = d.hand("High Priestess of Prophecy", 0);
        CardInstance a = d.hand(SECRETS, 0), b = d.hand(POWER, 0);
        assertFalse(d.canUse(0, h), "only 2 Spellbooks");
        CardInstance c = d.hand(WISDOM, 0);
        use(d, 0, h, "summon", List.of(), a, b, c);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, h));
        assertEquals(3, d.handSize(0), "revealed cards stay in hand");

        CardInstance theirs = d.setCard("Mirror Force", 1);
        use(d, 0, h, "destroy", List.of(theirs), a);
        assertEquals(ZoneType.BANISHED, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, theirs));
        assertFalse(d.canUse(0, h), "once per turn");
    }

    @Test
    void hierophantDestroysAsManyAsSpellbooksInGrave() {
        RealDuel d = main();
        CardInstance x = xyz(d, "Hierophant of Prophecy", d.monster("Dark Magician", 0), d.monster("Dark Magician", 0));
        CardInstance one = d.setCard("Mirror Force", 1), two = d.setCard("Trap Hole", 1), three = d.setCard("Dust Tornado", 1);
        assertFalse(d.canUse(0, x), "no Spellbook in GY");
        d.grave(SECRETS, 0);
        d.grave(POWER, 0);
        CardInstance unit = now(d, x).overlayUnits().getFirst();
        use(d, 0, x, "destroy", List.of(), unit, one, two);
        assertEquals(ZoneType.GRAVEYARD, zone(d, one));
        assertEquals(ZoneType.GRAVEYARD, zone(d, two));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, three));
    }

    @Test
    void destroyerComesBackFromTheGrave() {
        RealDuel d = main();
        CardInstance x = d.grave("Prophecy Destroyer", 0);
        CardInstance a = d.grave(SECRETS, 0), b = d.grave(POWER, 0);
        assertFalse(d.canUse(0, x));
        CardInstance c = d.grave(WISDOM, 0);
        use(d, 0, x, "grave_summon", List.of(), a, b, c);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, x));
        assertEquals(ZoneType.BANISHED, zone(d, a));
    }

    // ---------------------------------------------------------------- spells

    @Test
    void secretsSearchesAnotherSpellbookOncePerTurn() {
        RealDuel d = main();
        CardInstance s = d.hand(SECRETS, 0), s2 = d.hand(SECRETS, 0);
        onDeck(d, SECRETS, 0);
        assertFalse(d.canUse(0, s), "only another Secrets in deck");
        CardInstance m = onDeck(d, "Spellbook Magician of Prophecy", 0);
        d.activate(0, s);
        d.passThenPick(m);
        d.settle();
        assertTrue(inHand(d, 0, "Spellbook Magician of Prophecy"));
        onDeck(d, POWER, 0);
        assertFalse(d.canUse(0, s2));
    }

    @Test
    void powerBoostsAndSearchesAfterEachKill() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance elf = d.monster("Gemini Elf", 0);
        CardInstance victim = d.monster("Beaver Warrior", 1);
        onDeck(d, SECRETS, 0);
        d.activate(0, d.hand(POWER, 0), elf);
        d.passAll();
        assertEquals(2900, d.atk(elf));
        attack(d, elf, victim);
        d.settle();
        // the optional search accepts « none »; settle() takes the minimum: ask again
        assertEquals(ZoneType.GRAVEYARD, zone(d, victim));
    }

    @Test
    void powerSearchCanBeTaken() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance elf = d.monster("Gemini Elf", 0);
        CardInstance victim = d.monster("Beaver Warrior", 1);
        CardInstance book = onDeck(d, SECRETS, 0);
        d.activate(0, d.hand(POWER, 0), elf);
        d.passAll();
        attack(d, elf, victim);
        var q = untilQuestion(d);
        d.ok(q.player(), new Action.Select(List.of(book.uid)));
        assertTrue(inHand(d, 0, SECRETS));
        d.settle();
        d.endTurn();
        assertEquals(1900, d.atk(elf));
    }

    @Test
    void lifeRevivesAndAddsLevels() {
        RealDuel d = main();
        CardInstance dm = d.grave("Dark Magician", 0), elf = d.grave("Gemini Elf", 0);
        CardInstance life = d.hand(LIFE, 0);
        assertFalse(d.canUse(0, life), "nothing to reveal");
        CardInstance s = d.hand(SECRETS, 0);
        d.activate(0, life);
        var q = (PendingDecision.SelectCards) d.decision();
        assertFalse(d.submit(0, new Action.Select(List.of(dm.uid, elf.uid))).accepted(), "one of each");
        d.activate(0, life);
        q = (PendingDecision.SelectCards) d.decision();
        d.ok(q.player(), new Action.Select(List.of(dm.uid, s.uid)));
        if (d.decision() instanceof PendingDecision.SelectCards t) d.ok(t.player(), new Action.Select(List.of(elf.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, elf));
        assertEquals(BattlePosition.FACE_UP_ATTACK, now(d, elf).position());
        assertEquals(ZoneType.BANISHED, zone(d, dm));
        assertEquals(11, level(d, elf));
        d.e.state().moveCard(now(d, life), ZoneType.GRAVEYARD, 0, -1);
        assertEquals(4, level(d, elf));
    }

    @Test
    void lifeImpossibleWithASingleSpellcaster() {
        RealDuel d = main();
        d.grave("Dark Magician", 0);
        d.hand(SECRETS, 0);
        assertFalse(d.canUse(0, d.hand(LIFE, 0)));
    }

    @Test
    void wisdomProtectsFromSpells() {
        RealDuel d = main();
        CardInstance elf = d.monster("Gemini Elf", 0);
        d.activate(0, d.hand(WISDOM, 0), "wise_spells", elf);
        d.passAll();
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, elf));
    }

    @Test
    void wisdomProtectsFromTraps() {
        RealDuel d = turn(2);
        CardInstance elf = d.monster("Gemini Elf", 0);
        CardInstance attacker = d.monster("Dark Magician", 1);
        CardInstance force = d.setCard("Mirror Force", 0);
        CardInstance wisdom = d.setCard(WISDOM, 1);
        attack(d, attacker, elf);
        d.ok(1, new Action.Pass());
        d.activate(0, force);
        d.activate(1, wisdom, "wise_traps", attacker);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, attacker));
    }

    @Test
    void libraryRevealsThreeAndLocksOtherSpells() {
        RealDuel d = main();
        CardInstance a = onDeck(d, SECRETS, 0), b = onDeck(d, POWER, 0);
        onDeck(d, POWER, 0);
        CardInstance lib = d.hand(LIBRARY, 0);
        assertFalse(d.canUse(0, lib), "only two different names");
        CardInstance c = onDeck(d, WISDOM, 0);
        d.activate(0, lib);
        d.passThenPick(a, b, c);
        d.settle();
        assertEquals(1, d.handSize(0));
        assertTrue(inHand(d, 0, SECRETS) || inHand(d, 0, POWER) || inHand(d, 0, WISDOM));
        CardInstance pot = d.hand("Pot of Greed", 0);
        assertFalse(d.canUse(0, pot));
        CardInstance book = d.hand(SECRETS, 0);
        onDeck(d, LIFE, 0);
        assertTrue(d.canUse(0, book));
    }

    @Test
    void libraryImpossibleAfterAnotherSpellOrWithSpellbookInGrave() {
        RealDuel d = main();
        onDeck(d, SECRETS, 0);
        onDeck(d, POWER, 0);
        onDeck(d, WISDOM, 0);
        CardInstance lib = d.hand(LIBRARY, 0);
        d.activate(0, d.hand("Pot of Greed", 0));
        d.passAll();
        assertFalse(d.canUse(0, lib));
        d = main();
        onDeck(d, SECRETS, 0);
        onDeck(d, POWER, 0);
        onDeck(d, WISDOM, 0);
        d.grave(LIFE, 0);
        assertFalse(d.canUse(0, d.hand(LIBRARY, 0)));
    }

    // ---------------------------------------------------------------- Xyz

    @Test
    void alchemicGainsAtkAndSetsASpellInEndPhase() {
        RealDuel d = main();
        CardInstance x = xyz(d, "Alchemic Magician", d.monster("Gemini Elf", 0), d.monster("Gemini Elf", 0), d.monster("Gemini Elf", 0));
        d.grave("Pot of Greed", 0);
        d.grave("Dark Hole", 0);
        assertEquals(1900, d.atk(x));
        CardInstance junk = d.hand("Beaver Warrior", 0);
        CardInstance spell = onDeck(d, "Mystical Space Typhoon", 0);
        CardInstance unit = now(d, x).overlayUnits().getFirst();
        d.toTrigger(x);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertEquals(Phase.END, d.e.state().phase());
        d.ok(0, new Action.Activate(x.uid, t.trigger().effectKey(), List.of()));
        pick(d, unit, junk);
        pick(d, spell);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, spell));
        assertFalse(now(d, spell).isFaceUp());
        assertEquals(ZoneType.GRAVEYARD, zone(d, junk));
        assertEquals(2, now(d, x).overlayUnits().size());
    }

    @Test
    void shockMasterLocksTheDeclaredTypeUntilEndOfOpponentTurn() {
        for (int kind = 0; kind < 3; kind++) {
            RealDuel d = main();
            CardInstance x = xyz(d, "Number 16: Shock Master", d.monster("Gemini Elf", 0), d.monster("Gemini Elf", 0), d.monster("Gemini Elf", 0));
            CardInstance unit = now(d, x).overlayUnits().getFirst();
            d.activate(0, x);
            d.ok(0, new Action.Select(List.of(unit.uid)));
            d.ok(0, new Action.Select(List.of(kind)));
            d.passAll();
            CardInstance pot = d.hand("Pot of Greed", 1);
            CardInstance trap = d.setCard("Trap Hole", 0);
            d.endTurn();
            assertEquals(kind != 1, d.canUse(1, pot), "kind " + kind);
            CardInstance summon = d.hand("Gemini Elf", 1);
            normal(d, 1, summon);
            assertEquals(kind != 2, d.canUse(0, trap), "kind " + kind);
            d.settle();
            d.endTurn();
            assertTrue(d.canUse(0, d.hand("Pot of Greed", 0)), "lock over");
        }
    }

    @Test
    void shockMasterStopsMonsterEffects() {
        RealDuel d = main();
        CardInstance x = xyz(d, "Number 16: Shock Master", d.monster("Gemini Elf", 0), d.monster("Gemini Elf", 0), d.monster("Gemini Elf", 0));
        CardInstance charioteer = d.monster("Charioteer of Prophecy", 0);
        d.grave("Dark Magician", 0);
        d.hand(SECRETS, 0);
        CardInstance unit = now(d, x).overlayUnits().getFirst();
        d.activate(0, x);
        d.ok(0, new Action.Select(List.of(unit.uid)));
        d.ok(0, new Action.Select(List.of(0)));
        d.passAll();
        assertFalse(d.canUse(0, charioteer));
    }

    @Test
    void albverdichWeakensNonEarth() {
        RealDuel d = main();
        CardInstance x = xyz(d, "Fairy King Albverdich", d.monster("Gemini Elf", 0), d.monster("Gemini Elf", 0));
        CardInstance dm = d.monster("Dark Magician", 1), elf = d.monster("Gemini Elf", 1);
        CardInstance unit = now(d, x).overlayUnits().getFirst();
        use(d, 0, x, "weaken", List.of(), unit);
        assertEquals(2000, d.atk(dm));
        assertEquals(1900, d.atk(elf));
        assertEquals(2300, d.atk(x));
    }

    @Test
    void merrowgeistShufflesTheVictim() {
        for (boolean yes : new boolean[]{true, false}) {
            RealDuel d = turn(1);
            CardInstance x = xyz(d, "Evigishki Merrowgeist", d.monster("Gemini Elf", 0), d.monster("Gemini Elf", 0));
            d.advanceTo(3, Phase.MAIN1);
            CardInstance victim = d.monster("Sangan", 1);
            attack(d, x, victim);
            d.toTrigger(x);
            var t = (PendingDecision.PlaceTrigger) d.decision();
            assertEquals(0, t.player());
            if (yes) {
                d.ok(0, new Action.Activate(x.uid, t.trigger().effectKey(), List.of()));
                pick(d, now(d, x).overlayUnits().getFirst());
            } else d.ok(0, new Action.Pass());
            d.settle();
            assertEquals(yes ? 1 : 2, now(d, x).overlayUnits().size());
            assertEquals(yes ? 0 : 1, d.e.state().player(1).graveyard().stream().filter(c -> c.data.name().equals("Sangan")).count());
            if (yes) assertTrue(d.e.state().player(1).deck().stream().anyMatch(c -> c.data.name().equals("Sangan")));
        }
    }

    // ---------------------------------------------------------------- others

    @Test
    void ecoReturnsTheDamageAndStopsFurtherEffectDamage() {
        RealDuel d = main();
        CardInstance eco = d.hand("Eco, Mystical Spirit of the Forest", 0);
        d.endTurn();
        CardInstance hinotama = d.hand("Hinotama", 1);
        d.activate(1, hinotama);
        fire(d, eco);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, eco));
        assertEquals(7500, d.lp(0));
        assertEquals(7500, d.lp(1));
        d.activate(1, d.hand("Hinotama", 1));
        d.settle();
        assertEquals(7500, d.lp(0));
    }

    @Test
    void catapultZoneSendsARockInsteadOncePerTurn() {
        RealDuel d = turn(2);
        CardInstance elf = d.monster("Gemini Elf", 0, DEF);
        CardInstance other = d.monster("Beaver Warrior", 0, DEF);
        TdgsKit.field(d, "Catapult Zone", 0);
        CardInstance rock = onDeck(d, "Giant Soldier of Stone", 0);
        onDeck(d, "Giant Soldier of Stone", 0);
        CardInstance attacker = d.monster("Dark Magician", 1), second = d.monster("Dark Magician", 1);
        attack(d, attacker, elf);
        var q = untilQuestion(d);
        d.ok(0, new Action.Select(List.of(rock.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, elf));
        assertEquals(ZoneType.GRAVEYARD, zone(d, rock));
        attack(d, second, other);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, other), "once per turn");
    }

    @Test
    void fuzz() {
        String[] focus = {"Spellbook Magician of Prophecy", "Amores of Prophecy", "Temperance of Prophecy", "Strength of Prophecy",
                "Charioteer of Prophecy", "High Priestess of Prophecy", SECRETS, POWER, LIFE, WISDOM, LIBRARY, "Prophecy Destroyer",
                "Eco, Mystical Spirit of the Forest", "Impenetrable Attack", "Catapult Zone", "Generation Force", "Giant Soldier of Stone",
                "Gemini Elf", "Dark Magician", "Hinotama", "Dark Hole", "Mirror Force", "Mystical Space Typhoon", "Monster Reborn"};
        String[] extra = {"Hierophant of Prophecy", "Alchemic Magician", "Number 16: Shock Master", "Fairy King Albverdich", "Evigishki Merrowgeist"};
        FocusFuzzTest.run(300, 4200, rng -> {
            java.util.List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(focus[rng.nextInt(focus.length)]).id());
            return new com.ygocraft.engine.DuelDeck(ids, Arrays.stream(extra).map(n -> RealDuel.card(n).id()).toList());
        });
    }

    @Test
    void generationForceSearchesAnXyzCard() {
        RealDuel d = main();
        CardInstance g = d.hand("Generation Force", 0);
        CardInstance energy = onDeck(d, "Xyz Energy", 0);
        assertFalse(d.canUse(0, g), "no Xyz monster");
        xyz(d, "Fairy King Albverdich", d.monster("Gemini Elf", 0), d.monster("Gemini Elf", 0));
        d.activate(0, g);
        d.passThenPick(energy);
        d.settle();
        assertTrue(inHand(d, 0, "Xyz Energy"));
    }

    @Test
    void impenetrableAttackProtectsAMonster() {
        RealDuel d = turn(2);
        CardInstance elf = d.monster("Gemini Elf", 0);
        CardInstance trap = d.setCard("Impenetrable Attack", 0);
        CardInstance attacker = d.monster("Dark Magician", 1);
        attack(d, attacker, elf);
        d.activate(0, trap, "wall_monster", elf);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, elf));
        assertEquals(7400, d.lp(0), "battle damage still taken");
    }

    @Test
    void impenetrableAttackNegatesBattleDamage() {
        RealDuel d = turn(2);
        CardInstance trap = d.setCard("Impenetrable Attack", 0);
        CardInstance attacker = d.monster("Dark Magician", 1);
        attack(d, attacker, null);
        d.activate(0, trap, "wall_damage");
        d.passAll();
        d.settle();
        assertEquals(8000, d.lp(0));
    }
}
