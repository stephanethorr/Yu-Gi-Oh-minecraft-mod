package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** STBL / STOR, lot D : Watt, D.D. Sprite, Needle Ball, Cyber Shield. */
class StblDWattTest {
    /** Main Phase 1 du tour 3 (le joueur 0 peut attaquer), mains vides. */
    static RealDuel main() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    static void hit(RealDuel d, CardInstance a, CardInstance target) {
        attack(d, a, target);
        d.settle();
    }

    static int damage(RealDuel d, int p) { return 8000 - d.lp(p); }

    @Test
    void wattgiraffeSilencesTriggeringTrapsToo() {
        RealDuel d = main();
        CardInstance giraffe = d.monster("Wattgiraffe", 0), statue = d.setCard("Statue of the Wicked", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(giraffe.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        d.ok(0, new Action.NextPhase());
        d.settle();
        d.activate(0, d.hand("Mystical Space Typhoon", 0), statue);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, statue));
        assertTrue(d.e.state().player(1).monsters().isEmpty(), "pas de Jeton : l'adversaire ne peut rien activer");
    }

    @Test
    void wattkiwiShieldsOnlyAttackingWatts() {
        RealDuel d = main();
        d.monster("Wattkiwi", 0);
        CardInstance fox = d.monster("Wattfox", 0), foe = d.monster("Gemini Elf", 1);
        hit(d, fox, foe);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fox), "attaquant Watt : non détruit");
        assertEquals(1100, damage(d, 0));
    }

    @Test
    void wattkiwiDoesNotShieldADefendingWatt() {
        RealDuel d = main();
        d.monster("Wattkiwi", 1);
        CardInstance fox = d.monster("Wattfox", 1), elf = d.monster("Gemini Elf", 0);
        hit(d, elf, fox);
        assertEquals(ZoneType.GRAVEYARD, zone(d, fox));
    }

    @Test
    void watthopperHidesTheOtherWatts() {
        RealDuel d = main();
        CardInstance hopper = d.monster("Watthopper", 1), fox = d.monster("Wattfox", 1), elf = d.monster("Gemini Elf", 0);
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(elf.uid, fox.uid)).accepted());
        assertFalse(d.submit(0, new Action.DeclareAttack(elf.uid, Action.DeclareAttack.DIRECT)).accepted());
        d.ok(0, new Action.DeclareAttack(elf.uid, hopper.uid));
    }

    @Test
    void watthopperStopsOpposingTargetsButNotItself() {
        RealDuel d = main();
        CardInstance hopper = d.monster("Watthopper", 1), fox = d.monster("Wattfox", 1), tribute = d.hand("Fissure", 0);
        CardInstance cuff = d.hand("Book of Moon", 0);
        var offered = d.offer(0, cuff).orElseThrow().targetCandidates();
        assertFalse(offered.contains(fox.uid));
        assertTrue(offered.contains(hopper.uid));
    }

    @Test
    void wattdragonflyCallsAWattWhenTheOpponentDestroysIt() {
        RealDuel d = main();
        CardInstance fly = d.monster("Wattdragonfly", 1), elf = d.monster("Gemini Elf", 0), fox = d.deck("Wattfox", 1);
        attack(d, elf, fly);
        fire(d, fly);
        pick(d, fox);
        option(d, 0);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fox));
    }

    @Test
    void wattdragonflyIgnoresItsOwnersDestruction() {
        RealDuel d = main();
        d.monster("Wattdragonfly", 0);
        d.deck("Wattfox", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertTrue(d.where(0, ZoneType.MONSTER_ZONE, c -> true).isEmpty());
    }

    @Test
    void wattsquirrelAttacksTwiceAndNegatesWhatItFought() {
        RealDuel d = main();
        CardInstance squirrel = d.monster("Wattsquirrel", 0), fly = d.monster("Wattdragonfly", 1);
        d.deck("Wattfox", 1);
        attack(d, squirrel, fly);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, squirrel), "700 contre 900");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fly));
    }

    @Test
    void wattsquirrelNegatesASurvivorAndAttacksTwice() {
        RealDuel d = main();
        CardInstance squirrel = d.monster("Wattsquirrel", 0), sabre = d.monster("Neo Flamvell Sabre", 1);
        assertEquals(2100, d.atk(sabre));
        hit(d, squirrel, sabre);
        assertEquals(1500, d.atk(sabre), "effets annulés après le calcul");
        CardInstance other = d.monster("Wattsquirrel", 0);
        d.ok(0, new Action.DeclareAttack(other.uid, sabre.uid));
        d.settle();
        CardInstance third = d.monster("Wattsquirrel", 0);
        d.e.state().moveCard(sabre, ZoneType.GRAVEYARD, 1, -1);
        d.ok(0, new Action.DeclareAttack(third.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        d.ok(0, new Action.DeclareAttack(third.uid, Action.DeclareAttack.DIRECT));
    }

    @Test
    void wattsquirrelBlocksADestroyedDragonfly() {
        RealDuel d = main();
        CardInstance squirrel = d.monster("Wattsquirrel", 0), fly = d.monster("Wattdragonfly", 1);
        d.deck("Wattfox", 1);
        CardInstance axe = d.hand("Axe of Despair", 0);
        d.activate(0, axe, squirrel);
        d.settle();
        attack(d, squirrel, fly);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, fly));
        assertTrue(d.where(1, ZoneType.MONSTER_ZONE, c -> true).isEmpty(), "Dragonfly annulée : pas d'Invocation");
    }

    @Test
    void wattcastleDrainsWhoeverAttacksAWattAfterCalculation() {
        RealDuel d = main();
        field(d, "Wattcastle", 1);
        CardInstance fox = d.monster("Wattfox", 1), elf = d.monster("Gemini Elf", 0);
        hit(d, elf, fox);
        assertEquals(1100, damage(d, 1), "les dommages sont calculés avant la perte");
        assertEquals(900, d.atk(elf));
    }

    @Test
    void wattcastleIgnoresOtherTargets() {
        RealDuel d = main();
        field(d, "Wattcastle", 1);
        CardInstance beaver = d.monster("Beaver Warrior", 1), elf = d.monster("Gemini Elf", 0);
        hit(d, elf, beaver);
        assertEquals(1900, d.atk(elf));
    }

    @Test
    void wattjustmentBoostsNegatesAndDraws() {
        RealDuel d = main();
        CardInstance squirrel = d.monster("Wattsquirrel", 0), gear = d.hand("Wattjustment", 0);
        d.monster("Wattgiraffe", 0);
        var offered = d.offer(0, gear).orElseThrow().targetCandidates();
        assertEquals(List.of(squirrel.uid), offered, "Niveau 3 ou moins seulement");
        d.activate(0, gear, squirrel);
        d.settle();
        assertEquals(1500, d.atk(squirrel));
        int before = d.handSize(0);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(squirrel.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(before + 1, d.handSize(0));
        assertFalse(d.submit(0, new Action.DeclareAttack(squirrel.uid, Action.DeclareAttack.DIRECT)).accepted(), "effets annulés : 1 attaque");
    }

    @Test
    void wattkeeperRevivesUntilTheEndPhase() {
        RealDuel d = main();
        CardInstance fox = d.grave("Wattfox", 0), keeper = d.setCard("Wattkeeper", 0);
        d.activate(0, keeper, fox);
        d.passAll();
        option(d, 0);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fox));
        d.endTurn();
        assertEquals(ZoneType.GRAVEYARD, zone(d, fox));
    }

    @Test
    void wattberyxDiscardsOnlyOnDirectDamage() {
        RealDuel d = main();
        CardInstance berry = d.monster("Wattberyx", 0);
        d.hand("Fissure", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(berry.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(0, d.handSize(1));
        assertEquals(1, d.graveSize(1));
    }

    @Test
    void wattberyxDoesNothingWhenItBattlesAMonster() {
        RealDuel d = main();
        CardInstance berry = d.monster("Wattberyx", 0), hopper = d.monster("Watthopper", 1);
        d.hand("Fissure", 1);
        hit(d, berry, hopper);
        assertEquals(300, damage(d, 1));
        assertEquals(1, d.handSize(1));
    }

    @Test
    void wattmoleDestroysAFaceDownDefenderWithoutFlippingIt() {
        RealDuel d = main();
        CardInstance mole = d.monster("Wattmole", 0), ball = d.monster("Needle Ball", 1, DOWN);
        attack(d, mole, ball);
        fire(d, mole);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, ball));
        assertEquals(0, damage(d, 0), "ni FLIP ni calcul");
        assertEquals(8000, d.lp(1));
    }

    @Test
    void wattmoleMayLetTheBattleHappen() {
        RealDuel d = main();
        CardInstance mole = d.monster("Wattmole", 0), ball = d.monster("Needle Ball", 1, DOWN);
        attack(d, mole, ball);
        d.settle();
        assertEquals(700, damage(d, 0), "0 contre DEF 700");
    }

    @Test
    void needleBallPaysToBurn() {
        RealDuel d = main();
        CardInstance ball = d.monster("Needle Ball", 1, DOWN), elf = d.monster("Gemini Elf", 0);
        attack(d, elf, ball);
        fire(d, ball);
        d.settle();
        assertEquals(2000, damage(d, 1));
        assertEquals(1000, damage(d, 0));
    }

    @Test
    void watthydraStashesACardForItsSecondStandby() {
        RealDuel d = main();
        CardInstance fox = d.hand("Wattkiwi", 0);
        CardInstance giraffe = d.monster("Wattgiraffe", 0), kiwi = d.monster("Wattkiwi", 0), hydra = extra(d, "Watthydra", 0);
        CardInstance keep = d.deck("Fissure", 0);
        SynchroTest.synchro(d, hydra, kiwi, giraffe);
        d.settle();
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(hydra.uid, Action.DeclareAttack.DIRECT));
        d.passAll();
        for (int i = 0; i < 20 && !(d.decision() instanceof PendingDecision.SelectCards); i++) d.settleOneForTest();
        pick(d, keep);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, keep));
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.BANISHED, zone(d, keep), "1re Standby Phase");
        d.advanceTo(7, Phase.MAIN1);
        assertEquals(ZoneType.HAND, zone(d, keep));
    }

    @Test
    void watthydraCanAttackDirectlyPastMonsters() {
        RealDuel d = main();
        CardInstance giraffe = d.monster("Wattgiraffe", 0), kiwi = d.monster("Wattkiwi", 0), hydra = extra(d, "Watthydra", 0);
        d.monster("Gemini Elf", 1);
        SynchroTest.synchro(d, hydra, kiwi, giraffe);
        d.settle();
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(hydra.uid, Action.DeclareAttack.DIRECT));
    }

    @Test
    void wattkeyLetsWattsAttackDirectlyThisTurnOnly() {
        RealDuel d = main();
        CardInstance key = d.hand("Wattkey", 0);
        assertFalse(d.canUse(0, key), "aucun Watt");
        CardInstance fox = d.monster("Wattfox", 0), elf = d.monster("Gemini Elf", 0);
        d.monster("Beaver Warrior", 1);
        d.activate(0, key);
        d.settle();
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(elf.uid, Action.DeclareAttack.DIRECT)).accepted());
        d.ok(0, new Action.DeclareAttack(fox.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(800, damage(d, 1));
        d.advanceTo(5, Phase.MAIN1);
        d.toBattle(5);
        assertFalse(d.submit(0, new Action.DeclareAttack(fox.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void ddSpriteBanishesAndReturnsAtTheNextStandby() {
        RealDuel d = main();
        CardInstance elf = d.monster("Gemini Elf", 0, DEF), sprite = d.hand("D.D. Sprite", 0);
        procedure(d, 0, sprite, elf);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, sprite));
        assertEquals(ZoneType.BANISHED, zone(d, elf));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.BANISHED, zone(d, elf), "Standby de l'adversaire : rien");
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, elf));
        assertEquals(DEF, now(d, elf).position());
    }

    @Test
    void ddSpriteStillReturnsTheMonsterAfterLeaving() {
        RealDuel d = main();
        CardInstance elf = d.monster("Gemini Elf", 0), sprite = d.hand("D.D. Sprite", 0);
        procedure(d, 0, sprite, elf);
        d.settle();
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, elf));
    }

    @Test
    void ddSpriteNeedsAFaceUpMonsterButCanBeNormalSummoned() {
        RealDuel d = main();
        CardInstance down = d.monster("Gemini Elf", 0, DOWN), sprite = d.hand("D.D. Sprite", 0);
        assertFalse(tryProcedure(d, 0, sprite, down));
        assertTrue(tryNormal(d, 0, sprite));
    }

    @Test
    void cyberShieldOnlyFitsHarpies() {
        RealDuel d = main();
        CardInstance shield = d.hand("Cyber Shield", 0);
        d.monster("Gemini Elf", 0);
        assertFalse(d.canUse(0, shield));
        CardInstance harpie = d.monster("Harpie Lady 1", 0), sisters = d.monster("Harpie Lady Sisters", 0);
        assertEquals(java.util.Set.of(harpie.uid, sisters.uid), java.util.Set.copyOf(d.offer(0, shield).orElseThrow().targetCandidates()));
        int before = d.atk(harpie);
        d.activate(0, shield, harpie);
        d.settle();
        assertEquals(before + 500, d.atk(harpie));
    }
}
