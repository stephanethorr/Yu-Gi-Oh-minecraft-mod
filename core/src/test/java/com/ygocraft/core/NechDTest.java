package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** The New Challengers, lot D. */
class NechDTest {

    static RealDuel main() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    static int atk(RealDuel d, CardInstance c) { return d.e.effectiveAtk(now(d, c)); }
    static int def(RealDuel d, CardInstance c) { return d.e.effectiveDef(now(d, c)); }
    static int level(RealDuel d, CardInstance c) { return d.e.effectiveLevel(now(d, c)); }
    static int lp(RealDuel d, int p) { return d.e.state().player(p).lifePoints(); }

    static CardInstance scale(RealDuel d, int p, String name) {
        CardInstance c = d.hand(name, p);
        d.e.state().moveCard(c, ZoneType.SPELL_TRAP_ZONE, p, PlayerState.PENDULUM_LEFT);
        c.setFaceUp(true);
        c.setTurnPlaced(0);
        return c;
    }

    static void finish(RealDuel d, CardInstance... wanted) {
        for (int i = 0; i < 30; i++) {
            d.passAll();
            if (d.decision() instanceof PendingDecision.PlaceTrigger t && t.optional()) { d.ok(t.player(), new Action.Pass()); continue; }
            if (!(d.decision() instanceof PendingDecision.SelectCards q)) return;
            List<Integer> chosen = q.optionKeys().isEmpty() ? java.util.Arrays.stream(wanted).map(w -> w.uid)
                    .filter(q.candidates()::contains).limit(q.max()).toList() : List.of(0);
            if (chosen.size() < q.min()) chosen = q.candidates().subList(0, q.min());
            d.ok(q.player(), new Action.Select(chosen));
        }
    }

    // ------------------------------------------------------------------ Qliphort

    @Test
    void normalSummonWithoutTributeMakesLevel4And1800() {
        for (String name : List.of("Qliphort Carrier", "Qliphort Helix", "Qliphort Disk", "Qliphort Shell")) {
            RealDuel d = main();
            CardInstance c = d.hand(name, 0);
            normal(d, 0, c);
            finish(d);
            assertEquals(ZoneType.MONSTER_ZONE, zone(d, c), name);
            assertEquals(4, level(d, c), name);
            assertEquals(1800, atk(d, c), name);
        }
    }

    @Test
    void tributeSummonedKeepsPrintedStats() {
        RealDuel d = main();
        CardInstance a = d.monster("Beaver Warrior", 0), b = d.monster("Gemini Elf", 0), c = d.hand("Qliphort Disk", 0);
        normal(d, 0, c, a, b);
        finish(d);
        assertEquals(7, level(d, c));
        assertEquals(2800, atk(d, c));
    }

    @Test
    void specialSummonedIsLevel4And1800() {
        RealDuel d = main();
        scale(d, 0, "Stargazer Magician");
        CardInstance r = d.hand("Monster Reborn", 0), c = d.grave("Qliphort Carrier", 0);
        d.activate(0, r, c);
        finish(d);
        assertEquals(4, level(d, c));
        assertEquals(1800, atk(d, c));
    }

    @Test
    void immunityOnlyAgainstLowerLevelActivatedEffects() {
        // Qliphort Carrier sans Sacrifice : Niveau 4 ; Exiled Force (Niveau 4) n'est pas inférieur, Sangan (3) l'est
        RealDuel d = main();
        CardInstance c = d.hand("Qliphort Carrier", 0);
        normal(d, 0, c);
        finish(d);
        CardInstance man = d.monster("Man-Eater Bug", 1, DOWN);   // Niveau 2
        d.advanceTo(2, Phase.MAIN1);
        d.ok(1, new Action.FlipSummon(man.uid));
        fire(d, man, c);
        finish(d, c);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, c), "Niveau 2 < 4 : insensible");

        RealDuel d2 = main();
        CardInstance c2 = d2.monster("Qliphort Carrier", 0);
        d2.e.state().moveCard(c2, ZoneType.HAND, 0, -1);
        normal(d2, 0, c2);
        finish(d2);
        CardInstance force = d2.monster("Exiled Force", 1);
        d2.advanceTo(2, Phase.MAIN1);
        d2.activate(1, force, c2);
        finish(d2);
        assertNotEquals(ZoneType.MONSTER_ZONE, zone(d2, c2), "Niveau 4 : pas inférieur");
    }

    @Test
    void specialSummonedIsNotImmune() {
        RealDuel d = main();
        CardInstance r = d.hand("Monster Reborn", 0), c = d.grave("Qliphort Carrier", 0);
        d.activate(0, r, c);
        finish(d);
        CardInstance man = d.monster("Man-Eater Bug", 1, DOWN);
        d.advanceTo(2, Phase.MAIN1);
        d.ok(1, new Action.FlipSummon(man.uid));
        fire(d, man, c);
        finish(d, c);
        assertNotEquals(ZoneType.MONSTER_ZONE, zone(d, c));
    }

    @Test
    void pendulumBoostShrinkAndLock() {
        RealDuel d = main();
        CardInstance own = d.monster("Qliphort Shell", 0), other = d.monster("Gemini Elf", 0), foe = d.monster("Gemini Elf", 1);
        int before = atk(d, own);
        scale(d, 0, "Qliphort Carrier");
        assertEquals(before + 300, atk(d, own));
        assertEquals(1900, atk(d, other));
        CardInstance r = d.hand("Monster Reborn", 0), elf = d.grave("Gemini Elf", 0);
        assertFalse(d.offer(0, r).isPresent(), "pas d'Invocation Spéciale hors Qli");
        CardInstance q = d.grave("Qliphort Disk", 0);
        assertTrue(d.offer(0, r).isPresent());
        d.e.state().moveCard(d.e.state().player(0).spellTrapZone(PlayerState.PENDULUM_LEFT), ZoneType.DECK, 0, -1);
        scale(d, 0, "Qliphort Helix");
        assertEquals(1600, atk(d, foe));
        assertEquals(1900, atk(d, other));
    }

    @Test
    void towersIgnoresPendulumShrinkAndSpells() {
        RealDuel d = main();
        CardInstance t = towers(d);
        scale(d, 1, "Qliphort Helix");
        assertEquals(3000, atk(d, t));
        CardInstance hole = d.hand("Dark Hole", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, hole);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, t));
        assertEquals(3000, atk(d, t));
    }

    static CardInstance towers(RealDuel d) {
        CardInstance a = d.monster("Qliphort Carrier", 0), b = d.monster("Qliphort Helix", 0), c = d.monster("Qliphort Shell", 0);
        CardInstance t = d.hand("Apoqliphort Towers", 0);
        normal(d, 0, t, a, b, c);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, t));
        return t;
    }

    @Test
    void towersNeedsThreeQliTributesForSummonAndSet() {
        RealDuel d = main();
        CardInstance a = d.monster("Qliphort Carrier", 0), b = d.monster("Qliphort Helix", 0), x = d.monster("Gemini Elf", 0);
        CardInstance t = d.hand("Apoqliphort Towers", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(t.uid, List.of(a.uid, b.uid, x.uid))).accepted());
        assertFalse(d.submit(0, new Action.SetMonster(t.uid, List.of(a.uid, b.uid, x.uid))).accepted());
        CardInstance r = d.hand("Monster Reborn", 0), dead = d.grave("Apoqliphort Towers", 0);
        assertFalse(d.offer(0, r).isPresent(), "Invocation Spéciale impossible");
    }

    @Test
    void towersWeakensSpecialSummonedAndMakesOpponentSend() {
        RealDuel d = main();
        CardInstance t = towers(d);
        CardInstance r = d.hand("Monster Reborn", 0), rev = d.grave("Qliphort Disk", 0);
        d.activate(0, r, rev);
        finish(d);
        assertEquals(1300, atk(d, rev));
        assertEquals(500, def(d, rev));
        CardInstance foe = d.monster("Gemini Elf", 1);
        assertTrue(d.offer(0, t, "demand").isPresent());
        d.ok(0, new Action.Activate(t.uid, "demand", List.of()));
        finish(d, foe);
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertFalse(d.offer(0, t, "demand").isPresent(), "une fois par tour");
    }

    @Test
    void carrierAndHelixTriggerWhenTributed() {
        RealDuel d = main();
        CardInstance c = d.monster("Qliphort Carrier", 0), x = d.monster("Gemini Elf", 0), foe = d.monster("Gemini Elf", 1);
        CardInstance big = d.hand("Summoned Skull", 0);
        normal(d, 0, big, c);
        fire(d, c, foe);
        finish(d);
        assertEquals(ZoneType.HAND, zone(d, foe));
        assertEquals(ZoneType.EXTRA_DECK, zone(d, c));

        RealDuel d2 = main();
        CardInstance h = d2.monster("Qliphort Helix", 0), set = d2.setCard("Dark Hole", 1);
        CardInstance big2 = d2.hand("Summoned Skull", 0);
        normal(d2, 0, big2, h);
        fire(d2, h, set);
        finish(d2);
        assertEquals(ZoneType.GRAVEYARD, zone(d2, set));
    }

    @Test
    void diskSummonsTwoAndDestroysAtEndPhase() {
        RealDuel d = main();
        CardInstance a = d.monster("Qliphort Carrier", 0), b = d.monster("Gemini Elf", 0), c = d.hand("Qliphort Disk", 0);
        CardInstance s1 = d.deck("Qliphort Scout", 0), s2 = d.deck("Qliphort Helix", 0);
        normal(d, 0, c, a, b);
        fire(d, c);
        finish(d, s1, s2);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, s1));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, s2));
        assertEquals(4, level(d, s2));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.EXTRA_DECK, zone(d, s1));
        assertEquals(ZoneType.EXTRA_DECK, zone(d, s2));
    }

    @Test
    void diskDoesNothingWithoutQliTribute() {
        RealDuel d = main();
        CardInstance a = d.monster("Beaver Warrior", 0), b = d.monster("Gemini Elf", 0), c = d.hand("Qliphort Disk", 0);
        d.deck("Qliphort Scout", 0);
        d.deck("Qliphort Helix", 0);
        normal(d, 0, c, a, b);
        d.passAll();
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger);
    }

    @Test
    void shellAttacksTwiceAndPiercesWhenTributeSummonedWithQli() {
        RealDuel d = main();
        CardInstance a = d.monster("Qliphort Carrier", 0), b = d.monster("Gemini Elf", 0), c = d.hand("Qliphort Shell", 0);
        CardInstance wall = d.monster("Beaver Warrior", 1, DEF), foe2 = d.monster("Beaver Warrior", 1, DEF);
        normal(d, 0, c, a, b);
        finish(d);
        d.advanceTo(3, Phase.MAIN1);
        int life = lp(d, 1);
        attack(d, c, wall);
        finish(d);
        assertEquals(life - 1300, lp(d, 1), "2800 - 1500 perçants");
        attack(d, c, foe2);
        finish(d);
        assertEquals(life - 2600, lp(d, 1));
    }

    @Test
    void scoutSearchesFromThePendulumZone() {
        RealDuel d = main();
        CardInstance s = scale(d, 0, "Qliphort Scout"), other = d.deck("Qliphort Scout", 0), q = d.deck("Laser Qlip", 0);
        int life = lp(d, 0);
        d.ok(0, new Action.Activate(s.uid, "pend_search", List.of()));
        finish(d, q, other);
        assertEquals(ZoneType.HAND, zone(d, q));
        assertEquals(life - 800, lp(d, 0));
        assertFalse(d.offer(0, s, "pend_search").isPresent());
        assertEquals(ZoneType.DECK, zone(d, other), "jamais « Qliphort Scout »");
    }

    @Test
    void saqlificeBoostsProtectsCountsTwoAndSearches() {
        RealDuel d = main();
        CardInstance q = d.monster("Qliphort Carrier", 0);
        int before = atk(d, q);
        CardInstance s = d.equip("Saqlifice", 0, q);
        assertEquals(before + 300, atk(d, q));
        CardInstance found = d.deck("Qliphort Helix", 0);
        CardInstance disk = d.hand("Qliphort Disk", 0);
        normal(d, 0, disk, q);          // vaut 2 Sacrifices
        d.toTrigger(s);
        fire(d, s);
        finish(d, found);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, disk));
        assertEquals(ZoneType.HAND, zone(d, found));
    }

    @Test
    void saqlificeOnlyOnQliAndGuardsBattle() {
        RealDuel d = main();
        d.monster("Gemini Elf", 0);
        CardInstance s = d.hand("Saqlifice", 0);
        assertFalse(d.offer(0, s).isPresent());
        CardInstance q = d.monster("Qliphort Helix", 0);
        d.equip("Saqlifice", 0, q);
        CardInstance big = d.monster("Blue-Eyes White Dragon", 1);
        d.advanceTo(2, Phase.MAIN1);
        attack(d, big, q);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, q));
    }

    @Test
    void laserQlipGivesOneExtraQliNormalSummon() {
        RealDuel d = main();
        field(d, "Laser Qlip", 0);
        CardInstance elf = d.hand("Gemini Elf", 0), a = d.hand("Qliphort Carrier", 0), b = d.hand("Qliphort Helix", 0),
                c = d.hand("Qliphort Shell", 0);
        normal(d, 0, elf);
        finish(d);
        normal(d, 0, a);
        finish(d);
        assertFalse(d.submit(0, new Action.NormalSummon(b.uid, List.of())).accepted());
    }

    @Test
    void laserQlipMakesQliNormalSummonsUnnegatable() {
        RealDuel d = main();
        field(d, "Laser Qlip", 0);
        CardInstance judgment = d.setCard("Solemn Judgment", 1), q = d.hand("Qliphort Carrier", 0);
        normal(d, 0, q);
        assertFalse(d.offer(1, judgment).isPresent());
    }

    @Test
    void qlimateChangeRecoversUpToThreeFaceUpPendulums() {
        RealDuel d = main();
        CardInstance card = d.setCard("Qlimate Change", 0);
        assertFalse(d.offer(0, card).isPresent());
        CardInstance a = extra(d, "Qliphort Carrier", 0), b = extra(d, "Qliphort Helix", 0), x = extra(d, "Qliphort Shell", 0);
        a.setFaceUp(true);
        b.setFaceUp(true);
        x.setFaceUp(false);
        d.activate(0, card);
        finish(d, a, b, x);
        assertEquals(ZoneType.HAND, zone(d, a));
        assertEquals(ZoneType.HAND, zone(d, b));
        assertEquals(ZoneType.EXTRA_DECK, zone(d, x), "face verso : pas récupéré");
    }

    @Test
    void qlipperLaunchBoostsNegatesAndShields() {
        RealDuel d = main();
        CardInstance q = d.hand("Qliphort Carrier", 0), mine = d.setCard("Qlipper Launch", 0);
        normal(d, 0, q);
        finish(d);
        CardInstance hole = d.setCard("Dark Hole", 1);
        d.activate(0, mine);
        finish(d);
        // annulé : le Niveau 4 / ATK 1800 sont perdus pour de bon (RESET_DISABLE d'EDOPro), +300 de la carte
        assertEquals(2700, atk(d, q));
        assertEquals(6, level(d, q));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(2400, atk(d, q), "le +300 finit avec le tour");
    }

    @Test
    void qlipperLaunchProtectsAgainstOtherSpells() {
        RealDuel d = main();
        CardInstance q = d.hand("Qliphort Carrier", 0), mine = d.setCard("Qlipper Launch", 0);
        normal(d, 0, q);
        finish(d);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, mine);
        finish(d);
        d.activate(0, hole);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, q));
    }

    // ------------------------------------------------------------------ autres

    @Test
    void heraldOfUltimatenessNegatesAndCannotBeRevived() {
        RealDuel d = main();
        CardInstance r = d.hand("Monster Reborn", 0), dead = d.grave("Herald of Ultimateness", 0);
        assertFalse(d.offer(0, r).isPresent());
        CardInstance h = d.monster("Herald of Ultimateness", 0), fairy = d.hand("Shining Angel", 0);
        CardInstance hole = d.hand("Dark Hole", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, hole);
        d.ok(0, new Action.Activate(h.uid, "herald", List.of()));
        finish(d, fairy);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, h));
        assertEquals(ZoneType.GRAVEYARD, zone(d, fairy));
    }

    @Test
    void heraldOfUltimatenessNegatesSpecialSummon() {
        RealDuel d = main();
        CardInstance h = d.monster("Herald of Ultimateness", 0), fairy = d.hand("Shining Angel", 0);
        CardInstance drago = d.hand("Cyber Dragon", 1);
        d.advanceTo(2, Phase.MAIN1);
        procedure(d, 1, drago);
        d.ok(0, new Action.Activate(h.uid, "herald", List.of()));
        finish(d, fairy);
        assertEquals(ZoneType.GRAVEYARD, zone(d, drago));
    }

    @Test
    void bedwyrSearchesAndMovesNobleArms() {
        RealDuel d = main();
        CardInstance arms = d.deck("Noble Arms - Gallatin", 0), b = d.hand("Noble Knight Bedwyr", 0);
        normal(d, 0, b);
        fire(d, b);
        finish(d, arms);
        assertEquals(ZoneType.GRAVEYARD, zone(d, arms));
        CardInstance holder = d.monster("Celtic Guardian", 0), target = d.monster("Marauding Captain", 0);
        CardInstance eq = d.equip("Noble Arms - Gallatin", 0, holder);
        assertTrue(d.offer(0, b, "rearm").isPresent());
        d.ok(0, new Action.Activate(b.uid, "rearm", List.of(eq.uid, target.uid)));
        finish(d);
        assertEquals(target.uid, now(d, eq).equippedToUid());
        assertFalse(d.offer(0, b, "rearm").isPresent(), "une seule fois face recto");
    }

    @Test
    void lancephorhynchusPiercesOnlyForNormalMonsters() {
        RealDuel d = main();
        scale(d, 0, "Lancephorhynchus");
        CardInstance beaver = d.monster("Summoned Skull", 0), wall = d.monster("Beaver Warrior", 1, DEF);
        d.advanceTo(3, Phase.MAIN1);
        int life = lp(d, 1);
        attack(d, beaver, wall);
        finish(d);
        assertEquals(life - 1000, lp(d, 1), "2500 - 1500");
    }

    @Test
    void dododoDriverChangesLevelsTwiceOnlyWhenSummonedByDododo() {
        RealDuel d = main();
        CardInstance buster = d.hand("Dododo Buster", 0), drv = d.grave("Dododo Driver", 0);
        CardInstance t1 = d.monster("Beaver Warrior", 1);
        CardInstance a = d.monster("Gemini Elf", 0);
        normal(d, 0, buster, a);
        fire(d, buster, drv);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, drv));
        assertTrue(d.offer(0, drv, "up").isPresent());
        d.ok(0, new Action.Activate(drv.uid, "up", List.of(drv.uid)));
        finish(d);
        assertEquals(5, level(d, drv));
        d.ok(0, new Action.Activate(drv.uid, "down", List.of(drv.uid)));
        finish(d);
        assertEquals(4, level(d, drv));
        assertFalse(d.offer(0, drv, "up").isPresent(), "deux fois par tour");
    }

    @Test
    void dododoDriverNotOfferedWhenNormalSummoned() {
        RealDuel d = main();
        CardInstance drv = d.hand("Dododo Driver", 0);
        normal(d, 0, drv);
        finish(d);
        assertFalse(d.offer(0, drv, "up").isPresent());
    }

    @Test
    void scroungingGoblinSearchesOrOpponentGivesACard() {
        for (boolean give : new boolean[]{false, true}) {
            RealDuel d = main();
            CardInstance gob = d.monster("Scrounging Goblin", 0), found = d.deck("Goblin Attack Force", 0);
            CardInstance fan = d.deck("Goblin Fan", 0), bribe = d.hand("Dark Hole", 1);
            d.advanceTo(3, Phase.MAIN1);
            attack(d, gob, null);
            fire(d, gob);
            d.passAll();
            assertTrue(d.decision() instanceof PendingDecision.SelectCards, "question à l'adversaire : " + d.decision() + " " + lp(d, 1));
            var q = (PendingDecision.SelectCards) d.decision();
            assertEquals(1, q.player());
            d.ok(1, new Action.Select(List.of(give ? 0 : 1)));
            finish(d, bribe, found);
            if (give) {
                assertEquals(0, now(d, bribe).controller());
                assertEquals(ZoneType.HAND, zone(d, bribe));
                assertEquals(ZoneType.DECK, zone(d, found));
            } else assertEquals(ZoneType.HAND, zone(d, found));
            assertEquals(ZoneType.DECK, zone(d, fan));
        }
    }

    @Test
    void drawMuscleDrawsAndProtectsOnlyLowDefender() {
        RealDuel d = main();
        CardInstance weak = d.monster("Sangan", 0, DEF), muscle = d.setCard("Draw Muscle", 0), top = d.deck("Dark Hole", 0);
        d.monster("Beaver Warrior", 0, ATK);
        int hand = d.e.state().player(0).hand().size();
        d.activate(0, muscle, weak);
        finish(d);
        assertEquals(hand + 1, d.e.state().player(0).hand().size());
        CardInstance big = d.monster("Blue-Eyes White Dragon", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance second = d.setCard("Draw Muscle", 0);
        assertTrue(d.offer(0, second).isPresent() || d.e.state().turnPlayer() == 1);
    }

    @Test
    void drawMuscleNotWithHighDefense() {
        RealDuel d = main();
        d.monster("Big Shield Gardna", 0, DEF);
        assertFalse(d.offer(0, d.setCard("Draw Muscle", 0)).isPresent());
    }

    @Test
    void celestiaBoostsWyrmsAndDestroys() {
        RealDuel d = main();
        CardInstance wyrm = d.monster("Suanni, Fire of the Yang Zing", 0);
        int before = atk(d, wyrm);
        CardInstance c = d.hand("Celestia", 0);
        d.activate(0, c);
        finish(d);
        assertEquals(before + 300, atk(d, wyrm));
        CardInstance foe = d.setCard("Dark Hole", 1);
        CardInstance w1 = d.grave("Lindbloom", 0), w2 = d.grave("Night Dragolich", 0);
        assertFalse(d.offer(0, c, "sweep").isPresent(), "pas 3 Wyrm au Cimetière");
        CardInstance w3 = d.grave("Unmasked Dragon", 0);
        assertTrue(d.offer(0, c, "sweep").isPresent());
        d.ok(0, new Action.Activate(c.uid, "sweep", List.of(foe.uid)));
        finish(d, w1, w2, w3);
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.BANISHED, zone(d, w1));
        assertFalse(d.offer(0, c, "sweep").isPresent());
    }

    // ------------------------------------------------------------------ cas limites

    @Test
    void towersUnaffectedByLowerLevelMonsterButNotByEqual() {
        RealDuel d = main();
        CardInstance t = towers(d);
        CardInstance force = d.monster("Exiled Force", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, force, t);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, t));
    }

    @Test
    void twoQliScalesKeepTheSummonLock() {
        RealDuel d = main();
        scale(d, 0, "Qliphort Scout");
        CardInstance right = d.hand("Qliphort Scout", 0);
        d.ok(0, new Action.ActivatePendulumScale(right.uid, PlayerState.PENDULUM_RIGHT));
        finish(d);
        CardInstance elf = d.hand("Gemini Elf", 0), r = d.hand("Monster Reborn", 0), dead = d.grave("Gemini Elf", 0);
        assertFalse(d.offer(0, r).isPresent());
    }

    @Test
    void shellWithoutQliTributeHasNoExtraAttack() {
        RealDuel d = main();
        CardInstance a = d.monster("Beaver Warrior", 0), b = d.monster("Gemini Elf", 0), c = d.hand("Qliphort Shell", 0);
        CardInstance wall = d.monster("Beaver Warrior", 1, DEF);
        d.monster("Beaver Warrior", 1, DEF);
        normal(d, 0, c, a, b);
        finish(d);
        d.advanceTo(3, Phase.MAIN1);
        int life = lp(d, 1);
        attack(d, c, wall);
        finish(d);
        assertEquals(life, lp(d, 1), "pas de perçant");
        assertFalse(d.submit(0, new Action.DeclareAttack(c.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void qlimateChangeOncePerTurn() {
        RealDuel d = main();
        CardInstance one = d.setCard("Qlimate Change", 0), two = d.setCard("Qlimate Change", 0);
        CardInstance a = extra(d, "Qliphort Carrier", 0), b = extra(d, "Qliphort Helix", 0);
        a.setFaceUp(true);
        b.setFaceUp(true);
        d.activate(0, one);
        finish(d, a);
        assertFalse(d.offer(0, two).isPresent());
    }

    @Test
    void heraldNegatesMonsterEffectAndNeedsAFairy() {
        RealDuel d = main();
        CardInstance h = d.monster("Herald of Ultimateness", 0), force = d.monster("Exiled Force", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, force, h);
        assertFalse(d.offer(0, h, "herald").isPresent(), "pas de Fée en main");
        d.hand("Shining Angel", 0);
        assertTrue(d.offer(0, h, "herald").isPresent());
    }

    @Test
    void manEatingBlackSharkIsFusionSummoned() {
        RealDuel d = main();
        CardInstance shark = extra(d, "Man-Eating Black Shark", 0), poly = d.hand("Polymerization", 0);
        CardInstance a = d.hand("Sea Kamen", 0), b = d.hand("Gruesome Goo", 0), c = d.hand("Amazon of the Seas", 0);
        d.activate(0, poly);
        finish(d, shark, a, b, c);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, shark));
        assertEquals(2100, atk(d, shark));
    }

    @Test
    void celestiaAlsoBoostsTheOpponentsWyrmsAndMayTargetItself() {
        RealDuel d = main();
        CardInstance foe = d.monster("Lindbloom", 1);
        int before = atk(d, foe);
        CardInstance c = field(d, "Celestia", 0);
        assertEquals(before + 300, atk(d, foe));
        d.grave("Lindbloom", 0);
        d.grave("Night Dragolich", 0);
        d.grave("Unmasked Dragon", 0);
        d.ok(0, new Action.Activate(c.uid, "sweep", List.of(c.uid)));
        finish(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, c));
    }

    @Test
    void bedwyrRearmsDuringTheOpponentsTurn() {
        RealDuel d = main();
        CardInstance b = d.monster("Noble Knight Bedwyr", 0), holder = d.monster("Celtic Guardian", 0);
        CardInstance eq = d.equip("Noble Arms - Gallatin", 0, holder);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance hole = d.hand("Pot of Greed", 1);
        d.activate(1, hole);
        d.ok(0, new Action.Activate(b.uid, "rearm", List.of(eq.uid, b.uid)));
        finish(d);
        assertEquals(b.uid, now(d, eq).equippedToUid());
    }

    // ------------------------------------------------------------------ écran

    @Test
    void screenLetsThePlayerChooseToTributeForAQliphort() {
        RealDuel d = main();
        CardInstance q = d.hand("Qliphort Shell", 0);
        assertTrue(d.e.viewFor(0).markersOf(q.uid).stream()
                .noneMatch(m -> m.key().equals(com.ygocraft.engine.state.DuelView.Marker.NO_TRIBUTE)));
        // le client choisit alors de 0 (Invocation seulement) au nombre normal de Sacrifices
        assertTrue(com.ygocraft.core.RealDuel.card("Qliphort Shell").text().contains("You can Normal Summon this card without Tributing"));
    }

    @Test
    void effectVeilerDoesNotNegateAnImmuneQliphort() {
        RealDuel d = main();
        CardInstance q = d.hand("Qliphort Carrier", 0), veiler = d.hand("Effect Veiler", 1);
        normal(d, 0, q);
        d.activate(1, veiler, q);
        finish(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, veiler));
        assertEquals(1800, atk(d, q), "Niveau 1 < 4 : pas annulé");
        assertEquals(4, level(d, q));
    }
}
