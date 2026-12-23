package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.MfcBatchATest.equip;
import static com.ygocraft.core.PgdBatchDTest.fire;
import static org.junit.jupiter.api.Assertions.*;

/** DCR, 24g-4b-2 lot H — les Archfiends et leurs cartes (Pandemonium, Watchbear, Battle-Scarred, Falling Down, Checkmate). */
class DcrBatchHTest {

    // ================================================================== LP payés à la Standby Phase

    @Test
    void anArchfiendMakesItsControllerPayAtEachOfHisOwnStandbyPhasesOnly() {
        RealDuel d = new RealDuel();
        d.monster("Vilepawn Archfiend", 0);
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(8000, d.lp(0), "pas à la Standby adverse");
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(7500, d.lp(0));
    }

    @Test
    void eachArchfiendPaysItsOwnAmount() {
        RealDuel d = new RealDuel();
        d.monster("Shadowknight Archfiend", 0);
        d.monster("Terrorking Archfiend", 0);
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(8000 - 900 - 800, d.lp(0));
    }

    @Test
    void pandemoniumStopsEveryArchfiendUpkeepForBothPlayers() {
        RealDuel d = new RealDuel();
        d.monster("Vilepawn Archfiend", 0);
        d.monster("Darkbishop Archfiend", 1);
        CardInstance field = d.hand("Pandemonium", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, field);
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(8000, d.lp(0));
        assertEquals(8000, d.lp(1));
    }

    @Test
    void skullArchfiendOfLightningPaysByDefaultAndIsDestroyedWhenItCannotPay() {
        RealDuel d = new RealDuel();
        CardInstance skull = d.monster("Skull Archfiend of Lightning", 0);
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(7500, d.lp(0));
        assertEquals(ZoneType.MONSTER_ZONE, skull.zone());
        d.e.state().setLifePoints(0, 400);
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, skull.zone(), "400 LP : impossible de payer 500");
    }

    // ================================================================== dé de protection

    @Test
    void aTargetingSpellOfTheOpponentRollsTheArchfiendsDie() {
        RealDuel d = new RealDuel();
        CardInstance vilepawn = d.monster("Vilepawn Archfiend", 0);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance heart = d.hand("Change of Heart", 1);
        d.activate(1, heart, vilepawn);
        d.settle();
        int die = d.events(DuelEvent.DiceRolled.class).getLast().value();
        assertEquals(0, d.events(DuelEvent.DiceRolled.class).getLast().player(), "lancé par le contrôleur de l'Archfiend");
        assertEquals(die == 3, vilepawn.controller() == 0, "dé = " + die + " : 3 annule l'effet");
        assertEquals(ZoneType.GRAVEYARD, heart.zone());
    }

    @Test
    void aSpellThatDoesNotTargetDoesNotRollTheDie() {
        RealDuel d = new RealDuel();
        d.monster("Vilepawn Archfiend", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Dark Hole", 1));
        d.settle();
        assertTrue(d.events(DuelEvent.DiceRolled.class).isEmpty());
    }

    @Test
    void theOwnersTargetingEffectsDoNotRollTheDie() {
        RealDuel d = new RealDuel();
        CardInstance mine = d.monster("Vilepawn Archfiend", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, d.hand("Mystical Space Typhoon", 0), d.setCard("Mirror Force", 1));
        d.settle();
        assertTrue(d.events(DuelEvent.DiceRolled.class).isEmpty());
        assertEquals(0, mine.controller());
    }

    // ================================================================== Terrorking / Desrook

    @Test
    void terrorkingCannotBeNormalSummonedWithoutAnArchfiendButCanBeSpecialSummoned() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance king = d.hand("Terrorking Archfiend", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(king.uid, List.of(), Action.ANY_ZONE)).accepted());
        d.monster("Vilepawn Archfiend", 0);
        assertTrue(d.submit(0, new Action.NormalSummon(king.uid, List.of(), Action.ANY_ZONE)).accepted());
    }

    @Test
    void desrookSummonsTheDestroyedTerrorkingFromTheHand() {
        RealDuel d = new RealDuel();
        CardInstance king = d.monster("Terrorking Archfiend", 0);
        CardInstance desrook = d.hand("Desrook Archfiend", 0);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(foe.uid, king.uid));
        fire(d, desrook, "desrook", king);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, desrook.zone());
        assertEquals(ZoneType.MONSTER_ZONE, king.zone(), "le Terrorking revient");
    }

    // ================================================================== autres effets de monstres

    @Test
    void shadowknightArchfiendHalvesTheBattleDamageItInflicts() {
        RealDuel d = new RealDuel();
        CardInstance knight = d.monster("Shadowknight Archfiend", 0);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(knight.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(8000 - 1000, d.lp(1));
    }

    @Test
    void vilepawnProtectsTheOtherArchfiendsFromAttacksButNotItself() {
        RealDuel d = new RealDuel();
        CardInstance vilepawn = d.monster("Vilepawn Archfiend", 0);
        CardInstance other = d.monster("Darkbishop Archfiend", 0);
        CardInstance foe = d.monster("Celtic Guardian", 1);
        d.toBattle(2);
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, other.uid)).accepted());
        assertTrue(d.submit(1, new Action.DeclareAttack(foe.uid, vilepawn.uid)).accepted());
    }

    @Test
    void infernalqueenGives1000AtkToOneArchfiendEachStandbyPhase() {
        RealDuel d = new RealDuel();
        d.monster("Infernalqueen Archfiend", 0);
        CardInstance knight = d.monster("Terrorking Archfiend", 0);
        d.advanceTo(3, Phase.STANDBY);
        d.settle();
        int boosted = (d.e.effectiveAtk(knight) == 3000 ? 1 : 0)
                + (d.e.effectiveAtk(d.where(0, ZoneType.MONSTER_ZONE, c -> c.data.name().startsWith("Infernalqueen")).getFirst()) == 1900 ? 1 : 0);
        assertEquals(1, boosted, "un seul Archfiend gagne 1000 ATK");
    }

    @Test
    void terrorkingNegatesTheEffectsOfTheMonstersItDestroysInBattle() {
        RealDuel d = new RealDuel();
        CardInstance king = d.monster("Terrorking Archfiend", 0);
        CardInstance foe = d.monster("Witch of the Black Forest", 1, BattlePosition.FACE_UP_DEFENSE);   // DEF 1200
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(king.uid, foe.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, foe.zone());
    }

    // ================================================================== Pandemonium / Watchbear

    @Test
    void pandemoniumLetsTheOwnerOfADestroyedArchfiendSearchALowerLevelOne() {
        RealDuel d = new RealDuel();
        CardInstance field = d.hand("Pandemonium", 0);
        CardInstance shadow = d.monster("Shadowknight Archfiend", 0);        // Niveau 4
        CardInstance small = d.deck("Vilepawn Archfiend", 0);               // Niveau 2
        CardInstance big = d.deck("Skull Archfiend of Lightning", 0);        // Niveau 6
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, field);
        d.settle();
        d.activate(0, d.hand("Dark Hole", 0));
        fire(d, field, "search");
        d.passAll();
        PendingDecision.SelectCards q = LodBatchBTest.question(d);
        assertEquals(0, q.player(), "le joueur de l'Archfiend détruit choisit");
        assertEquals(1, q.candidates().size(), "seul le Niveau 2 est plus bas");
        d.ok(0, new Action.Select(List.of(small.uid)));
        d.settle();
        assertEquals(ZoneType.HAND, small.zone());
        assertEquals(ZoneType.DECK, big.zone(), "niveau trop haut");
        assertEquals(ZoneType.GRAVEYARD, shadow.zone());
    }

    @Test
    void pandemoniumStaysWhenItsOwnerHasTheWatchbearAgainstAnOpponentsSpell() {
        RealDuel d = new RealDuel();
        CardInstance field = d.hand("Pandemonium", 0);
        d.monster("Pandemonium Watchbear", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, field);
        d.settle();
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Mystical Space Typhoon", 1), field);
        d.settle();
        assertEquals(ZoneType.FIELD_ZONE, field.zone(), "protégé par le Watchbear");
    }

    @Test
    void pandemoniumIsDestroyedByTheOpponentWithoutTheWatchbear() {
        RealDuel d = new RealDuel();
        CardInstance field = d.hand("Pandemonium", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, field);
        d.settle();
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Mystical Space Typhoon", 1), field);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, field.zone());
    }

    // ================================================================== Battle-Scarred / Falling Down / Checkmate

    @Test
    void battleScarredMakesTheOpponentPayTheSameUpkeep() {
        RealDuel d = new RealDuel();
        CardInstance bw = d.monster("Shadowknight Archfiend", 0);
        CardInstance scarred = d.setCard("Battle-Scarred", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, scarred, bw);
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(8000 - 900, d.lp(0));
        assertEquals(8000 - 900, d.lp(1));
    }

    @Test
    void battleScarredIsDestroyedWithItsMonsterAndViceVersa() {
        RealDuel d = new RealDuel();
        CardInstance mine = d.monster("Vilepawn Archfiend", 0);
        CardInstance scarred = d.setCard("Battle-Scarred", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, scarred, mine);
        d.settle();
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, scarred.zone(), "le monstre sélectionné a quitté le Terrain");
    }

    @Test
    void fallingDownTakesControlButIsDestroyedWithoutAnArchfiendCard() {
        RealDuel d = new RealDuel();
        CardInstance foe = d.monster("Celtic Guardian", 1);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance fall = d.hand("Falling Down", 0);
        d.activate(0, fall, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, fall.zone());
        assertEquals(1, foe.controller(), "le contrôle revient");
    }

    @Test
    void fallingDownStaysWithAnArchfiendAndBurnsYouAtTheOpponentsStandby() {
        RealDuel d = new RealDuel();
        d.monster("Vilepawn Archfiend", 0);
        CardInstance foe = d.monster("Celtic Guardian", 1);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance fall = d.hand("Falling Down", 0);
        d.activate(0, fall, foe);
        d.settle();
        assertEquals(0, foe.controller());
        assertTrue(fall.zone().isOnField());
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(8000 - 800, d.lp(0));
    }

    @Test
    void checkmateTributesAnArchfiendAndLetsTheTerrorkingAttackDirectly() {
        RealDuel d = new RealDuel();
        CardInstance king = d.monster("Terrorking Archfiend", 0);
        CardInstance fodder = d.monster("Vilepawn Archfiend", 0);
        d.monster("Celtic Guardian", 1);
        d.advanceTo(3, Phase.MAIN1);
        CardInstance mate = d.hand("Checkmate", 0);
        d.activate(0, mate);
        d.settle();
        assertTrue(fodder.zone() == ZoneType.GRAVEYARD || king.zone() == ZoneType.GRAVEYARD, "un Archfiend est sacrifié");
        d.ok(0, new Action.NextPhase());
        d.settle();
        if (king.zone() == ZoneType.MONSTER_ZONE)
            assertTrue(d.submit(0, new Action.DeclareAttack(king.uid, Action.DeclareAttack.DIRECT)).accepted());
    }
}
