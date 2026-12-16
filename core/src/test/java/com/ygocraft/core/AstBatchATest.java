package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** AST, lot A — Magies et Pièges à effet direct. */
class AstBatchATest {

    private static RealDuel main1() {
        return new RealDuel();
    }

    private static RealDuel started(RealDuel d) {
        d.advanceTo(1, Phase.MAIN1);
        return d;
    }

    @Test
    void goblinThiefBurnsAndHeals() {
        RealDuel d = main1();
        CardInstance c = d.hand("Goblin Thief", 0);
        started(d).activate(0, c);
        d.settle();
        assertEquals(8000 - 500, d.lp(1));
        assertEquals(8000 + 500, d.lp(0));
    }

    @Test
    void solarRayCountsOnlyMyFaceUpLightMonsters() {
        RealDuel d = main1();
        d.monster("Mystical Elf", 0);
        d.monster("Petit Angel", 0);
        d.monster("Summoned Skull", 0);
        d.monster("Mystical Elf", 1);                       // celui de l'adversaire ne compte pas
        CardInstance fd = d.monster("Petit Angel", 0, BattlePosition.FACE_DOWN_DEFENSE);   // face verso : ne compte pas
        CardInstance c = d.setCard("Solar Ray", 0);
        started(d).activate(0, c);
        d.settle();
        assertEquals(8000 - 1200, d.lp(1));
        assertNotNull(fd);
    }

    @Test
    void earthquakePutsFaceUpAttackersInDefenseBothSides() {
        RealDuel d = main1();
        CardInstance a = d.monster("Summoned Skull", 0), b = d.monster("Dark Magician", 1);
        CardInstance fd = d.monster("Beaver Warrior", 1, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance c = d.hand("Earthquake", 0);
        started(d).activate(0, c);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, a.position());
        assertEquals(BattlePosition.FACE_UP_DEFENSE, b.position());
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, fd.position(), "face verso inchangé");
    }

    @Test
    void earthquakeNeedsAFaceUpAttackPositionMonster() {
        RealDuel d = main1();
        d.monster("Summoned Skull", 0, BattlePosition.FACE_UP_DEFENSE);
        CardInstance c = d.hand("Earthquake", 0);
        assertFalse(started(d).canUse(0, c));
    }

    @Test
    void levelLimitAreaBKeepsLevelFourOrHigherInDefense() {
        RealDuel d = main1();
        CardInstance big = d.monster("Summoned Skull", 1), small = d.monster("Petit Angel", 1);
        CardInstance c = d.hand("Level Limit - Area B", 0);
        started(d).activate(0, c);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, big.position(), "Niveau 6 forcé en Défense");
        assertEquals(BattlePosition.FACE_UP_ATTACK, small.position(), "Niveau 3 inchangé");
    }

    @Test
    void desertSunlightFlipsMyMonstersFaceUpInDefense() {
        RealDuel d = main1();
        CardInstance a = d.monster("Summoned Skull", 0), b = d.monster("Beaver Warrior", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance foe = d.monster("Dark Magician", 1);
        CardInstance c = d.setCard("Desert Sunlight", 0);
        started(d).activate(0, c);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, a.position());
        assertEquals(BattlePosition.FACE_UP_DEFENSE, b.position());
        assertEquals(BattlePosition.FACE_UP_ATTACK, foe.position(), "l'adversaire n'est pas touché");
    }

    @Test
    void curseOfAnubisAffectsEffectMonstersOnly() {
        RealDuel d = main1();
        CardInstance eff = d.monster("Hayabusa Knight", 1), normal = d.monster("Summoned Skull", 1);
        CardInstance mine = d.monster("Kuriboh", 0);
        CardInstance c = d.setCard("Curse of Anubis", 0);
        started(d).activate(0, c);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, eff.position());
        assertEquals(BattlePosition.FACE_UP_DEFENSE, mine.position());
        assertEquals(BattlePosition.FACE_UP_ATTACK, normal.position());
        assertEquals(0, d.e.effectiveDef(eff), "DEF à 0 jusqu'à la fin du tour");
        assertFalse(d.submit(0, new Action.ChangePosition(mine.uid)).accepted(), "position verrouillée");
    }

    @Test
    void specialHurricaneNeedsADiscardAndDestroysSpecialSummonedMonsters() {
        RealDuel d = main1();
        CardInstance c = d.setCard("Special Hurricane", 0);
        started(d);
        assertFalse(d.canUse(0, c), "aucun monstre Invoqué Spécialement");
        CardInstance sp = d.grave("Beaver Warrior", 0);
        d.activate(0, d.hand("Monster Reborn", 0), sp);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, sp.zone());
        CardInstance normal = d.monster("Summoned Skull", 1);
        CardInstance fodder = d.hand("Sangan", 0);
        d.activate(0, c);
        d.ok(0, new Action.Select(java.util.List.of(fodder.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, fodder.zone(), "coût : 1 carte défaussée");
        assertEquals(ZoneType.GRAVEYARD, sp.zone());
        assertEquals(ZoneType.MONSTER_ZONE, normal.zone());
    }

    @Test
    void darkMagicAttackNeedsDarkMagicianAndWipesTheirBackrow() {
        RealDuel d = main1();
        CardInstance c = d.hand("Dark Magic Attack", 0);
        CardInstance t1 = d.setCard("Mirror Force", 1), t2 = d.setCard("Dark Hole", 1);
        started(d);
        assertFalse(d.canUse(0, c), "pas de Dark Magician");
        d.monster("Dark Magician", 0);
        d.activate(0, c);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, t1.zone());
        assertEquals(ZoneType.GRAVEYARD, t2.zone());
    }

    @Test
    void burstStreamKillsTheirMonstersAndGroundsBlueEyes() {
        RealDuel d = main1();
        CardInstance c = d.hand("Burst Stream of Destruction", 0);
        CardInstance blue = d.monster("Blue-Eyes White Dragon", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        started(d).activate(0, c);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, foe.zone());
        assertEquals(ZoneType.MONSTER_ZONE, blue.zone());
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertFalse(d.e.state().phase() == Phase.BATTLE && d.submit(0, new Action.DeclareAttack(blue.uid, Action.DeclareAttack.DIRECT)).accepted(),
                "Blue-Eyes ne peut pas attaquer ce tour");
    }

    @Test
    void microRayDropsDefenseToZeroUntilEndOfTurn() {
        RealDuel d = main1();
        CardInstance foe = d.monster("Giant Soldier of Stone", 1, BattlePosition.FACE_UP_DEFENSE);
        CardInstance c = d.setCard("Micro Ray", 0);
        started(d).activate(0, c, foe);
        d.settle();
        assertEquals(0, d.e.effectiveDef(foe));
    }

    @Test
    void drainingShieldNegatesTheAttackAndGainsItsAtk() {
        RealDuel d = main1();
        CardInstance atk = d.monster("Summoned Skull", 1);
        CardInstance mine = d.monster("Beaver Warrior", 0);
        CardInstance c = d.setCard("Draining Shield", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(atk.uid, mine.uid));
        d.activate(0, c, atk);
        d.settle();
        assertEquals(8000 + 2500, d.lp(0));
        assertEquals(ZoneType.MONSTER_ZONE, mine.zone(), "attaque annulée");
    }

    @Test
    void mystikWokTributesAndGainsAtkOrDef() {
        RealDuel d = main1();
        CardInstance m = d.monster("Giant Soldier of Stone", 0);
        CardInstance c = d.hand("Mystik Wok", 0);
        started(d).activate(0, c);
        d.ok(0, new Action.Select(java.util.List.of(m.uid)));
        PgdBatchATest.option(d, "ygocraft.option.def");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, m.zone());
        assertEquals(8000 + 2000, d.lp(0));
    }

    @Test
    void orderToChargeTributesANormalAndDestroysAMonster() {
        RealDuel d = main1();
        CardInstance mine = d.monster("Beaver Warrior", 0), eff = d.monster("Kuriboh", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        CardInstance c = d.hand("Order to Charge", 0);
        started(d);
        assertThrows(AssertionError.class, () -> d.activate(0, c, eff), "un monstre à effet n'est pas ciblable");
        d.activate(0, c, mine);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, mine.zone());
        assertEquals(ZoneType.GRAVEYARD, foe.zone());
    }

    @Test
    void orderToSmashNeedsLevelTwoOrLowerNormal() {
        RealDuel d = main1();
        CardInstance big = d.monster("Beaver Warrior", 0), small = d.monster("Skull Servant", 0);
        CardInstance t1 = d.setCard("Mirror Force", 1), t2 = d.setCard("Dark Hole", 1), t3 = d.setCard("Trap Hole", 1);
        CardInstance c = d.setCard("Order to Smash", 0);
        started(d);
        assertThrows(AssertionError.class, () -> d.activate(0, c, big));
        d.activate(0, c, small);
        d.passAll();
        d.ok(0, new Action.Select(java.util.List.of(t1.uid, t2.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, small.zone());
        assertEquals(ZoneType.GRAVEYARD, t1.zone());
        assertEquals(ZoneType.GRAVEYARD, t2.zone());
        assertEquals(ZoneType.SPELL_TRAP_ZONE, t3.zone(), "« jusqu'à 2 »");
    }

    @Test
    void soulReversalReturnsAFlipMonsterToTheDeckTop() {
        RealDuel d = main1();
        CardInstance flip = d.grave("Man-Eater Bug", 0), other = d.grave("Kuriboh", 0), foes = d.grave("Bite Shoes", 1);
        CardInstance c = d.hand("Soul Reversal", 0);
        started(d);
        assertThrows(AssertionError.class, () -> d.activate(0, c, other));
        assertThrows(AssertionError.class, () -> d.activate(0, c, foes));
        d.activate(0, c, flip);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, other.zone());
        assertEquals("Man-Eater Bug", d.e.state().player(0).deck().getFirst().data.name(), "au sommet du Deck");
    }

    @Test
    void beckoningLightDiscardsTheHandAndRecoversLightMonsters() {
        RealDuel d = main1();
        d.grave("Mystical Elf", 0);
        d.grave("Petit Angel", 0);
        d.grave("Summoned Skull", 0);
        CardInstance c = d.setCard("Beckoning Light", 0);
        started(d);
        d.e.state().player(0).hand().forEach(h -> d.e.state().moveCard(h, ZoneType.DECK, 0, -1));
        CardInstance h1 = d.hand("Sangan", 0), h2 = d.hand("Kuriboh", 0), h3 = d.hand("Hayabusa Knight", 0);
        d.activate(0, c);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, h1.zone());
        assertEquals(ZoneType.GRAVEYARD, h3.zone());
        var hand = d.e.state().player(0).hand();
        assertEquals(2, hand.size(), "2 LIGHT au Cimetière : on n'en récupère pas plus");
        assertTrue(hand.stream().allMatch(x -> x.data.name().equals("Mystical Elf") || x.data.name().equals("Petit Angel")));
        assertNotNull(h2);
    }
}
