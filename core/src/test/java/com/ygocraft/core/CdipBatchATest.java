package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.PgdBatchDTest.fire;
import static com.ygocraft.core.SoiBatchATest.attack;
import static com.ygocraft.core.SoiBatchATest.zone;
import static com.ygocraft.engine.state.BattlePosition.FACE_UP_ATTACK;
import static com.ygocraft.engine.state.BattlePosition.FACE_UP_DEFENSE;
import static org.junit.jupiter.api.Assertions.*;

/** CDIP, lot A : Cyberdark, Cyber Ogre, Cyber Esper, « Allure Queen », « Dark Lucius ». */
class CdipBatchATest {
    private static final String DRAGON = "Petit Dragon";

    private static CardInstance summonCyberdark(RealDuel d, String name, CardInstance dragon) {
        CardInstance c = d.hand(name, 0);
        d.advanceTo(1, Phase.MAIN1);
        d.ok(0, new Action.NormalSummon(c.uid, List.of(), Action.ANY_ZONE));
        fire(d, c, "cyberdark", dragon);
        d.settle();
        return d.e.state().card(c.uid);
    }

    @Test
    void cyberdarkHornEquipsADragonPiercesAndLosesItInsteadOfDying() {
        RealDuel d = new RealDuel();
        CardInstance dragon = d.grave(DRAGON, 0), wall = d.monster("Beaver Warrior", 1, FACE_UP_DEFENSE);
        CardInstance horn = summonCyberdark(d, "Cyberdark Horn", dragon);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, dragon));
        int atk = 800 + RealDuel.card(DRAGON).monster().atk();
        assertEquals(atk, d.atk(horn));
        d.toBattle(3);
        attack(d, 0, horn, wall);
        d.settle();
        assertEquals(atk > 1500 ? 8000 - (atk - 1500) : 8000, d.lp(1), "perce-défense");
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        d.advanceTo(5, Phase.MAIN1);
        d.toBattle(5);
        attack(d, 0, horn, foe);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, horn));
        assertEquals(ZoneType.GRAVEYARD, zone(d, dragon));
    }

    @Test
    void cyberdarkEdgeAttacksDirectlyForHalf() {
        RealDuel d = new RealDuel();
        CardInstance dragon = d.grave(DRAGON, 0);
        d.monster("Blue-Eyes White Dragon", 1);
        CardInstance edge = summonCyberdark(d, "Cyberdark Edge", dragon);
        int atk = d.atk(edge);
        d.toBattle(3);
        attack(d, 0, edge, null);
        d.settle();
        assertEquals(8000 - atk / 2, d.lp(1));
    }

    @Test
    void cyberdarkKeelBurnsAfterAKill() {
        RealDuel d = new RealDuel();
        CardInstance dragon = d.grave(DRAGON, 0), foe = d.monster("Kuriboh", 1);
        CardInstance keel = summonCyberdark(d, "Cyberdark Keel", dragon);
        d.toBattle(3);
        attack(d, 0, keel, foe);
        d.settle();
        assertEquals(8000 - (d.atk(keel) - 300) - 300, d.lp(1));
    }

    @Test
    void cyberdarkDragonEquipsAndGrowsWithTheGraveyard() {
        RealDuel d = new RealDuel();
        CardInstance blue = d.grave("Blue-Eyes White Dragon", 0);
        d.grave("Kuriboh", 0);
        CardInstance fusion = SoiBatchATest.extra(d, "Cyberdark Dragon", 0);
        CardInstance poly = d.hand("Polymerization", 0);
        d.hand("Cyberdark Horn", 0);
        d.hand("Cyberdark Edge", 0);
        d.hand("Cyberdark Keel", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, poly);
        d.toTrigger(fusion);
        fire(d, fusion, "dragon", blue);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fusion));
        // 1000 + 3000 (Dragon équipé) + 100 × 4 monstres au Cimetière (3 matériels + Kuriboh)
        assertEquals(4400, d.atk(fusion));
    }

    @Test
    void cyberOgreNegatesABattleAndGainsUntilTheNextOne() {
        RealDuel d = new RealDuel();
        CardInstance ogre = d.monster("Cyber Ogre", 0), inHand = d.hand("Cyber Ogre", 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(3);
        attack(d, 0, ogre, foe);
        d.untilOffered(0, inHand);
        d.activate(0, inHand);
        d.settle();
        assertEquals(8000, d.lp(0));
        assertEquals(3900, d.atk(ogre));
        d.advanceTo(5, Phase.MAIN1);
        d.toBattle(5);
        attack(d, 0, ogre, foe);
        d.settle();
        assertEquals(1900, d.atk(ogre), "bonus perdu après son combat");
        assertEquals(8000 - 900, d.lp(1));
    }

    @Test
    void cyberOgre2AddsHalfTheTargetAtk() {
        RealDuel d = new RealDuel();
        CardInstance ogre = d.monster("Cyber Ogre 2", 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(3);
        attack(d, 0, ogre, foe);
        d.settle();
        assertEquals(8000 - (2600 + 1500 - 3000), d.lp(1));
        assertEquals(2600, d.atk(ogre));
    }

    @Test
    void cyberEsperSeesTheOpponentDraw() {
        RealDuel d = new RealDuel();
        d.monster("Cyber Esper", 0);
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(1, d.events(com.ygocraft.engine.event.DuelEvent.CardRevealed.class).size());
    }

    private static CardInstance absorb(RealDuel d, CardInstance queen, CardInstance foe) {
        d.activate(0, queen, "absorb", foe);
        d.settle();
        return queen;
    }

    @Test
    void allureQueenLv3AbsorbsSubstitutesAndEvolves() {
        RealDuel d = new RealDuel();
        CardInstance q = d.monster("Allure Queen LV3", 0), foe = d.monster("Kuriboh", 1);
        CardInstance lv5 = d.deck("Allure Queen LV5", 0), big = d.monster("Blue-Eyes White Dragon", 1);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.offer(0, q).orElseThrow().targetCandidates().contains(big.uid));
        absorb(d, q, foe);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, foe));
        d.toTrigger(q);
        assertEquals(3, d.e.state().turnNumber());
        fire(d, q, "lv");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, lv5));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void allureQueenLv5AbsorbsOnlyWhenSummonedByLv3() {
        RealDuel d = new RealDuel();
        CardInstance q = d.monster("Allure Queen LV5", 0), foe = d.monster("Kuriboh", 1);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, q));
        d.e.state().card(q.uid);
        CardInstance lv3 = d.monster("Allure Queen LV3", 0);
        CardInstance lv5 = d.deck("Allure Queen LV5", 0), lv7 = d.deck("Allure Queen LV7", 0);
        CardInstance other = d.monster("Kuriboh", 1);
        absorb(d, lv3, other);
        d.toTrigger(lv3);
        fire(d, lv3, "lv");
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        absorb(d, d.e.state().card(lv5.uid), foe);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, foe));
        d.toTrigger(d.e.state().card(lv5.uid));
        fire(d, d.e.state().card(lv5.uid), "lv");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, lv7));
    }

    @Test
    void allureQueenLv7NeedsToBeSummonedByLv5() {
        RealDuel d = new RealDuel();
        CardInstance q = d.monster("Allure Queen LV7", 0);
        d.monster("Kuriboh", 1);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, q));
    }

    @Test
    void queensBodyguardProtectsAllureQueens() {
        RealDuel d = new RealDuel();
        CardInstance q = d.monster("Allure Queen LV3", 0), guard = d.monster("Queen's Bodyguard", 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(2);
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, q.uid)).accepted());
        attack(d, 1, foe, guard);
    }

    @Test
    void darkLuciusLv4NegatesAndEvolvesTheTurnAfterAKill() {
        RealDuel d = new RealDuel();
        CardInstance lv4 = d.monster("Dark Lucius LV4", 0), foe = d.monster("Kuriboh", 1), lv6 = d.deck("Dark Lucius LV6", 0);
        d.toBattle(3);
        attack(d, 0, lv4, foe);
        d.settle();
        d.toTrigger(lv4);
        assertEquals(5, d.e.state().turnNumber());
        fire(d, lv4, "lv");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, lv6));
    }

    @Test
    void darkLuciusLv6EvolvesAfterKillingAnEffectMonster() {
        RealDuel d = new RealDuel();
        CardInstance lv4 = d.monster("Dark Lucius LV4", 0), foe = d.monster("Kuriboh", 1);
        CardInstance lv6 = d.deck("Dark Lucius LV6", 0), lv8 = d.deck("Dark Lucius LV8", 0), second = d.hand("Sangan", 1);
        d.toBattle(3);
        attack(d, 0, lv4, foe);
        d.settle();
        d.toTrigger(lv4);
        fire(d, lv4, "lv");
        d.settle();
        d.e.state().moveCard(second, ZoneType.MONSTER_ZONE, 1, 0);
        second.setPosition(FACE_UP_ATTACK);
        d.toBattle(5);
        attack(d, 0, d.e.state().card(lv6.uid), second);
        d.settle();
        d.toTrigger(d.e.state().card(lv6.uid));
        fire(d, d.e.state().card(lv6.uid), "lv");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, lv8));
    }

    @Test
    void darkLuciusLv8BanishesOnlyWhenSummonedByLv6() {
        RealDuel d = new RealDuel();
        CardInstance lv8 = d.monster("Dark Lucius LV8", 0), foe = d.monster("Kuriboh", 1);
        d.toBattle(3);
        attack(d, 0, lv8, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe), "Invoqué autrement : pas d'effet");
    }

    @Test
    void byroadSacrificeSummonsCyberOgre() {
        RealDuel d = new RealDuel();
        CardInstance mine = d.monster("Kuriboh", 0), foe = d.monster("Blue-Eyes White Dragon", 1), trap = d.setCard("Byroad Sacrifice", 0);
        CardInstance ogre = d.hand("Cyber Ogre", 0);
        d.toBattle(2);
        attack(d, 1, foe, mine);
        d.untilOffered(0, trap);
        d.activate(0, trap);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ogre));
    }
}
