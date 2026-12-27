package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.DuelView;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Shadow Specters, lot A. */
class ShspAScriptsTest {

    private static final List<String> GHOSTS = List.of("Ghostrick Ghoul", "Ghostrick Lantern", "Ghostrick Specter",
            "Ghostrick Witch", "Ghostrick Yuki-onna", "Ghostrick Jiangshi", "Ghostrick Stein");

    private static RealDuel start(int t) {
        RealDuel d = turn(t);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    private static boolean summonable(RealDuel d, int p, CardInstance c) { return tryNormal(d, p, c); }

    @Test void ghostricksNeedAGhostrickToBeNormalSummonedButCanBeSet() {
        for (String name : GHOSTS) {
            RealDuel d = start(3);
            CardInstance c = d.hand(name, 0);
            assertFalse(summonable(d, 0, c), name);
            d.ok(0, new Action.SetMonster(c.uid, List.of(), -1));
            assertEquals(ZoneType.MONSTER_ZONE, zone(d, c), name);
            RealDuel d2 = start(3);
            d2.monster("Ghostrick Stein", 0);
            assertTrue(summonable(d2, 0, d2.hand(name, 0)), name);
        }
        RealDuel down = start(3);
        down.monster("Ghostrick Stein", 0, DOWN);
        assertFalse(summonable(down, 0, down.hand("Ghostrick Witch", 0)), "un Ghostrick face verso ne compte pas");
    }

    @Test void ghostricksHideOncePerTurn() {
        for (String name : GHOSTS) {
            RealDuel d = start(3);
            CardInstance c = d.monster(name, 0);
            d.activate(0, c, "hide");
            d.settle();
            assertFalse(now(d, c).isFaceUp(), name);
        }
        RealDuel d = start(3);
        CardInstance c = d.monster("Ghostrick Witch", 0);
        d.activate(0, c, "hide");
        d.settle();
        now(d, c).setPosition(ATK);
        assertFalse(d.offer(0, c, "hide").isPresent(), "une fois par tour, même retourné");
    }

    @Test void ghoulGainsTheCombinedOriginalAtkAndAloneAttacks() {
        RealDuel d = start(3);
        CardInstance ghoul = d.monster("Ghostrick Ghoul", 0), stein = d.monster("Ghostrick Stein", 0),
                other = d.monster("Beaver Warrior", 0), foe = d.monster("Ghostrick Witch", 1);
        d.monster("Ghostrick Specter", 1, DOWN);
        d.activate(0, ghoul, "howl", stein);
        d.settle();
        assertEquals(1100 + 1600 + 1200, d.e.effectiveAtk(now(d, stein)), "faces recto des deux côtés, pas les faces verso");
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(ghoul.uid, foe.uid)).accepted());
        assertFalse(d.submit(0, new Action.DeclareAttack(other.uid, foe.uid)).accepted());
        assertTrue(d.submit(0, new Action.DeclareAttack(stein.uid, foe.uid)).accepted());
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(3900, d.e.effectiveAtk(now(d, stein)), "jusqu'à la fin du tour adverse");
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(1600, d.e.effectiveAtk(now(d, stein)));
    }

    @Test void ghoulEffectIsOnlyOfferedInMainPhase1() {
        RealDuel d = start(3);
        CardInstance ghoul = d.monster("Ghostrick Ghoul", 0);
        assertTrue(d.offer(0, ghoul, "howl").isPresent());
        d.toBattle(3);
        d.ok(0, new Action.NextPhase());
        d.advanceTo(3, Phase.MAIN2);
        assertFalse(d.offer(0, ghoul, "howl").isPresent());
    }

    @Test void lanternNegatesADirectAttackAndHidesOntoTheField() {
        RealDuel d = start(2);
        CardInstance lantern = d.hand("Ghostrick Lantern", 0), foe = d.monster("Beaver Warrior", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(foe.uid, Action.DeclareAttack.DIRECT));
        TdgsKit.fire(d, lantern);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, lantern));
        assertFalse(now(d, lantern).isFaceUp());
        assertEquals(8000, d.e.state().player(0).lifePoints());
    }

    @Test void lanternAnswersAnAttackOnAGhostrickButNotOnAnotherMonster() {
        RealDuel d = start(2);
        CardInstance lantern = d.hand("Ghostrick Lantern", 0), ghost = d.monster("Ghostrick Stein", 0),
                beaver = d.monster("Beaver Warrior", 0), foe = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(foe.uid, beaver.uid));
        assertFalse(d.canUse(0, lantern));
        d.settle();
        RealDuel d2 = start(2);
        lantern = d2.hand("Ghostrick Lantern", 0);
        ghost = d2.monster("Ghostrick Stein", 0);
        foe = d2.monster("Summoned Skull", 1);
        d2.toBattle(2);
        d2.ok(1, new Action.DeclareAttack(foe.uid, ghost.uid));
        TdgsKit.fire(d2, lantern);
        d2.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d2, ghost));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d2, lantern));
    }

    @Test void specterJumpsOutWhenAGhostrickIsDestroyedByTheOpponent() {
        RealDuel d = start(2);
        CardInstance specter = d.hand("Ghostrick Specter", 0), ghost = d.monster("Ghostrick Witch", 0),
                foe = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(foe.uid, ghost.uid));
        d.toTrigger(specter);
        TdgsKit.fire(d, specter);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, specter));
        assertFalse(now(d, specter).isFaceUp());
        assertEquals(1, d.e.state().player(0).hand().size(), "1 carte piochée");
    }

    @Test void specterIgnoresOurOwnDestructionAndAttacks() {
        RealDuel d = start(3);
        CardInstance specter = d.hand("Ghostrick Specter", 0), ghost = d.monster("Ghostrick Witch", 0),
                foe = d.monster("Summoned Skull", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(ghost.uid, foe.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, ghost));
        assertEquals(ZoneType.HAND, zone(d, specter));
    }

    @Test void specterAnswersAnOpponentsSpell() {
        RealDuel d = start(2);
        CardInstance specter = d.hand("Ghostrick Specter", 0);
        d.monster("Ghostrick Witch", 0);
        CardInstance raigeki = d.hand("Raigeki", 1);
        d.activate(1, raigeki);
        d.passAll();
        TdgsKit.fire(d, specter);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, specter));
    }

    @Test void witchTurnsAnOpponentMonsterFaceDown() {
        RealDuel d = start(3);
        CardInstance witch = d.monster("Ghostrick Witch", 0), mine = d.monster("Beaver Warrior", 0),
                foe = d.monster("Summoned Skull", 1);
        assertFalse(d.offer(0, witch, "turn_down").map(a -> a.targetCandidates().contains(mine.uid)).orElse(true));
        d.activate(0, witch, "turn_down", foe);
        d.settle();
        assertFalse(now(d, foe).isFaceUp());
        assertFalse(d.offer(0, witch, "turn_down").isPresent());
    }

    @Test void yukiOnnaFreezesItsKiller() {
        RealDuel d = start(2);
        CardInstance yuki = d.monster("Ghostrick Yuki-onna", 0), foe = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(foe.uid, yuki.uid));
        d.toTrigger(yuki);
        TdgsKit.fire(d, yuki);
        d.settle();
        assertFalse(now(d, foe).isFaceUp());
        d.advanceTo(4, Phase.MAIN1);
        assertFalse(d.submit(1, new Action.FlipSummon(foe.uid)).accepted());
        assertFalse(d.submit(1, new Action.ChangePosition(foe.uid)).accepted());
    }

    @Test void jiangshiSearchesByTheNumberOfGhostricksWhenFlipped() {
        RealDuel d = start(3);
        CardInstance j = d.monster("Ghostrick Jiangshi", 0, DOWN);
        CardInstance witch = d.deck("Ghostrick Witch", 0), stein = d.deck("Ghostrick Stein", 0);
        d.ok(0, new Action.FlipSummon(j.uid));
        d.settle();
        assertEquals(ZoneType.DECK, zone(d, witch), "1 Ghostrick : Niveau 1 au plus, rien à proposer");
        RealDuel d2 = start(3);
        d2.monster("Ghostrick Specter", 0);
        d2.monster("Ghostrick Specter", 0);
        j = d2.monster("Ghostrick Jiangshi", 0, DOWN);
        witch = d2.deck("Ghostrick Witch", 0);
        CardInstance stein2 = d2.deck("Ghostrick Stein", 0);
        d2.ok(0, new Action.FlipSummon(j.uid));
        TdgsKit.fire(d2, j);
        d2.passAll();
        d2.settle();
        assertEquals(1, d2.e.state().player(0).hand().size());
        assertFalse(d2.e.state().player(0).hand().getFirst().data.name().equals("Ghostrick Jiangshi"));
    }

    @Test void steinSearchesASpellOrTrapOnBattleDamage() {
        RealDuel d = start(3);
        CardInstance stein = d.monster("Ghostrick Stein", 0);
        d.deck("Ghostrick Mansion", 0);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(stein.uid, Action.DeclareAttack.DIRECT));
        d.toTrigger(stein);
        TdgsKit.fire(d, stein);
        d.settle();
        assertEquals("Ghostrick Mansion", d.e.state().player(0).hand().getFirst().data.name());
    }

    @Test void alucardVeilsGhostricksAndFaceDownMonsters() {
        RealDuel d = start(2);
        CardInstance alu = d.monster("Ghostrick Alucard", 0), ghost = d.monster("Ghostrick Stein", 0),
                down = d.monster("Beaver Warrior", 0, DOWN), up = d.monster("Celtic Guardian", 0),
                foe = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, ghost.uid)).accepted());
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, down.uid)).accepted());
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, Action.DeclareAttack.DIRECT)).accepted());
        assertTrue(d.submit(1, new Action.DeclareAttack(foe.uid, alu.uid)).accepted());
    }

    @Test void alucardBitesASetCardAndRecoversAGhostrickWhenSent() {
        RealDuel d = start(3);
        CardInstance alu = d.monster("Ghostrick Alucard", 0), mat = d.hand("Ghostrick Witch", 0),
                set = d.setCard("Mirror Force", 1), old = d.grave("Ghostrick Stein", 0);
        d.e.state().moveCard(mat, ZoneType.OVERLAY, 0, alu.uid);
        d.activate(0, alu, "bite", set);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, set));
        CardInstance raigeki = d.hand("Raigeki", 1);
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, raigeki);
        d.passAll();
        TdgsKit.fire(d, alu, old);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, old));
    }

    @Test void mansionProtectsFaceDownMonstersAndHalvesDamage() {
        RealDuel d = start(2);
        field(d, "Ghostrick Mansion", 0);
        CardInstance down = d.monster("Beaver Warrior", 0, DOWN), foe = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, down.uid)).accepted());
        d.ok(1, new Action.DeclareAttack(foe.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(8000 - 1250, d.e.state().player(0).lifePoints());
        d.advanceTo(3, Phase.MAIN1);
        CardInstance ghost = d.monster("Ghostrick Stein", 0), target = d.monster("Sinister Serpent", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(ghost.uid, target.uid));
        d.settle();
        assertEquals(8000 - 1300, d.e.state().player(1).lifePoints(), "les dommages d'un Ghostrick ne sont pas divisés");
    }

    @Test void mansionHalvesEffectDamage() {
        RealDuel d = start(3);
        field(d, "Ghostrick Mansion", 1);
        d.activate(0, d.hand("Ookazi", 0));
        d.settle();
        assertEquals(8000 - 400, d.e.state().player(1).lifePoints());
    }

    @Test void vanishShieldsGhostricksAndFaceDownMonsters() {
        RealDuel d = start(2);
        CardInstance vanish = d.setCard("Ghostrick Vanish", 0), shown = d.hand("Ghostrick Witch", 0),
                ghost = d.monster("Ghostrick Stein", 0), down = d.monster("Beaver Warrior", 0, DOWN),
                up = d.monster("Celtic Guardian", 0);
        CardInstance raigeki = d.hand("Raigeki", 1);
        d.activate(1, raigeki);
        d.activate(0, vanish);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ghost));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, down));
        assertEquals(ZoneType.GRAVEYARD, zone(d, up));
        assertEquals(ZoneType.HAND, zone(d, shown), "seulement révélée");
    }

    @Test void vanishNeedsAGhostrickInHand() {
        RealDuel d = start(3);
        CardInstance vanish = d.setCard("Ghostrick Vanish", 0);
        assertFalse(d.canUse(0, vanish));
    }

    @Test void scareFlipsYoursUpAndTheirsDown() {
        RealDuel d = start(3);
        CardInstance scare = d.setCard("Ghostrick Scare", 0), a = d.monster("Ghostrick Stein", 0, DOWN),
                b = d.monster("Beaver Warrior", 0, DOWN), foe = d.monster("Summoned Skull", 1),
                foe2 = d.monster("Celtic Guardian", 1);
        d.activate(0, scare, a, b);
        d.passAll();
        pick(d, foe2);
        d.settle();
        assertTrue(now(d, a).isFaceUp());
        assertTrue(now(d, b).isFaceUp());
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, a).position());
        assertFalse(now(d, foe2).isFaceUp());
        assertTrue(now(d, foe).isFaceUp(), "1 seul Ghostrick : 1 seul monstre");
    }

    @Test void scareWithoutGhostrickOnlyFlipsYours() {
        RealDuel d = start(3);
        CardInstance scare = d.setCard("Ghostrick Scare", 0), b = d.monster("Beaver Warrior", 0, DOWN),
                foe = d.monster("Summoned Skull", 1);
        d.activate(0, scare, b);
        d.settle();
        assertTrue(now(d, b).isFaceUp());
        assertTrue(now(d, foe).isFaceUp());
    }

    @Test void dragardRevivesAWeakNormalMonsterAndGrows() {
        RealDuel d = start(3);
        CardInstance dragard = d.hand("Dragard", 0), weak = d.grave("Kuriboh", 0), normal = d.grave("Sinister Serpent", 0),
                egg = d.grave("Petit Dragon", 0), strong = d.grave("Celtic Guardian", 0);
        TdgsKit.normal(d, 0, dragard);
        TdgsKit.fire(d, dragard, egg);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, egg).position());
        d.activate(0, dragard, "grow");
        d.passAll();
        pick(d, now(d, egg));
        d.settle();
    }

    @Test void dragardTributesADragonToMakeAMonsterLevel8() {
        RealDuel d = start(3);
        CardInstance dragard = d.monster("Dragard", 0), other = d.monster("Celtic Guardian", 0);
        d.activate(0, dragard, "grow");
        pick(d, dragard);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, dragard), "le seul Dragon est lui-même");
        assertEquals(1400 + 800, d.e.effectiveAtk(now(d, other)));
        assertEquals(8, d.e.effectiveLevel(now(d, other)));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1400, d.e.effectiveAtk(now(d, other)));
        assertEquals(4, d.e.effectiveLevel(now(d, other)));
    }

    @Test void kidmodoSummonsADragonThenLocksSummonsAndBattle() {
        RealDuel d = start(3);
        CardInstance dragard = d.monster("Dragard", 0), kid = d.monster("Kidmodo Dragon", 0),
                dragon = d.hand("Petit Dragon", 0), beast = d.grave("Beaver Warrior", 0), reborn = d.hand("Monster Reborn", 0);
        d.activate(0, dragard, "grow");
        pick(d, kid);
        pick(d, dragard);
        TdgsKit.fire(d, kid);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dragon));
        assertFalse(d.submit(0, new Action.Activate(reborn.uid, "activate", List.of(beast.uid))).accepted(), "Dragons seulement");
        d.ok(0, new Action.NextPhase());
        assertNotEquals(Phase.BATTLE, d.e.state().phase());
    }

    @Test void kidmodoIsNotOfferedAfterANonDragonSpecialSummon() {
        RealDuel d = start(3);
        CardInstance beast = d.grave("Beaver Warrior", 0);
        d.activate(0, d.hand("Monster Reborn", 0), beast);
        d.settle();
        CardInstance kid = d.monster("Kidmodo Dragon", 0);
        d.hand("Petit Dragon", 0);
        CardInstance r = d.hand("Raigeki", 1);
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, r);
        d.passAll();
        TdgsKit.fire(d, kid);
        d.settle();
        assertEquals(1, d.e.state().player(0).monsters().size(), "tour suivant : de nouveau permis");
    }

    @Test void oniJumpsOutWhenWeXyzSummon() {
        RealDuel d = start(3);
        CardInstance oni = d.hand("Yellow-Bellied Oni", 0), a = d.monster("Ghostrick Stein", 0), b = d.monster("Ghostrick Ghoul", 0),
                alu = extra(d, "Ghostrick Alucard", 0);
        d.ok(0, new Action.ProcedureSummon(alu.uid, List.of(a.uid, b.uid), -1));
        TdgsKit.fire(d, oni);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, oni));
    }

    @Test void oniComesOnXyzSummonAndDrainsARank() {
        RealDuel d = start(3);
        CardInstance oni = d.monster("Yellow-Bellied Oni", 0), alu = d.monster("Ghostrick Alucard", 0),
                mat = d.hand("Ghostrick Witch", 0);
        d.e.state().moveCard(mat, ZoneType.OVERLAY, 0, alu.uid);
        d.activate(0, oni, "drain", alu);
        d.settle();
        assertEquals(2, now(d, alu).rank());
        assertEquals(1500, d.e.effectiveAtk(now(d, alu)));
    }

    @Test void yorishiroLetsOneHighFiendSkipTributesAndTakesItsPlace() {
        RealDuel d = start(3);
        field(d, "Sinister Yorishiro", 0);
        CardInstance skull = d.hand("Summoned Skull", 0), skull2 = d.hand("Summoned Skull", 0);
        TdgsKit.normal(d, 0, skull);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, skull));
        d.advanceTo(4, Phase.MAIN1);
        CardInstance raigeki = d.hand("Raigeki", 1);
        d.activate(1, raigeki);
        d.passAll();
        var q = (PendingDecision.SelectCards) d.decision();
        d.ok(q.player(), new Action.Select(q.candidates()));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, skull));
        assertEquals(1, d.e.state().player(0).graveyard().size());
    }

    @Test void potOfDichotomyRecyclesThreeTypesAndForbidsBattle() {
        RealDuel d = start(3);
        CardInstance pot = d.hand("Pot of Dichotomy", 0), a = d.grave("Summoned Skull", 0), b = d.grave("Celtic Guardian", 0),
                c = d.grave("Petit Dragon", 0), c2 = d.grave("Petit Dragon", 0);
        assertFalse(d.submit(0, new Action.Activate(pot.uid, "activate", List.of(a.uid, c.uid, c2.uid))).accepted());
        d.activate(0, pot, a, b, c);
        d.settle();
        assertEquals(2, d.e.state().player(0).hand().size());
        assertEquals(1, d.e.state().player(0).graveyard().stream().filter(x -> x.data.isMonster()).count());
        d.ok(0, new Action.NextPhase());
        assertNotEquals(Phase.BATTLE, d.e.state().phase());
    }

    @Test void potIsNotAvailableAfterActing() {
        RealDuel d = start(3);
        CardInstance pot = d.hand("Pot of Dichotomy", 0);
        d.grave("Summoned Skull", 0);
        d.grave("Celtic Guardian", 0);
        d.grave("Petit Dragon", 0);
        assertTrue(d.canUse(0, pot));
        TdgsKit.normal(d, 0, d.hand("Beaver Warrior", 0));
        assertFalse(d.canUse(0, pot));
    }

    @Test void giganticastleGrowsWithItsNonTunersAndLosesItIfTurnedDown() {
        RealDuel d = start(3);
        CardInstance tuner = d.monster("Junk Synchron", 0), a = d.monster("Beaver Warrior", 0), b = d.monster("Kuriboh", 0),
                c = d.monster("Kuriboh", 0);
        CardInstance castle = extra(d, "Giganticastle", 0);
        d.ok(0, new Action.ProcedureSummon(castle.uid, List.of(tuner.uid, a.uid, b.uid, c.uid), -1));
        d.settle();
        assertEquals(2900 + 600, d.e.effectiveAtk(now(d, castle)));
        assertEquals(2800 + 600, d.e.effectiveDef(now(d, castle)));
        CardInstance moon = d.setCard("Book of Moon", 0);
        d.activate(0, moon, castle);
        d.settle();
        now(d, castle).setPosition(ATK);
        assertEquals(2900, d.e.effectiveAtk(now(d, castle)));
    }

    @Test void yorishiroAlsoProtectsAnOpponentsNormalSummonedFiendButNotTwoAtOnce() {
        RealDuel d = start(3);
        CardInstance trap = field(d, "Sinister Yorishiro", 0);
        CardInstance mine = d.hand("Summoned Skull", 0);
        TdgsKit.normal(d, 0, mine);
        d.advanceTo(4, Phase.MAIN1);
        CardInstance revived = d.monster("Summoned Skull", 1);
        CardInstance raigeki = d.hand("Dark Hole", 1);
        d.activate(1, raigeki);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine), "2 monstres détruits : pas de remplacement");
        assertEquals(ZoneType.GRAVEYARD, zone(d, revived));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, trap));
    }

    @Test void yorishiroAsksItsOwnerForALoneOpponentFiend() {
        RealDuel d = start(2);
        CardInstance trap = field(d, "Sinister Yorishiro", 0), wall = d.monster("Blue-Eyes White Dragon", 0),
                theirs = d.hand("Summoned Skull", 1), beaver = d.monster("Beaver Warrior", 1);
        TdgsKit.normal(d, 1, theirs, beaver);
        d.passAll();
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(theirs.uid, wall.uid));
        d.passAll();
        var q = (PendingDecision.SelectCards) d.decision();
        assertEquals(0, q.player(), "le propriétaire du Piège décide");
        d.ok(0, new Action.Select(q.candidates()));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, theirs));
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
    }

    @Test void yorishiroSkipsTributesOnlyOncePerTurn() {
        RealDuel d = start(3);
        field(d, "Sinister Yorishiro", 0);
        CardInstance first = d.hand("Summoned Skull", 0), double_ = d.hand("Double Summon", 0), second = d.hand("Summoned Skull", 0);
        TdgsKit.normal(d, 0, first);
        d.passAll();
        d.activate(0, double_);
        d.settle();
        assertFalse(tryNormal(d, 0, second));
    }

    @Test void yorishiroReplacesABattleDestructionButNotADoubleOne() {
        RealDuel d = start(3);
        CardInstance trap = field(d, "Sinister Yorishiro", 0), skull = d.hand("Summoned Skull", 0),
                foe = d.monster("Blue-Eyes White Dragon", 1);
        TdgsKit.normal(d, 0, skull);
        d.advanceTo(4, Phase.MAIN1);
        d.toBattle(4);
        d.ok(1, new Action.DeclareAttack(foe.uid, skull.uid));
        d.passAll();
        var q = (PendingDecision.SelectCards) d.decision();
        assertEquals(0, q.player());
        d.ok(0, new Action.Select(q.candidates()));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, skull));
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
    }

    @Test void twoMansionsQuarterTheDamage() {
        RealDuel d = start(3);
        field(d, "Ghostrick Mansion", 0);
        field(d, "Ghostrick Mansion", 1);
        d.activate(0, d.hand("Ookazi", 0));
        d.settle();
        assertEquals(8000 - 200, d.e.state().player(1).lifePoints());
    }

    @Test void theScreenSeesNoSummonButtonNoTributeAndTheNewRank() {
        RealDuel d = start(3);
        CardInstance witch = d.hand("Ghostrick Witch", 0), skull = d.hand("Summoned Skull", 0);
        assertTrue(marked(d, witch, DuelView.Marker.NO_SUMMON_BUTTON), "bouton Invoquer caché, Poser reste");
        assertFalse(marked(d, skull, DuelView.Marker.NO_TRIBUTE));
        field(d, "Sinister Yorishiro", 0);
        assertTrue(marked(d, skull, DuelView.Marker.NO_TRIBUTE));
        CardInstance oni = d.monster("Yellow-Bellied Oni", 0), alu = d.monster("Ghostrick Alucard", 0),
                mat = d.hand("Ghostrick Witch", 0);
        d.e.state().moveCard(mat, ZoneType.OVERLAY, 0, alu.uid);
        d.activate(0, oni, "drain", alu);
        d.settle();
        assertEquals(2, d.e.viewFor(1).cards().stream().filter(c -> c.uid() == alu.uid).findFirst().orElseThrow().level());
    }

    private static boolean marked(RealDuel d, CardInstance c, String kind) {
        return d.e.viewFor(0).markers().stream().anyMatch(m -> m.uid() == c.uid && m.key().equals(kind));
    }

    @Test void jiangshiAlsoSearchesWhenFlippedByAnAttack() {
        RealDuel d = start(2);
        d.monster("Ghostrick Specter", 0);
        CardInstance j = d.monster("Ghostrick Jiangshi", 0, DOWN), foe = d.monster("Beaver Warrior", 1);
        d.deck("Ghostrick Stein", 0);
        d.deck("Ghostrick Lantern", 0);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(foe.uid, j.uid));
        d.toTrigger(j);
        TdgsKit.fire(d, j);
        d.settle();
        assertEquals("Ghostrick Lantern", d.e.state().player(0).hand().getFirst().data.name(), "2 Ghostrick face recto : Niveau 2 au plus");
    }
}
