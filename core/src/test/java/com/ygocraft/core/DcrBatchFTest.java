package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.DcrBatchCTest.handOnly;
import static com.ygocraft.core.MfcBatchATest.equip;
import static com.ygocraft.core.PgdBatchDTest.fire;
import static org.junit.jupiter.api.Assertions.*;

/** DCR, 24g-4b-2 lot F — restrictions, Spirit, combat, Cyber Raider, Dark Scorpion x3, Mefist, Vampire Lord. */
class DcrBatchFTest {

    /** Tour 3 (joueur 0) : {@code attacker} bat un Petit Angel adverse (ATK 600) et inflige des dégâts de combat. */
    private static void winBattle(RealDuel d, CardInstance attacker) {
        CardInstance angel = d.monster("Petit Angel", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(attacker.uid, angel.uid));
    }

    // ================================================================== Goblin of Greed / Sasuke Samurai #2

    @Test
    void goblinOfGreedStopsEffectsThatDiscardFromHandForBothPlayers() {
        RealDuel d = new RealDuel();
        CardInstance target = d.monster("Summoned Skull", 1);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance core = d.hand("Dark Core", 0);
        d.hand("Beaver Warrior", 0);
        assertTrue(d.canUse(0, core), "sans Goblin : Dark Core se défausse d'une carte");
        d.monster("Goblin of Greed", 1);
        assertFalse(d.canUse(0, core), "avec Goblin of Greed (côté adverse aussi)");
    }

    @Test
    void sasukeSamuraiNumber2LocksSpellsAndTrapsForTheTurnAtACostOf800() {
        RealDuel d = new RealDuel();
        CardInstance sasuke = d.monster("Sasuke Samurai #2", 0);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance hole = d.hand("Dark Hole", 0);
        assertTrue(d.canUse(0, hole));
        d.activate(0, sasuke);
        d.settle();
        assertEquals(7200, d.lp(0));
        assertFalse(d.canUse(0, hole), "Magie non activable jusqu'à l'End Phase");
        assertFalse(d.canUse(0, sasuke), "une fois par tour");
    }

    // ================================================================== Tsukuyomi

    @Test
    void tsukuyomiFlipsAMonsterFaceDownAndReturnsToHandAtTheEndPhase() {
        RealDuel d = new RealDuel();
        CardInstance foe = d.monster("Summoned Skull", 1);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance tsu = d.hand("Tsukuyomi", 0);
        d.ok(0, new Action.NormalSummon(tsu.uid, List.of(), Action.ANY_ZONE));
        fire(d, tsu, "tsukuyomi", foe);
        d.settle();
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, foe.position());
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.HAND, tsu.zone(), "retourne en main à l'End Phase (Spirit)");
    }

    // ================================================================== Reflect Bounder / D.D. Warrior Lady

    @Test
    void reflectBounderInflictsTheAttackersAtkThenIsDestroyed() {
        RealDuel d = new RealDuel();
        CardInstance bounder = d.monster("Reflect Bounder", 0);
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(skull.uid, bounder.uid));
        d.settle();
        assertEquals(8000 - 2500, d.lp(1), "dégâts égaux à l'ATK de l'attaquant");
        assertEquals(8000 - 800, d.lp(0), "le combat se déroule normalement (2500 contre 1700)");
        assertEquals(ZoneType.GRAVEYARD, bounder.zone());
    }

    @Test
    void reflectBounderSurvivingAWeakerAttackerIsStillDestroyedAfterCalculation() {
        RealDuel d = new RealDuel();
        CardInstance bounder = d.monster("Reflect Bounder", 0);
        CardInstance weak = d.monster("Beaver Warrior", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(weak.uid, bounder.uid));
        d.settle();
        assertEquals(8000 - 1200 - 500, d.lp(1), "1200 de l'effet + 500 de combat");
        assertEquals(ZoneType.GRAVEYARD, bounder.zone(), "« If you do, … Destroy this card »");
        assertEquals(ZoneType.GRAVEYARD, weak.zone(), "détruit au combat (1700 contre 1200)");
    }

    @Test
    void reflectBounderInDefensePositionDoesNotTrigger() {
        RealDuel d = new RealDuel();
        CardInstance bounder = d.monster("Reflect Bounder", 0, BattlePosition.FACE_UP_DEFENSE);
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(skull.uid, bounder.uid));
        d.settle();
        assertEquals(8000, d.lp(1));
    }

    @Test
    void ddWarriorLadyBanishesItselfAndTheMonsterItBattled() {
        RealDuel d = new RealDuel();
        CardInstance lady = d.monster("D.D. Warrior Lady", 1);
        CardInstance foe = d.monster("Celtic Guardian", 0);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(lady.uid, foe.uid));
        fire(d, lady, "banish");
        d.settle();
        assertEquals(ZoneType.BANISHED, foe.zone());
        assertEquals(ZoneType.BANISHED, lady.zone());
    }

    @Test
    void ddWarriorLadyCanDeclineAndBattlesNormally() {
        RealDuel d = new RealDuel();
        CardInstance lady = d.monster("D.D. Warrior Lady", 1);
        CardInstance foe = d.monster("Celtic Guardian", 0);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(lady.uid, foe.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, foe.zone(), "1500 contre 1400");
        assertEquals(ZoneType.MONSTER_ZONE, lady.zone());
    }

    // ================================================================== Cyber Raider

    @Test
    void cyberRaiderDestroysAnEquipCard() {
        RealDuel d = new RealDuel();
        CardInstance mine = d.monster("Celtic Guardian", 0);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance axe = equip(d, "Axe of Despair", 0, mine);
        CardInstance raider = d.hand("Cyber Raider", 0);
        d.ok(0, new Action.NormalSummon(raider.uid, List.of(), Action.ANY_ZONE));
        fire(d, raider, "raider#destroy", axe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, axe.zone());
    }

    @Test
    void cyberRaiderEquipsTheTargetToItselfAndTheOtherEffectIsDropped() {
        RealDuel d = new RealDuel();
        CardInstance foe = d.monster("Celtic Guardian", 0);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance axe = equip(d, "Axe of Despair", 0, foe);
        CardInstance raider = d.hand("Cyber Raider", 0);
        d.ok(0, new Action.NormalSummon(raider.uid, List.of(), Action.ANY_ZONE));
        fire(d, raider, "raider#equip", axe);
        PgdBatchDTest.neverOffered(d, raider, "raider#destroy");
        assertEquals(raider.uid, axe.equippedToUid());
        assertEquals(1400 + 1000, d.e.effectiveAtk(raider));
    }

    // ================================================================== Dark Scorpions

    @Test
    void chickReturnsACardToHandAndTheOtherEffectIsNoLongerOffered() {
        RealDuel d = new RealDuel();
        CardInstance chick = d.monster("Dark Scorpion - Chick the Yellow", 0);
        CardInstance other = d.monster("Beaver Warrior", 1, BattlePosition.FACE_UP_DEFENSE);
        winBattle(d, chick);
        fire(d, chick, "chick#bounce", other);
        PgdBatchDTest.neverOffered(d, chick, "chick#peek");
        assertEquals(ZoneType.HAND, other.zone());
    }

    @Test
    void chickCanLookAtTheTopCardAndPutItOnTheBottom() {
        RealDuel d = new RealDuel();
        CardInstance chick = d.monster("Dark Scorpion - Chick the Yellow", 0);
        d.deck("Celtic Guardian", 1);
        CardInstance top = d.e.state().player(1).deck().getFirst();
        winBattle(d, chick);
        fire(d, chick, "chick#peek");
        d.passAll();
        PendingDecision.SelectCards q = LodBatchBTest.question(d);
        assertEquals(1, q.candidates().size());
        d.ok(q.player(), new Action.Select(q.candidates()));
        PgdBatchATest.option(d, "ygocraft.option.deck_bottom");
        d.settle();
        List<CardInstance> deck = d.e.state().player(1).deck();
        assertEquals(top.data.name(), deck.getLast().data.name());
    }

    @Test
    void gorgSendsAnOpponentMonsterToTheTopOfTheDeck() {
        RealDuel d = new RealDuel();
        CardInstance gorg = d.monster("Dark Scorpion - Gorg the Strong", 0);
        CardInstance other = d.monster("Beaver Warrior", 1, BattlePosition.FACE_UP_DEFENSE);
        winBattle(d, gorg);
        fire(d, gorg, "gorg#top", other);
        d.settle();
        assertEquals(ZoneType.DECK, other.zone());
        assertEquals("Beaver Warrior", d.e.state().player(1).deck().getFirst().data.name());
    }

    @Test
    void gorgCanSendTheTopCardOfTheirDeckToTheGraveyard() {
        RealDuel d = new RealDuel();
        CardInstance gorg = d.monster("Dark Scorpion - Gorg the Strong", 0);
        winBattle(d, gorg);
        CardInstance top = d.e.state().player(1).deck().getFirst();
        fire(d, gorg, "gorg#mill");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, top.zone());
    }

    @Test
    void meanaeAddsADarkScorpionFromTheDeck() {
        RealDuel d = new RealDuel();
        CardInstance meanae = d.monster("Dark Scorpion - Meanae the Thorn", 0);
        CardInstance don = d.deck("Don Zaloog", 0);
        winBattle(d, meanae);
        fire(d, meanae, "meanae#deck");
        d.settle();
        assertEquals(ZoneType.HAND, don.zone());
    }

    @Test
    void meanaeTargetsADarkScorpionInTheGraveyard() {
        RealDuel d = new RealDuel();
        CardInstance meanae = d.monster("Dark Scorpion - Meanae the Thorn", 0);
        CardInstance chick = d.grave("Dark Scorpion - Chick the Yellow", 0);
        CardInstance beaver = d.grave("Beaver Warrior", 0);
        winBattle(d, meanae);
        fire(d, meanae, "meanae#grave", chick);
        d.settle();
        assertEquals(ZoneType.HAND, chick.zone());
        assertEquals(ZoneType.GRAVEYARD, beaver.zone());
    }

    @Test
    void scorpionEffectsDoNotTriggerWithoutBattleDamage() {
        RealDuel d = new RealDuel();
        CardInstance chick = d.monster("Dark Scorpion - Chick the Yellow", 0);
        CardInstance wall = d.monster("Mystical Elf", 1, BattlePosition.FACE_UP_DEFENSE);   // DEF 2000
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(chick.uid, wall.uid));
        PgdBatchDTest.neverOffered(d, chick, "chick#bounce");
    }

    // ================================================================== Mefist / Vampire Lord

    @Test
    void mefistMakesTheOpponentDiscardARandomCardAfterBattleDamage() {
        RealDuel d = new RealDuel();
        CardInstance mefist = d.monster("Mefist the Infernal General", 0);
        d.hand("Beaver Warrior", 1);
        int before = d.e.state().player(1).hand().size();
        winBattle(d, mefist);
        d.settle();
        assertEquals(before - 1, d.e.state().player(1).hand().size());
    }

    @Test
    void mefistPiercesDefensePositionMonsters() {
        RealDuel d = new RealDuel();
        CardInstance mefist = d.monster("Mefist the Infernal General", 0);
        CardInstance wall = d.monster("Beaver Warrior", 1, BattlePosition.FACE_UP_DEFENSE);   // DEF 1500
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(mefist.uid, wall.uid));
        d.settle();
        assertEquals(8000 - (1800 - 1500), d.lp(1));
    }

    @Test
    void vampireLordMakesTheOpponentSendACardOfTheDeclaredTypeFromTheirDeck() {
        RealDuel d = new RealDuel();
        CardInstance vampire = d.monster("Vampire Lord", 0);
        CardInstance spell = d.deck("Dark Hole", 1);
        winBattle(d, vampire);
        fire(d, vampire, "vampire");
        PgdBatchATest.option(d, "ygocraft.option.card_spell");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, spell.zone());
    }

    @Test
    void vampireLordComesBackAtYourNextStandbyAfterAnOpponentsEffectDestroyedIt() {
        RealDuel d = new RealDuel();
        CardInstance vampire = d.monster("Vampire Lord", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Dark Hole", 1));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, vampire.zone());
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, vampire.zone(), "Invoquée Spécialement pendant la Standby Phase");
    }

    @Test
    void vampireLordStaysInTheGraveyardWhenDestroyedByBattle() {
        RealDuel d = new RealDuel();
        CardInstance vampire = d.monster("Vampire Lord", 0);
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(skull.uid, vampire.uid));
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, vampire.zone());
    }
}
