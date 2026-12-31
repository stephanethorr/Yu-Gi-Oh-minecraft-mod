package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.DueaATest.*;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** BOSH lot A. */
class BoshATest {

    /** Choisit {@code cards} aux questions de résolution. */
    static void choose(RealDuel d, CardInstance... cards) { finish(d, cards); }

    @Test
    void nobledragonDestroyedAloneAndSummonsItselfFromHandAndGrave() {
        RealDuel d = main();
        CardInstance noble = d.hand("Nobledragon Magician", 0);
        d.ok(0, new Action.ActivatePendulumScale(noble.uid, LEFT));
        d.settle();
        assertNotEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, noble), "détruit sans « Magician » en face");

        d = main();
        CardInstance odd = d.monster("Odd-Eyes Pendulum Dragon", 0);
        CardInstance hand = d.hand("Nobledragon Magician", 0);
        d.activate(0, hand, odd);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, hand));
        assertEquals(4, d.e.effectiveLevel(now(d, odd)));
        CardInstance grave = d.grave("Nobledragon Magician", 0);
        d.assertNeverOffered(0, grave);   // plus de « Odd-Eyes » de Niveau 7+
        d = main();
        odd = d.monster("Odd-Eyes Pendulum Dragon", 0);
        grave = d.grave("Nobledragon Magician", 0);
        assertTrue(d.offer(0, grave, "grave_noble").isPresent());
        d.activate(0, grave, "grave_noble", odd);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, grave));
    }

    @Test
    void nobledragonAsSynchroMaterial() {
        RealDuel d = main();
        CardInstance noble = d.monster("Nobledragon Magician", 0), wolf = d.monster("Cyber Dragon", 0);
        CardInstance stardust = extra(d, "Stardust Dragon", 0);
        d.synchro(0, stardust, noble, wolf);
        d.settle();
        List<CardInstance> deck = d.e.state().player(0).deck();
        assertEquals(noble.data.name(), deck.getLast().data.name(), "autre Matériel non « Odd-Eyes » : au-dessous du Deck");

        d = main();
        noble = d.monster("Nobledragon Magician", 0);
        CardInstance other = d.monster("Gemini Elf", 0);
        CardInstance notDragon = extra(d, "Goyo Guardian", 0);
        assertFalse(d.submit(0, SynchroTest.summonOf(notDragon, noble, other)).accepted(), "Synchro non Dragon refusé");
    }

    @Test
    void oafdragonBothEffects() {
        RealDuel d = main();
        scale(d, 0, "Timegazer Magician", RIGHT);
        CardInstance oaf = d.hand("Oafdragon Magician", 0);
        d.ok(0, new Action.ActivatePendulumScale(oaf.uid, LEFT));
        d.settle();
        CardInstance up = extra(d, "Stargazer Magician", 0);
        up.setFaceUp(true);
        assertTrue(d.offer(0, oaf, "pend_recall").isPresent());
        d.activate(0, oaf, "pend_recall");
        choose(d, up);
        assertEquals(ZoneType.HAND, zone(d, up));

        d = main();
        CardInstance odd = d.grave("Odd-Eyes Pendulum Dragon", 0);
        CardInstance self = d.grave("Oafdragon Magician", 0);
        CardInstance summoned = d.hand("Oafdragon Magician", 0);
        normal(d, 0, summoned, d.monster("Beaver Warrior", 0));
        d.toTrigger(summoned);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertFalse(t.trigger().targetCandidates().contains(self.uid), "sauf « Oafdragon Magician »");
        fire(d, summoned, odd);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, odd));
    }

    @Test
    void skyIrisProtectsScalesAndSearches() {
        RealDuel d = main();
        CardInstance iris = d.hand("Sky Iris", 0);
        d.activate(0, iris);
        d.settle();
        CardInstance time = scale(d, 0, "Timegazer Magician", RIGHT);
        CardInstance mine = d.monster("Beaver Warrior", 0);
        CardInstance found = onDeck(d, "Odd-Eyes Pendulum Dragon", 0);
        assertTrue(d.offer(0, iris, "iris").isPresent());
        d.activate(0, iris, "iris", mine);
        choose(d, found);
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
        assertEquals(ZoneType.HAND, zone(d, found));
        assertTrue(d.offer(0, iris, "iris").isEmpty(), "1 fois par tour");
        CardInstance mst = d.setCard("Mystical Space Typhoon", 1);
        d.endTurn();
        var offered = d.offer(1, mst).orElseThrow();
        assertTrue(offered.targetCandidates().contains(iris.uid));
        assertFalse(offered.targetCandidates().contains(time.uid), "Échelle non ciblable");
    }

    @Test
    void pendulumCallSearchesAndShieldsScales() {
        RealDuel d = main();
        CardInstance call = d.hand("Pendulum Call", 0), cost = d.hand("Beaver Warrior", 0);
        CardInstance a = onDeck(d, "Stargazer Magician", 0), b = onDeck(d, "Timegazer Magician", 0);
        d.activate(0, call);
        for (int i = 0; i < 6 && d.decision() instanceof PendingDecision.SelectCards q; i++)
            d.ok(q.player(), new Action.Select(q.candidates().contains(cost.uid) ? List.of(cost.uid)
                    : q.candidates().contains(a.uid) ? List.of(a.uid) : List.of(b.uid)));
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, a));
        assertEquals(ZoneType.HAND, zone(d, b));
        assertEquals(ZoneType.GRAVEYARD, zone(d, cost));
        d.ok(0, new Action.ActivatePendulumScale(a.uid, LEFT));
        d.settle();
        d.ok(0, new Action.ActivatePendulumScale(b.uid, RIGHT));
        d.settle();
        CardInstance heavy = d.hand("Heavy Storm", 0);
        d.activate(0, heavy);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, a), "protégés contre la destruction par effet");
        CardInstance second = d.hand("Pendulum Call", 0);
        d.hand("Beaver Warrior", 0);
        onDeck(d, "Stargazer Magician", 0);
        onDeck(d, "Timegazer Magician", 0);
        d.assertNeverOffered(0, second);
    }

    @Test
    void meteorburstSummonsAScaleAndSilencesInBattle() {
        RealDuel d = main();
        CardInstance time = scale(d, 0, "Timegazer Magician", RIGHT);
        CardInstance tuner = d.monster("Nobledragon Magician", 0), other = d.monster("Gemini Elf", 0);
        CardInstance meteor = extra(d, "Odd-Eyes Meteorburst Dragon", 0);
        d.synchro(0, meteor, tuner, other);
        fire(d, meteor, time);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, time));

        d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance m = d.monster("Odd-Eyes Meteorburst Dragon", 0);
        CardInstance enemy = d.monster("Breaker the Magical Warrior", 1);
        d.toBattle(3);
        assertFalse(d.canUse(1, enemy));
    }

    @Test
    void absoluteDragonNegatesAndLeavesASuccessor() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance abs = d.monster("Odd-Eyes Absolute Dragon", 0);
        CardInstance mat = d.hand("Beaver Warrior", 0);
        d.e.state().moveCard(mat, ZoneType.OVERLAY, 0, abs.uid);
        CardInstance odd = d.grave("Odd-Eyes Pendulum Dragon", 0);
        CardInstance attacker = d.monster("Summoned Skull", 1);
        attack(d, attacker, abs);
        fire(d, abs);
        choose(d, odd);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, odd));
        assertEquals(8000, d.lp(0));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, abs));
    }

    @Test
    void absoluteDragonSuccessorOnlyIfXyzSummoned() {
        RealDuel d = main();
        CardInstance abs = extra(d, "Odd-Eyes Absolute Dragon", 0);
        CardInstance next = extra(d, "Odd-Eyes Rebellion Dragon", 0);
        CardInstance odd2 = d.monster("Red-Eyes Black Dragon", 0), odd3 = d.monster("Red-Eyes Black Dragon", 0);
        procedure(d, 0, abs, odd2, odd3);
        d.settle();
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        d.toTrigger(abs);
        fire(d, abs);
        d.passAll();
        choose(d, next);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, next));
    }

    @Test
    void masterPendulumDestroysOnce() {
        RealDuel d = main();
        CardInstance master = scale(d, 0, "Master Pendulum, the Dracoslayer", LEFT);
        CardInstance time = scale(d, 1, "Timegazer Magician", RIGHT);
        d.activate(0, master, time);
        d.settle();
        assertNotEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, time));
        assertTrue(d.offer(0, master, "pend_slay").isEmpty(), "une seule fois");
    }

    @Test
    void gravityDragonBouncesAndTaxes() {
        RealDuel d = main();
        CardInstance advent = d.hand("Odd-Eyes Advent", 0), gravity = d.hand("Odd-Eyes Gravity Dragon", 0);
        CardInstance t1 = d.hand("Odd-Eyes Pendulum Dragon", 0);
        CardInstance set = d.setCard("Mystical Space Typhoon", 1);
        d.activate(0, advent);
        choose(d, gravity, t1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gravity));
        fire(d, gravity);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, set));
        CardInstance pot = d.hand("Pot of Greed", 1);
        d.endTurn();
        d.activate(1, pot);
        d.settle();
        assertEquals(7500, d.lp(1));
        d.e.state().setLifePoints(1, 400);
        CardInstance pot2 = d.hand("Pot of Greed", 1);
        assertFalse(d.canUse(1, pot2), "ne peut pas payer");
        CardInstance solemn = d.setCard("Seven Tools of the Bandit", 1), trap = d.setCard("Mirror Force", 0);
        d.e.state().setLifePoints(1, 1200);                        // 500 de taxe + 1000 de coût : trop
        assertFalse(d.canUse(1, solemn));
    }

    @Test
    void adventUsesExtraDeckWhenOutnumberedAndSummonsFromGrave() {
        RealDuel d = main();
        d.monster("Beaver Warrior", 1);
        d.monster("Beaver Warrior", 1);
        CardInstance advent = d.hand("Odd-Eyes Advent", 0), gravity = d.grave("Odd-Eyes Gravity Dragon", 0);
        CardInstance ex = extra(d, "Odd-Eyes Pendulum Dragon", 0);
        d.activate(0, advent);
        choose(d, gravity, ex);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gravity));
        assertEquals(ZoneType.GRAVEYARD, zone(d, ex));

        d = main();
        d.hand("Odd-Eyes Advent", 0);
        CardInstance advent2 = d.hand("Odd-Eyes Advent", 0);
        d.grave("Odd-Eyes Gravity Dragon", 0);
        extra(d, "Odd-Eyes Pendulum Dragon", 0);
        assertFalse(d.canUse(0, advent2), "l'adversaire ne contrôle pas 2 monstres");
    }

    @Test
    void pendulumStormAndReborn() {
        RealDuel d = main();
        CardInstance mine = scale(d, 0, "Timegazer Magician", LEFT), theirs = scale(d, 1, "Stargazer Magician", RIGHT);
        CardInstance back = d.setCard("Mystical Space Typhoon", 1);
        CardInstance storm = d.hand("Pendulum Storm", 0);
        d.activate(0, storm);
        choose(d, back);
        assertNotEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, mine));
        assertNotEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, theirs));
        assertEquals(ZoneType.GRAVEYARD, zone(d, back));
        CardInstance again = d.hand("Pendulum Storm", 0);
        assertFalse(d.canUse(0, again), "aucune Échelle");
        CardInstance reborn = d.setCard("Pendulum Reborn", 0);
        assertTrue(mine.isFaceUp());
        d.activate(0, reborn);
        choose(d, now(d, mine));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine));
    }

    @Test
    void pendulumSorcererCheersAndTrades() {
        RealDuel d = main();
        CardInstance sorc = d.hand("Performapal Pendulum Sorcerer", 0), fodder = d.monster("Beaver Warrior", 0);
        CardInstance found = onDeck(d, "Performapal Kaleidoscorp", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.e.state().moveCard(sorc, ZoneType.GRAVEYARD, 0, -1);
        d.activate(0, reborn, sorc);
        d.passAll();
        fire(d, sorc, fodder);
        choose(d, found);
        assertEquals(ZoneType.GRAVEYARD, zone(d, fodder));
        assertEquals(ZoneType.HAND, zone(d, found));

        d = main();
        scale(d, 0, "Performapal Pendulum Sorcerer", LEFT);
        scale(d, 0, "Flash Knight", RIGHT);
        CardInstance turnToad = d.hand("Performapal Kaleidoscorp", 0);
        d.ok(0, new Action.PendulumSummon(List.of(turnToad.uid)));
        d.settle();
        assertEquals(turnToad.data.monster().atk() + 1000, d.atk(turnToad));
    }

    @Test
    void rafflesiaCopiesATrapHole() {
        RealDuel d = main();
        CardInstance raff = d.monster("Traptrix Rafflesia", 0);
        CardInstance mat = d.hand("Beaver Warrior", 0);
        d.e.state().moveCard(mat, ZoneType.OVERLAY, 0, raff.uid);
        CardInstance sister = d.monster("Traptrix Myrmeleo", 0);
        CardInstance hole = onDeck(d, "Bottomless Trap Hole", 0);
        assertFalse(d.canUse(0, raff), "aucune Invocation à laquelle répondre");
        d.endTurn();
        CardInstance skull = d.hand("Gemini Elf", 1);
        normal(d, 1, skull);
        d.windowFor(0);
        assertTrue(d.canUse(0, raff));
        d.activate(0, raff);
        for (int i = 0; i < 6 && d.decision() instanceof PendingDecision.SelectCards q; i++)
            d.ok(q.player(), new Action.Select(q.candidates().contains(mat.uid) ? List.of(mat.uid, hole.uid)
                    : List.of(q.candidates().getFirst())));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, hole));
        assertEquals(ZoneType.BANISHED, zone(d, skull));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, raff), "Rafflesia reste");
        d.settle();
        CardInstance hole2 = d.hand("Dark Hole", 1);
        d.activate(1, hole2);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, sister), "protégée par Rafflesia");
    }

    @Test
    void cyberInfinityXyzOnNovaAbsorbsAndNegates() {
        RealDuel d = main();
        CardInstance nova = d.monster("Cyber Dragon Nova", 0);
        CardInstance inf = extra(d, "Cyber Dragon Infinity", 0);
        procedure(d, 0, inf, nova);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, inf));
        assertEquals(2100 + 200, d.atk(inf));
        CardInstance foe = d.monster("Summoned Skull", 1);
        d.activate(0, inf, "absorb", foe);
        d.settle();
        assertEquals(ZoneType.OVERLAY, zone(d, foe));
        assertEquals(2500, d.atk(inf));
        CardInstance pot = d.hand("Pot of Greed", 0);
        d.activate(0, pot);
        d.windowFor(0);
        d.activate(0, inf, "negate");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, pot));
        assertEquals(0, d.handSize(0));

        d = main();
        CardInstance three = extra(d, "Cyber Dragon Infinity", 0);
        CardInstance x = d.monster("Cyber Dragon Core", 0);
        assertFalse(tryProcedure(d, 0, three, x), "3 Niveau 6 requis");
    }

    @Test
    void timebreakerGuardsOncePerTurnAndSlipsAway() {
        RealDuel d = main();
        scale(d, 1, "Timebreaker Magician", LEFT);
        CardInstance a = d.monster("Stargazer Magician", 1), b = d.monster("Timegazer Magician", 1);
        CardInstance down = d.monster("Flash Knight", 1, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a), "détruits ensemble : tous protégés");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
        assertNotEquals(ZoneType.MONSTER_ZONE, zone(d, down), "face verso : pas protégé");
        CardInstance late = d.monster("Flash Knight", 1);
        CardInstance again = d.hand("Dark Hole", 0);
        d.activate(0, again);
        d.settle();
        assertNotEquals(ZoneType.MONSTER_ZONE, zone(d, a), "une seule fois par monstre");
        assertNotEquals(ZoneType.MONSTER_ZONE, zone(d, b));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, late), "chaque Pendule a sa protection");

        d = main();
        CardInstance tb = d.monster("Timebreaker Magician", 0), foe = d.monster("Summoned Skull", 1);
        d.activate(0, tb, foe);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, tb));
        assertEquals(ZoneType.BANISHED, zone(d, foe));
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, tb));
    }

    @Test
    void timebreakerDoublesWhenPendulumSummonedAloneFromHand() {
        RealDuel d = main();
        scale(d, 0, "Stargazer Magician", LEFT);
        scale(d, 0, "Timegazer Magician", RIGHT);
        CardInstance tb = d.hand("Timebreaker Magician", 0);
        d.ok(0, new Action.PendulumSummon(List.of(tb.uid)));
        fire(d, tb);
        d.settle();
        assertEquals(2800, d.atk(tb));
    }

    @Test
    void beaconRevivesEquipsAndBanishes() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance other = d.monster("Summoned Skull", 0);
        CardInstance a = d.grave("Blue-Eyes White Dragon", 0);
        d.grave("Blue-Eyes White Dragon", 0);
        CardInstance beacon = d.hand("Beacon of White", 0);
        assertFalse(d.canUse(0, beacon), "moins de 3");
        d.grave("Blue-Eyes White Dragon", 0);
        d.activate(0, beacon, a);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(other.uid, Action.DeclareAttack.DIRECT)).accepted());
        for (int i = 0; i < 2; i++) {
            d.ok(0, new Action.DeclareAttack(a.uid, Action.DeclareAttack.DIRECT));
            d.settle();
        }
        assertFalse(d.submit(0, new Action.DeclareAttack(a.uid, Action.DeclareAttack.DIRECT)).accepted(), "2 « Blue-Eyes » restants");
        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, beacon);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, a));
    }

    @Test
    void deskbot007() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance bot = d.monster("Deskbot 007", 0), other = d.monster("Deskbot 005", 0);
        d.grave("Deskbot 001", 0);
        assertEquals(1000, d.atk(bot));
        CardInstance foe = d.monster("Summoned Skull", 1, BattlePosition.FACE_UP_DEFENSE);
        CardInstance beast = d.monster("Gemini Elf", 1);
        d.endTurn();
        d.toBattle(4);
        assertFalse(d.submit(1, new Action.DeclareAttack(beast.uid, other.uid)).accepted(), "l'autre Deskbot est protégé");
        assertTrue(d.submit(1, new Action.DeclareAttack(beast.uid, bot.uid)).accepted());

        d = main();
        scale(d, 0, "Deskbot 007", LEFT);
        scale(d, 0, "Stargazer Magician", RIGHT);
        CardInstance knight = d.hand("Flash Knight", 0);
        assertFalse(d.submit(0, new Action.PendulumSummon(List.of(knight.uid))).accepted());
    }

    @Test
    void tuningMagician() {
        RealDuel d = main();
        scale(d, 0, "Stargazer Magician", LEFT);
        CardInstance tune = d.hand("Tuning Magician", 0);
        assertFalse(d.canUse(0, tune), "une seule « Magician »");
        scale(d, 0, "Timegazer Magician", RIGHT);
        d.activate(0, tune);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, tune));
        assertEquals(8400, d.lp(1));
        assertEquals(7600, d.lp(0));
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, tune));
        CardInstance grave = d.grave("Tuning Magician", 0);
        assertFalse(d.canUse(0, grave), "1 fois par tour");
        d.endTurn();
        d.endTurn();
        assertTrue(d.offer(0, grave, "grave_chord#grave").isPresent());
    }

    @Test
    void blackIllusion() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance dm = d.monster("Dark Magician", 0), weak = d.monster("Summoned Skull", 0);
        CardInstance trap = d.setCard("Black Illusion", 0);
        CardInstance hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.windowFor(0);
        d.activate(0, trap);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dm), "non affecté");
        assertNotEquals(ZoneType.MONSTER_ZONE, zone(d, weak), "pas Magicien");
    }

    @Test
    void limitsAndRefusals() {
        RealDuel d = main();                                        // Cyber Infinity : 1 fois par tour par Nova, Matériels transférés
        CardInstance nova = d.monster("Cyber Dragon Nova", 0), nova2 = d.monster("Cyber Dragon Nova", 0);
        CardInstance mat = d.hand("Beaver Warrior", 0);
        d.e.state().moveCard(mat, ZoneType.OVERLAY, 0, nova.uid);
        CardInstance inf = extra(d, "Cyber Dragon Infinity", 0), inf2 = extra(d, "Cyber Dragon Infinity", 0);
        procedure(d, 0, inf, nova);
        d.settle();
        assertEquals(2100 + 400, d.atk(inf), "Nova + son Matériel");
        assertFalse(tryProcedure(d, 0, inf2, nova2), "1 fois par tour");

        d = main();                                                 // Pendulum Call après un Effet Pendule « Magician »
        CardInstance oaf = scale(d, 0, "Oafdragon Magician", LEFT);
        scale(d, 0, "Timegazer Magician", RIGHT);
        CardInstance up = extra(d, "Stargazer Magician", 0);
        up.setFaceUp(true);
        CardInstance call = d.hand("Pendulum Call", 0);
        d.hand("Beaver Warrior", 0);
        onDeck(d, "Stargazer Magician", 0);
        onDeck(d, "Timegazer Magician", 0);
        assertTrue(d.canUse(0, call));
        d.activate(0, oaf, "pend_recall");
        choose(d, up);
        assertFalse(d.canUse(0, call));

        d = main();                                                 // Advent : pas de Sacrifice inutile, 1 par tour
        CardInstance advent = d.hand("Odd-Eyes Advent", 0), gravity = d.hand("Odd-Eyes Gravity Dragon", 0);
        d.hand("Performapal Kaleidoscorp", 0);
        assertFalse(d.canUse(0, advent), "Niveau 6 < 7");
        d.hand("Odd-Eyes Pendulum Dragon", 0);
        d.hand("Odd-Eyes Advent", 0);
        d.activate(0, advent);
        choose(d, gravity);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gravity));

        d = main();                                                 // Absolute posé sans Invocation Xyz : pas de successeur
        CardInstance abs = d.monster("Odd-Eyes Absolute Dragon", 0);
        extra(d, "Odd-Eyes Rebellion Dragon", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger);
        assertEquals(ZoneType.GRAVEYARD, zone(d, abs));

        d = turn(3);                                                // Meteorburst ne peut plus attaquer après son effet
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance time = scale(d, 0, "Timegazer Magician", RIGHT);
        CardInstance tuner = d.monster("Nobledragon Magician", 0), other = d.monster("Gemini Elf", 0);
        CardInstance odd = d.monster("Odd-Eyes Pendulum Dragon", 0);
        CardInstance meteor = extra(d, "Odd-Eyes Meteorburst Dragon", 0);
        d.synchro(0, meteor, tuner, other);
        fire(d, meteor, time);
        d.settle();
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(meteor.uid, Action.DeclareAttack.DIRECT)).accepted());

        d = turn(3);                                                // Beacon sans « Blue-Eyes » au Cimetière : 1 attaque
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance a = d.grave("Blue-Eyes White Dragon", 0);
        CardInstance b = d.grave("Blue-Eyes White Dragon", 0), c = d.grave("Blue-Eyes White Dragon", 0);
        CardInstance beacon = d.hand("Beacon of White", 0);
        d.activate(0, beacon, a);
        d.settle();
        d.e.state().moveCard(b, ZoneType.DECK, 0, -1);
        d.e.state().moveCard(c, ZoneType.DECK, 0, -1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(a.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertFalse(d.submit(0, new Action.DeclareAttack(a.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void blackIllusionNegatesEffectsAndProtectsInBattle() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance breaker = d.monster("Dark Magician", 0);
        CardInstance trap = d.setCard("Black Illusion", 0);
        CardInstance big = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(big.uid, breaker.uid));
        d.windowFor(0);
        d.activate(0, trap);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, breaker));
        assertEquals(7500, d.lp(0));
    }

    @Test
    void alLumirajDrains() {
        RealDuel d = main();
        CardInstance al = d.monster("Al-Lumi'raj", 0), skull = d.monster("Summoned Skull", 1);
        assertEquals(1600 - 900, d.atk(al));
        assertEquals(2500 - 1800, d.atk(skull));
    }
}
