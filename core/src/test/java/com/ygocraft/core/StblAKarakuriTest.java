package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** STBL / STOR, lot A : « Karakuri ». */
class StblAKarakuriTest {
    private static final String SOLDIER = "Karakuri Soldier mdl 236 \"Nisamu\"", MERCHANT = "Karakuri Merchant mdl 177 \"Inashichi\"",
            STRATEGIST = "Karakuri Strategist mdl 248 \"Nishipachi\"", NINJA = "Karakuri Ninja mdl 339 \"Sazank\"",
            BUSHI = "Karakuri Bushi mdl 6318 \"Muzanichiha\"", SHOGUN = "Karakuri Shogun mdl 00 \"Burei\"",
            STEEL = "Karakuri Steel Shogun mdl 00X \"Bureido\"", BARREL = "Karakuri Barrel mdl 96 \"Shinkuro\"",
            WATCHDOG = "Karakuri Watchdog mdl 313 \"Saizan\"", KUICK = "Karakuri Ninja mdl 919 \"Kuick\"",
            MUSO = "Karakuri Muso mdl 818 \"Haipa\"", GAIA = "Gaia The Fierce Knight";

    /** Le Gaia adverse (tour 2) attaque {@code target}. */
    private static CardInstance gaiaAttacks(RealDuel d, CardInstance target) {
        CardInstance g = d.monster(GAIA, 1);
        d.toBattle(2);
        attack(d, g, target);
        d.settle();
        return g;
    }

    @Test
    void karakuriTurnToDefenseWhenSelectedAndMustAttack() {
        for (String name : new String[]{SOLDIER, MERCHANT, STRATEGIST, NINJA, BUSHI, BARREL, MUSO}) {
            RealDuel d = turn(2);
            CardInstance k = d.monster(name, 0);
            d.monster(GAIA, 1);
            d.toBattle(2);
            attack(d, d.e.state().player(1).monsters().getFirst(), k);
            d.settle();
            if (zone(d, k) == ZoneType.MONSTER_ZONE) assertEquals(DEF, now(d, k).position(), name);
            else assertEquals(8000, d.lp(0), name + " : en Défense, aucun dommage");
        }
        RealDuel d = turn(3);
        d.monster(SOLDIER, 0);
        d.monster("Beaver Warrior", 1);
        d.toBattle(3);
        d.ok(0, new Action.NextPhase());
        assertEquals("ygocraft.select.must_attack", ((PendingDecision.SelectCards) d.decision()).promptKey(), "doit attaquer");
    }

    @Test
    void watchdogAndKuickTurnEitherWayAndSoldierFetches() {
        for (String name : new String[]{WATCHDOG, KUICK}) {
            RealDuel d = turn(2);
            CardInstance k = d.monster(name, 0, DEF);
            gaiaAttacks(d, k);
            if (name.equals(WATCHDOG)) assertEquals(ZoneType.MONSTER_ZONE, zone(d, k), "en Attaque après : protégé");
            else assertEquals(ZoneType.GRAVEYARD, zone(d, k));
        }
        RealDuel d = turn(2);
        CardInstance s = d.monster(SOLDIER, 0, DEF), pick = onDeck(d, BARREL, 0);
        CardInstance g = d.monster(GAIA, 1);
        d.toBattle(2);
        attack(d, g, s);
        fire(d, s);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, pick));
        assertEquals(ATK, now(d, pick).position());
    }

    @Test
    void watchdogBoostsOnBattleDamageAndSurvives() {
        RealDuel d = turn(3);
        CardInstance dog = d.monster(WATCHDOG, 0), other = d.monster(BARREL, 0), wall = d.monster("Gemini Elf", 1, DEF);
        d.toBattle(3);
        attack(d, dog, wall);
        d.settle();
        assertEquals(8000 - 0, d.lp(1));
        assertTrue(d.lp(0) < 8000);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dog));
        assertEquals(1400, d.e.effectiveAtk(now(d, dog)));
        assertEquals(1200, d.e.effectiveAtk(now(d, other)));
    }

    @Test
    void merchantSearchesAndStrategistTurns() {
        RealDuel d = turn(3);
        CardInstance m = d.hand(MERCHANT, 0), found = onDeck(d, "Karakuri Anatomy", 0);
        normal(d, 0, m);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, found));

        RealDuel s = turn(3);
        CardInstance st = s.hand(STRATEGIST, 0), hidden = s.monster("Gemini Elf", 1, DOWN);
        normal(s, 0, st);
        fire(s, st, hidden);
        s.settle();
        assertEquals(ATK, now(s, hidden).position());
    }

    @Test
    void ninjaSendsOnFlipAndAttacksDirectlyThatTurn() {
        RealDuel d = turn(3);
        CardInstance ninja = d.monster(NINJA, 0, DOWN), foe = d.monster("Gemini Elf", 1);
        d.ok(0, new Action.FlipSummon(ninja.uid));
        fire(d, ninja, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        d.monster(GAIA, 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(ninja.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(8000 - 1200, d.lp(1));

        RealDuel later = turn(3);
        CardInstance old = later.monster(NINJA, 0);
        later.monster(GAIA, 1);
        later.toBattle(3);
        assertFalse(later.submit(0, new Action.DeclareAttack(old.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void bushiGrowsWhenAnotherKarakuriIsDestroyed() {
        RealDuel d = turn(2);
        CardInstance bushi = d.monster(BUSHI, 0), ally = d.monster(MERCHANT, 0);
        gaiaAttacks(d, ally);
        assertEquals(ZoneType.GRAVEYARD, zone(d, ally));
        assertEquals(2200, d.e.effectiveAtk(now(d, bushi)));
        RealDuel other = turn(2);
        CardInstance b = other.monster(BUSHI, 0), beaver = other.monster("Beaver Warrior", 0);
        gaiaAttacks(other, beaver);
        assertEquals(1800, other.e.effectiveAtk(now(other, b)));
    }

    @Test
    void shogunSummonsAndTurnsOncePerTurn() {
        RealDuel d = turn(3);
        CardInstance tuner = d.monster("Junk Synchron", 0), base = d.monster(MUSO, 0), shogun = extra(d, SHOGUN, 0),
                pick = onDeck(d, BARREL, 0), foe = d.monster("Gemini Elf", 1);
        procedure(d, 0, shogun, tuner, base);
        fire(d, shogun);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, pick));
        d.activate(0, shogun, foe);
        d.settle();
        assertEquals(DEF, now(d, foe).position());
        assertFalse(d.canUse(0, shogun));
    }

    @Test
    void steelShogunDrawsOncePerTurnWhenYourKarakuriTurns() {
        RealDuel d = turn(3);
        CardInstance steel = d.monster(STEEL, 0), a = d.monster(MERCHANT, 0);
        int hand = d.e.state().player(0).hand().size();
        d.ok(0, new Action.ChangePosition(a.uid));
        d.settle();
        assertEquals(hand + 1, d.e.state().player(0).hand().size());
        CardInstance gear = d.hand(STRATEGIST, 0);
        normal(d, 0, gear);
        fire(d, gear, a);
        d.settle();
        assertEquals(hand + 1, d.e.state().player(0).hand().size(), "une fois par tour");
        assertNotNull(steel);
    }

    @Test
    void barrelSurvivesOnceAndSpiderKillsDark() {
        RealDuel d = turn(2);
        CardInstance barrel = d.monster(BARREL, 0, DEF), g1 = d.monster(GAIA, 1), g2 = d.monster("Gemini Elf", 1);
        d.toBattle(2);
        attack(d, g1, barrel);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, barrel));
        attack(d, g2, barrel);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, barrel));

        RealDuel s = turn(3);
        CardInstance spider = s.monster("Karakuri Spider", 0), dark = s.monster("Dark Magician", 1);
        s.toBattle(3);
        attack(s, spider, dark);
        s.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(s, dark));
        RealDuel light = turn(3);
        CardInstance sp = light.monster("Karakuri Spider", 0), elf = light.monster("Beaver Warrior", 1);
        light.toBattle(3);
        attack(light, sp, elf);
        light.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(light, elf));
    }

    @Test
    void kuickRevivesAndMusoRestsAfterAttack() {
        RealDuel d = turn(3);
        CardInstance kuick = d.monster(KUICK, 0), prey = d.monster("Beaver Warrior", 1), dead = d.grave(MERCHANT, 0);
        d.toBattle(3);
        attack(d, kuick, prey);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dead));
        assertEquals(DEF, now(d, dead).position());

        RealDuel m = turn(3);
        CardInstance muso = m.monster(MUSO, 0);
        m.toBattle(3);
        attack(m, muso, null);
        m.settle();
        assertEquals(ATK, now(m, muso).position(), "pas avant la fin de la Battle Phase");
        m.advanceTo(3, Phase.MAIN2);
        assertEquals(DEF, now(m, muso).position());
    }

    @Test
    void showdownCastleTurnsTargetAndRevivesWhenDestroyed() {
        RealDuel d = turn(3);
        CardInstance castle = field(d, "Karakuri Showdown Castle", 0), muso = d.monster(MUSO, 0), foe = d.monster("Gemini Elf", 1);
        d.toBattle(3);
        attack(d, muso, foe);
        fire(d, castle);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, muso));
        assertEquals(8000, d.lp(0));

        RealDuel k = turn(3);
        CardInstance c2 = field(k, "Karakuri Showdown Castle", 0), dead = k.grave(MUSO, 0), mst = k.hand("Mystical Space Typhoon", 0);
        k.activate(0, mst, c2);
        fire(k, c2, dead);
        k.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(k, dead));
    }

    @Test
    void goldenGearboxBoostsUntilEndPhase() {
        RealDuel d = turn(3);
        CardInstance k = d.monster(BARREL, 0), gear = d.setCard("Golden Gearbox", 0);
        d.activate(0, gear, k);
        d.settle();
        assertEquals(900, d.e.effectiveAtk(now(d, k)));
        assertEquals(1900, d.e.effectiveDef(now(d, k)));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(400, d.e.effectiveAtk(now(d, k)));
    }

    @Test
    void anatomyCountsUpToTwoAndDraws() {
        RealDuel d = turn(3);
        CardInstance anatomy = field(d, "Karakuri Anatomy", 0), a = d.monster(MERCHANT, 0), b = d.monster(BARREL, 0), c = d.monster(MUSO, 0);
        assertFalse(d.canUse(0, anatomy), "0 compteur");
        for (CardInstance m : new CardInstance[]{a, b, c}) { d.ok(0, new Action.ChangePosition(m.uid)); d.settle(); }
        int hand = d.e.state().player(0).hand().size();
        d.activate(0, anatomy);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, anatomy));
        assertEquals(hand + 2, d.e.state().player(0).hand().size());
    }

    @Test
    void trickHouseDestroysAfterYourKarakuriTurns() {
        RealDuel d = turn(3);
        CardInstance trap = d.setCard("Karakuri Trick House", 0), k = d.monster(MERCHANT, 0), foe = d.monster("Gemini Elf", 1);
        assertFalse(d.canUse(0, trap));
        d.ok(0, new Action.ChangePosition(k.uid));
        d.untilOffered(0, trap);
        d.activate(0, trap, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void klockWipesAttackersWhenDefensiveKarakuriIsSelected() {
        RealDuel d = turn(2);
        CardInstance trap = d.setCard("Karakuri Klock", 0), k = d.monster(MERCHANT, 0, DEF), g = d.monster(GAIA, 1), e2 = d.monster("Gemini Elf", 1);
        d.toBattle(2);
        attack(d, g, k);
        d.untilOffered(0, trap);
        d.activate(0, trap);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, g));
        assertEquals(ZoneType.GRAVEYARD, zone(d, e2));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, k));
    }

    @Test
    void cashCacheSearchesAndTurns() {
        RealDuel d = turn(3);
        CardInstance card = d.hand("Karakuri Cash Cache", 0), k = d.monster(MERCHANT, 0), found = onDeck(d, BARREL, 0);
        d.activate(0, card, k);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, found));
        assertEquals(DEF, now(d, k).position());
        RealDuel none = turn(3);
        CardInstance c2 = none.hand("Karakuri Cash Cache", 0);
        none.monster(MERCHANT, 0);
        assertFalse(none.canUse(0, c2), "rien à chercher");
    }

    @Test
    void goldDustMovesAttackToTheOther() {
        RealDuel d = turn(3);
        CardInstance card = d.setCard("Karakuri Gold Dust", 0), a = d.monster(MERCHANT, 0), b = d.monster(MUSO, 0);
        assertFalse(d.canUse(0, card), "hors Battle Phase");
        d.toBattle(3);
        d.activate(0, card, a, b);
        pick(d, a);
        d.settle();
        assertEquals(DEF, now(d, a).position());
        assertEquals(2600, d.e.effectiveAtk(now(d, b)));
    }
}
