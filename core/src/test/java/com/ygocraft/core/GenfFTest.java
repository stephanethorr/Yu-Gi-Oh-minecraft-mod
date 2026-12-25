package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.PhswFTest.xyz;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** GENF (et produits liés), lot F. */
class GenfFTest {
    private static final String BIG = "Gemini Elf", WALL = "Beaver Warrior";

    private static int units(RealDuel d, CardInstance x) { return d.e.state().card(x.uid).overlayUnits().size(); }

    private static void detachThenSettle(RealDuel d, CardInstance x, CardInstance... targets) {
        d.activate(0, x, targets);
        d.ok(0, new Action.Select(List.of(d.e.state().card(x.uid).overlayUnits().getFirst().uid)));
        d.settle();
    }

    @Test
    void xyzVeilProtectsOnlyXyzWithMaterials() {
        RealDuel d = turn(3);
        CardInstance veil = d.setCard("Xyz Veil", 1);
        CardInstance loaded = xyz(d, "Number 39: Utopia", 1, WALL), bare = xyz(d, "Number 39: Utopia", 1);
        CardInstance ruler = d.hand("Compulsory Evacuation Device", 0);
        CardInstance mine = d.setCard("Compulsory Evacuation Device", 0);
        now(d, veil).setFaceUp(true);
        var targets = d.offer(0, mine).orElseThrow().targetCandidates();
        assertFalse(targets.contains(loaded.uid));
        assertTrue(targets.contains(bare.uid));
    }

    @Test
    void gagagaMagicianDeclaresALevelAndIsAloneOnYourField() {
        RealDuel d = turn(3);
        CardInstance g = d.monster("Gagaga Magician", 0);
        d.ok(0, new Action.Activate(g.uid, "level", List.of()));
        option(d, 6);
        d.settle();
        assertEquals(7, d.e.effectiveLevel(now(d, g)));
        d.assertNeverOffered(0, g);
        CardInstance second = d.hand("Gagaga Magician", 0);
        assertFalse(tryNormal(d, 0, second));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(4, d.e.effectiveLevel(now(d, g)));
    }

    @Test
    void gagagaMagicianIsNeverSynchroMaterial() {
        var synchro = RealDuel.card("Junk Warrior");
        assertFalse(com.ygocraft.engine.summon.MaterialRules.synchro(synchro,
                List.of(RealDuel.card("Junk Synchron"), RealDuel.card("Gagaga Magician"))));
    }

    @Test
    void gogogoGolemSurvivesOneBattlePerTurnInDefense() {
        RealDuel d = turn(4);
        CardInstance golem = d.monster("Gogogo Golem", 0, DEF);
        CardInstance a = d.monster("Blue-Eyes White Dragon", 1), b = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, a, golem);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, golem));
        attack(d, b, golem);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, golem));
    }

    @Test
    void leviathanGainsAtkAndCannotAttackDirectlyWithoutMaterials() {
        RealDuel d = turn(3);
        CardInstance l = xyz(d, "Number 17: Leviathan Dragon", 0, WALL);
        detachThenSettle(d, l);
        assertEquals(2500, d.atk(l));
        assertEquals(0, units(d, l));
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(l.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void terrorByteBorrowsALowLevelAttacker() {
        RealDuel d = turn(3);
        CardInstance t = xyz(d, "Number 34: Terror-Byte", 0, WALL);
        CardInstance small = d.monster(WALL, 1), big = d.monster("Blue-Eyes White Dragon", 1), def = d.monster(WALL, 1, DEF);
        var targets = d.offer(0, t).orElseThrow().targetCandidates();
        assertEquals(List.of(small.uid), targets);
        detachThenSettle(d, t, small);
        assertEquals(0, now(d, small).controller());
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1, now(d, small).controller());
    }

    @Test
    void utopianAuraShieldsYourXyzFromEffects() {
        RealDuel d = turn(3);
        CardInstance aura = d.setCard("Utopian Aura", 0);
        CardInstance u = xyz(d, "Number 39: Utopia", 0, WALL, WALL), other = d.monster(WALL, 0);
        d.activate(0, aura);
        d.ok(0, new Action.Select(List.of(d.e.state().card(u.uid).overlayUnits().getFirst().uid)));
        d.settle();
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, u));
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
    }

    @Test
    void blizzardPrincessTakesOneSpellcasterAndSilencesTheOpponent() {
        RealDuel d = turn(3);
        CardInstance trap = d.setCard("Jar of Greed", 1), mine = d.setCard("Jar of Greed", 0);
        CardInstance p = d.hand("Blizzard Princess", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(p.uid, List.of(d.monster(WALL, 0).uid))).accepted());
        normal(d, 0, p, d.monster("Dark Magician Girl", 0));
        d.assertNeverOffered(1, trap);
        assertTrue(d.canUse(0, mine));
        d.advanceTo(4, Phase.MAIN1);
        assertTrue(d.canUse(1, trap));
    }

    @Test
    void spawnAlligatorRevivesItsReptileAtTheEndPhase() {
        RealDuel d = turn(3);
        CardInstance food = d.monster("Gagagigo", 0);
        CardInstance a = d.hand("Spawn Alligator", 0);
        normal(d, 0, a, food);
        d.settle();
        d.toTrigger(a);
        fire(d, a, food);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, food));
    }

    @Test
    void saambellSummonsOneSameLevelMonsterOnce() {
        RealDuel d = turn(3);
        CardInstance s = d.monster("Saambell the Summoner", 0);
        emptyHand(d, 0);
        d.assertNeverOffered(0, s);
        CardInstance two = d.hand("Time Escaper", 0), again = d.hand("Time Escaper", 0);
        d.activate(0, s);
        d.passAll();
        pick(d, two);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, two));
        d.assertNeverOffered(0, s);
    }

    @Test
    void flyfangDivesAfterDealingDamageAndComesBack() {
        RealDuel d = turn(3);
        CardInstance f = d.monster("Flyfang", 0), wall = d.monster(WALL, 1, DEF);
        attack(d, f, wall);
        d.settle();
        assertEquals(8000 - 100, d.lp(1));
        d.advanceTo(3, Phase.MAIN2);
        assertEquals(ZoneType.BANISHED, zone(d, f));
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, f));
    }

    @Test
    void infectedMailGivesADirectAttackThenSendsIt() {
        RealDuel d = turn(3);
        CardInstance mail = field(d, "Infected Mail", 0), m = d.monster(WALL, 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        d.activate(0, mail, m);
        d.settle();
        attack(d, m, null);
        d.settle();
        assertEquals(8000 - 1200, d.lp(1));
        d.advanceTo(3, Phase.MAIN2);
        assertEquals(ZoneType.GRAVEYARD, zone(d, m));
    }

    @Test
    void timeEscaperHidesAPsychicFromHand() {
        RealDuel d = turn(3);
        CardInstance e = d.hand("Time Escaper", 0);
        CardInstance psy = d.monster("Krebons", 0);
        d.activate(0, e, psy);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, e));
        assertEquals(ZoneType.BANISHED, zone(d, psy));
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, psy));
    }

    @Test
    void tyrantsTummyacheBlocksBigSpecialsAndDiesOnAFullHand() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance t = d.setCard("Tyrant's Tummyache", 0);
        CardInstance food = d.monster(WALL, 0);
        d.activate(0, t);
        pick(d, food);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, food));
        CardInstance big = d.grave("Blue-Eyes White Dragon", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.offer(0, reborn).map(a -> a.targetCandidates().contains(big.uid)).orElse(false));
        d.hand(WALL, 0);
        d.hand(WALL, 0);
        d.ok(0, new Action.SetSpellTrap(d.hand("Jar of Greed", 0).uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, t));
    }

    @Test
    void ghostShipOnlyComesByBanishingALight() {
        RealDuel d = turn(3);
        CardInstance g = d.hand("Ghost Ship", 0);
        assertFalse(tryNormal(d, 0, g));
        assertFalse(tryProcedure(d, 0, g));
        CardInstance light = d.grave("Photon Cerberus", 0);
        procedure(d, 0, g);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, g));
        assertEquals(ZoneType.BANISHED, zone(d, light));
    }

    @Test
    void wonderWandEquipsSpellcastersAndDrawsTwo() {
        RealDuel d = turn(3);
        CardInstance m = d.monster("Dark Magician Girl", 0);
        CardInstance wand = d.equip("Wonder Wand", 0, m);
        assertEquals(2500, d.atk(m));
        int hand = d.handSize(0);
        d.activate(0, wand, "draw");
        d.settle();
        assertEquals(hand + 2, d.handSize(0));
        assertEquals(ZoneType.GRAVEYARD, zone(d, m));
        assertEquals(ZoneType.GRAVEYARD, zone(d, wand));
    }

    @Test
    void crackingPunishesDestructionByEffect() {
        RealDuel d = turn(3);
        field(d, "Cracking", 0);
        d.monster(WALL, 0);
        d.monster(WALL, 1);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(8000 - 800, d.lp(0));
        assertEquals(8000 - 800, d.lp(1));
    }

    @Test
    void crackingIgnoresBattle() {
        RealDuel d = turn(3);
        field(d, "Cracking", 0);
        CardInstance a = d.monster(BIG, 0), w = d.monster(WALL, 1);
        attack(d, a, w);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, w));
        assertEquals(8000 - 700, d.lp(1));
    }

    @Test
    void pokiDracoFetchesAnother() {
        RealDuel d = turn(3);
        CardInstance p = d.hand("Poki Draco", 0);
        d.deck("Poki Draco", 0);
        normal(d, 0, p);
        fire(d, p);
        d.passAll();
        d.settle();
        assertTrue(d.e.state().player(0).hand().stream().anyMatch(c -> c.data.name().equals("Poki Draco")));
    }

    @Test
    void painfulReturnTheOpponentChoosesAndItComesAtEndPhase() {
        RealDuel d = turn(3);
        CardInstance spell = d.hand("Painful Return", 0);
        d.assertNeverOffered(0, spell);
        CardInstance bad = d.grave(WALL, 0), good = d.grave(BIG, 0);
        d.activate(0, spell);
        d.passAll();
        var q = (PendingDecision.SelectCards) d.decision();
        assertEquals(1, q.player());
        d.ok(1, new Action.Select(List.of(bad.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, bad));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.HAND, zone(d, bad));
        assertEquals(ZoneType.GRAVEYARD, zone(d, good));
    }
}
