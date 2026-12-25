package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.PgdBatchDTest.fire;
import static com.ygocraft.core.PhswCTest.clean;
import static com.ygocraft.core.PhswCTest.xyz;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** GENF, lot C. */
class GenfCTest {

    private static CardInstance rank5(RealDuel d, String name) {
        CardInstance x = extra(d, name, 0);
        xyz(d, x, d.monster("Cyber Dragon", 0), d.monster("Cyber Dragon", 0));
        return x;
    }

    @Test
    void tirasSurvivesEffectsStrikesAfterBattleThenDetaches() {
        RealDuel d = clean(3);
        CardInstance tiras = rank5(d, "Tiras, Keeper of Genesis");
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, tiras));
        CardInstance ox = d.monster("Battle Ox", 1), elf = d.monster("Gemini Elf", 1);
        attack(d, tiras, ox);
        d.settle();
        d.advanceTo(3, Phase.MAIN2);
        assertEquals(ZoneType.GRAVEYARD, zone(d, elf));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1, now(d, tiras).overlayUnits().size());
    }

    @Test
    void adreusDetachesToDestroy() {
        RealDuel d = clean(3);
        CardInstance adreus = rank5(d, "Adreus, Keeper of Armageddon"), ox = d.monster("Battle Ox", 1);
        d.activate(0, adreus, ox);
        d.passThenPick(now(d, adreus).overlayUnits().getFirst());
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, ox));
        assertEquals(1, now(d, adreus).overlayUnits().size());
        assertFalse(d.canUse(0, adreus), "une fois par tour");
    }

    @Test
    void explosiveUrchinBurnsWhileTheOpponentKeepsATrap() {
        RealDuel d = clean(3);
        CardInstance urchin = d.setCard("Explosive Urchin", 0), hole = d.setCard("Trap Hole", 1);
        assertFalse(d.canUse(0, urchin), "rien à quoi répondre");
        CardInstance ox = d.hand("Battle Ox", 0);
        normal(d, 0, ox);
        d.untilOffered(1, hole);
        d.activate(1, hole, ox);
        d.activate(0, urchin);
        d.passAll();
        field(d, "Waboku", 1);
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(7000, d.lp(1));
        d.advanceTo(9, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, urchin));
    }

    @Test
    void perditiousPuppeteerBorrowsWeakMonsters() {
        RealDuel d = clean(3);
        CardInstance puppet = d.monster("Perditious Puppeteer", 0), weak = d.monster("Kuriboh", 1), big = d.monster("Battle Ox", 1);
        CardInstance fodder = d.hand("Sangan", 0);
        d.activate(0, puppet);
        d.passThenPick(fodder);
        d.settle();
        assertEquals(0, now(d, weak).controller());
        assertEquals(1, now(d, big).controller());
        d.endTurn();
        assertEquals(1, now(d, weak).controller());
    }

    @Test
    void wingtortoiseAnswersABanishedAquaticMonster() {
        RealDuel d = clean(3);
        CardInstance turtle = d.grave("Wingtortoise", 0), fish = d.monster("7 Colored Fish", 0), prison = d.setCard("Dimensional Prison", 1);
        attack(d, fish, null);
        d.untilOffered(1, prison);
        d.activate(1, prison, fish);
        fire(d, turtle, "glide");
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, fish));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, turtle));
    }

    @Test
    void spaceTimePoliceBanishesThenSetsBack() {
        RealDuel d = clean(3);
        CardInstance police = d.grave("Space-Time Police", 0), ox = d.monster("Battle Ox", 1);
        d.activate(0, d.hand("Monster Reborn", 0), police);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, ox));
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ox));
        assertFalse(now(d, ox).isFaceUp());
        assertEquals(1, now(d, ox).controller());
    }

    @Test
    void spaceTimePoliceSetsASpellTrapBack() {
        RealDuel d = clean(3);
        CardInstance police = d.grave("Space-Time Police", 0), eisbahn = field(d, "Eisbahn", 1);
        d.activate(0, d.hand("Monster Reborn", 0), police);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, eisbahn));
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, eisbahn));
        assertFalse(now(d, eisbahn).isFaceUp());
    }

    @Test
    void masterOfDragonswordsRaisesTheLevelAndGainsAtk() {
        RealDuel d = clean(3);
        CardInstance master = d.monster("Master of the Flaming Dragonswords", 0), ox = d.hand("Battle Ox", 0);
        normal(d, 0, ox);
        fire(d, master, "temper");
        d.settle();
        assertEquals(2100, d.atk(master));
        CardInstance t = extra(d, "Adreus, Keeper of Armageddon", 0);
        xyz(d, t, ox, d.monster("Cyber Dragon", 0));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, t), "Battle Ox est devenu Niveau 5");
    }

    @Test
    void jawsmanWantsWaterTributesAndCountsWaterAllies() {
        RealDuel d = clean(3);
        CardInstance jaws = d.hand("Jawsman", 0), ox = d.monster("Battle Ox", 0), fish = d.monster("7 Colored Fish", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(jaws.uid, java.util.List.of(ox.uid))).accepted());
        d.monster("7 Colored Fish", 0);
        normal(d, 0, jaws, fish);
        d.settle();
        assertEquals(2900, d.atk(jaws));
        CardInstance other = d.grave("Jawsman", 0), reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.offer(0, reborn).map(a -> a.targetCandidates().contains(other.uid)).orElse(false));
    }

    @Test
    void lostBlueBreakerTributesItselfToDestroyASpell() {
        RealDuel d = clean(3);
        CardInstance breaker = d.monster("Lost Blue Breaker", 0), set = d.setCard("Trap Hole", 1);
        assertFalse(d.canUse(0, breaker));
        d.monster("7 Colored Fish", 1);
        d.activate(0, breaker, set);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, set));
        assertEquals(ZoneType.GRAVEYARD, zone(d, breaker));
    }

    @Test
    void doubleOrNothingLetsTheNegatedAttackerHitAgainTwiceAsHard() {
        RealDuel d = clean(3);
        CardInstance ox = d.monster("Battle Ox", 0), dbl = d.hand("Double or Nothing!", 0), wall = d.monster("Kuriboh", 1);
        CardInstance fish = d.grave("Friller Rabca", 1), target = d.monster("7 Colored Fish", 1);
        d.toBattle(3);
        assertFalse(d.canUse(0, dbl));
        attack(d, ox, target);
        fire(d, fish, "parry", ox);
        d.passAll();
        d.activate(0, dbl, ox);
        d.passAll();
        attack(d, ox, wall);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, wall));
    }

    @Test
    void orientDragonBanishesAnOpposingSynchro() {
        RealDuel d = clean(3);
        CardInstance orient = extra(d, "Orient Dragon", 0), prey = d.summonedMonster("Stardust Dragon", 1);
        CardInstance tuner = d.monster("Junk Synchron", 0), body = d.monster("Sonic Chick", 0), egg = d.monster("Kuriboh", 0),
                egg2 = d.monster("Kuriboh", 0);
        procedure(d, 0, orient, tuner, body, egg, egg2);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, prey));
    }

    @Test
    void quillPenShufflesTwoWindMonstersAndBouncesACard() {
        RealDuel d = clean(3);
        CardInstance a = d.grave("Harpie Lady", 0), b = d.grave("Harpie Lady", 0), ox = d.monster("Battle Ox", 1);
        d.activate(0, d.hand("Quill Pen of Gulldos", 0), a, b, ox);
        d.passAll();
        assertEquals(0, d.graveSize(0) - 1, "seule Quill Pen reste au Cimetière");
        assertEquals(2, d.where(0, ZoneType.DECK, c -> c.data.name().equals("Harpie Lady")).size());
        assertEquals(ZoneType.HAND, zone(d, ox));
    }

    @Test
    void smashingHornNegatesASummonNegator() {
        RealDuel d = clean(3);
        CardInstance horn = d.setCard("Smashing Horn", 0), warning = d.setCard("Solemn Warning", 1), ox = d.hand("Battle Ox", 0);
        normal(d, 0, ox);
        d.untilOffered(1, warning);
        d.activate(1, warning);
        d.activate(0, horn);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ox));
        assertEquals(ZoneType.GRAVEYARD, zone(d, warning));
    }

    @Test
    void spearfishGainsAtkPerBanishedAquatic() {
        RealDuel d = clean(3);
        CardInstance s = d.monster("Spearfish Soldier", 0);
        d.banished("7 Colored Fish", 0);
        d.banished("7 Colored Fish", 1);
        d.banished("Battle Ox", 0);
        assertEquals(1800, d.atk(s));
    }

    @Test
    void damageVaccineGivesTheDamageBack() {
        RealDuel d = clean(3);
        CardInstance vaccine = d.setCard("Damage Vaccine Omega MAX", 1);
        d.activate(0, d.hand("Hinotama", 0));
        d.untilOffered(1, vaccine);
        d.activate(1, vaccine);
        d.passAll();
        assertEquals(8000, d.lp(1));
    }
}
