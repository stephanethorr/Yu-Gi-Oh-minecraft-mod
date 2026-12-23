package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.SoiBatchATest.attack;
import static com.ygocraft.core.SoiBatchATest.zone;
import static com.ygocraft.core.TaevBatchTest.*;
import static org.junit.jupiter.api.Assertions.*;

/** Lot parallèle 02 : Premium Pack (TCG) et cartes de prix du World Championship 2007. */
class SpecialBatchLot02Test {

    private static void clearHand(RealDuel d, int p) {
        for (CardInstance h : List.copyOf(d.e.state().player(p).hand())) d.e.state().moveCard(h, ZoneType.BANISHED, p, -1);
    }

    private static void ritual(String spell, String monster) {
        RealDuel d = new RealDuel();
        clearHand(d, 0);
        CardInstance s = d.hand(spell, 0), m = d.hand(monster, 0);
        d.monster("Rainbow Dragon", 0);
        d.activate(0, s);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, m), monster);
    }

    @Test
    void theThreeRitualsOfThePremiumPack() {
        ritual("Black Magic Ritual", "Magician of Black Chaos");
        ritual("Zera Ritual", "Zera the Mant");
        ritual("Javelin Beetle Pact", "Javelin Beetle");
    }

    @Test
    void marshmallonBurnsAnAttackerOnlyWhenFaceDown() {
        RealDuel d = new RealDuel();
        CardInstance soft = d.monster("Marshmallon", 1, BattlePosition.FACE_DOWN_DEFENSE), a = d.monster("Chthonian Emperor Dragon", 0);
        battle(d, a, soft);
        assertEquals(7000, d.lp(0));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, soft));
    }

    @Test
    void marshmallonGlassesForceTheAttackOnIt() {
        RealDuel d = new RealDuel();
        active(d, "Marshmallon Glasses", 1);
        CardInstance soft = d.monster("Marshmallon", 1), other = d.monster("Beaver Warrior", 1), a = d.monster("Chthonian Emperor Dragon", 0);
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(a.uid, other.uid)).accepted());
        attack(d, 0, a, soft);
    }

    @Test
    void geminiImpsStopsADiscardAndDraws() {
        RealDuel d = new RealDuel();
        CardInstance imps = d.hand("Gemini Imps", 0);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance charity = d.hand("Card Destruction", 1);
        d.activate(1, charity);
        for (int i = 0; i < 3 && !d.canUse(0, imps); i++) d.settleOneForTest();
        int hand = d.handSize(0);
        d.activate(0, imps);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, charity));
        assertEquals(hand, d.handSize(0), "Imps part, 1 carte piochée");
    }

    @Test
    void returnZombieComesBackWithAnEmptyHand() {
        RealDuel d = new RealDuel();
        CardInstance z = d.grave("Return Zombie", 0);
        CardInstance seal = d.setCard("Time Seal", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, seal);
        d.settle();
        clearHand(d, 0);
        d.toTrigger(z);
        PgdBatchDTest.fire(d, z, "grave_return");
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, z));
    }

    @Test
    void shieldCrushDestroysADefender() {
        RealDuel d = new RealDuel();
        CardInstance wall = d.monster("Beaver Warrior", 1, BattlePosition.FACE_UP_DEFENSE);
        d.activate(0, d.hand("Shield Crush", 0), wall);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, wall));
    }

    @Test
    void darkMagicCurtainHalvesLifeAndStopsOtherSummons() {
        RealDuel d = new RealDuel();
        CardInstance magician = d.deck("Dark Magician", 0), beaver = d.hand("Beaver Warrior", 0);
        d.activate(0, d.hand("Dark Magic Curtain", 0));
        d.settle();
        assertEquals(4000, d.lp(0));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, magician));
        assertFalse(summon(d, 0, beaver));
    }

    @Test
    void legacyOfYataGarasuDrawsTwoAgainstASpirit() {
        RealDuel d = new RealDuel();
        CardInstance legacy = d.setCard("Legacy of Yata-Garasu", 0);
        d.monster("Yata-Garasu", 1);
        int hand = d.handSize(0);
        d.activate(0, legacy);
        d.passAll();
        PgdBatchATest.option(d, "ygocraft.option.draw_two");
        assertEquals(hand + 2, d.handSize(0));
    }

    @Test
    void getYourGameOnDoublesHeroes() {
        RealDuel d = new RealDuel();
        CardInstance hero = d.monster("Elemental HERO Neos", 0), theirs = d.monster("Elemental HERO Neos", 1);
        d.activate(0, d.hand("Get Your Game On!", 0));
        d.settle();
        assertEquals(5000, d.atk(hero));
        assertEquals(2500, d.atk(theirs));
    }

    @Test
    void theWorldChampionshipPrizesNeedThreeTributesOfTheirType() {
        RealDuel d = new RealDuel();
        CardInstance chimaera = d.hand("Chimaera, the Master of Beasts", 0), emperor = d.hand("Emperor of Lightning", 0);
        CardInstance a = d.monster("Chrysalis Pantail", 0), b = d.monster("Chrysalis Pantail", 0), c = d.monster("Chrysalis Pantail", 0);
        assertFalse(summon(d, 0, emperor, a, b, c), "pas Tonnerre");
        assertTrue(summon(d, 0, chimaera, a, b, c));
    }
}
