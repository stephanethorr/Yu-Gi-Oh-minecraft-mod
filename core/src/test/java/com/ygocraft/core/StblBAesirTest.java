package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Lot B : les Aesir et leurs Magies / Pièges. */
class StblBAesirTest {

    private static final String THOR = "Thor, Lord of the Aesir", LOKI = "Loki, Lord of the Aesir", ODIN = "Odin, Father of the Aesir";

    @Test
    void thorNegatesEveryFaceUpOpposingMonsterForTheTurn() {
        RealDuel d = turn(1);
        CardInstance thor = d.monster(THOR, 0);
        CardInstance knight = d.monster("Command Knight", 1);
        assertEquals(1600, d.atk(knight));
        d.activate(0, thor);
        d.settle();
        assertEquals(1200, d.atk(knight));
        assertFalse(d.canUse(0, thor), "une fois par tour");
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(1600, d.atk(knight));
    }

    @Test
    void thorComesBackAtTheEndPhaseAfterTheOpponentDestroyedItAndBurns() {
        RealDuel d = turn(2);
        CardInstance thor = d.monster(THOR, 0);
        thor.markProperlySummoned();
        CardInstance tuner = d.grave("Tanngnjostr of the Nordic Beasts", 0);
        d.grave("Guldfaxe of the Nordic Beasts", 0);                            // Syntoniseur « Nordic Beast »
        d.activate(1, d.hand("Raigeki", 1));
        d.passAll();
        d.toTrigger(thor);
        assertEquals(Phase.END, d.e.state().phase());
        fire(d, thor);
        pick(d, d.where(0, ZoneType.GRAVEYARD, c -> c.data.name().startsWith("Guldfaxe")).getFirst());
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, now(d, thor).zone());
        assertEquals(8000 - 800, d.lp(1));
    }

    @Test
    void anAesirDestroyedByYourOwnCardStaysDown() {
        RealDuel d = turn(1);
        CardInstance thor = d.monster(THOR, 0);
        d.grave("Guldfaxe of the Nordic Beasts", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, now(d, thor).zone());
    }

    @Test
    void odinIsShieldedFromSpellsAndDrawsWhenRevived() {
        RealDuel d = turn(1);
        CardInstance odin = d.monster(ODIN, 0);
        d.activate(0, odin);
        d.settle();
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, now(d, odin).zone());

        RealDuel e = turn(2);
        CardInstance o = e.monster(ODIN, 0);
        o.markProperlySummoned();
        CardInstance tuner = e.grave("Valkyrie of the Nordic Ascendant", 0);
        e.activate(1, e.hand("Raigeki", 1));
        e.passAll();
        fire(e, o);
        pick(e, tuner);
        int hand = e.handSize(0);
        fire(e, o);
        e.settle();
        assertEquals(ZoneType.MONSTER_ZONE, now(e, o).zone());
        assertEquals(hand + 2, e.handSize(0), "Odin puis la pioche du tour suivant");
        assertEquals(ZoneType.BANISHED, now(e, tuner).zone());
    }

    @Test
    void lokiNegatesAnOpposingCardDuringYourBattlePhaseThenRecoversATrap() {
        RealDuel d = turn(3);
        CardInstance loki = d.monster(LOKI, 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        CardInstance trap = d.setCard("Mirror Force", 1);
        attack(d, loki, foe);
        d.activate(1, trap);
        d.activate(0, loki);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, now(d, trap).zone());
        assertEquals(ZoneType.MONSTER_ZONE, now(d, loki).zone());
    }

    @Test
    void lokiRevivedCanAddATrapFromTheGraveyard() {
        RealDuel d = turn(2);
        CardInstance loki = d.monster(LOKI, 0);
        loki.markProperlySummoned();
        CardInstance tuner = d.grave("Svartalf of the Nordic Alfar", 0);
        CardInstance trap = d.grave("Mirror Force", 0);
        d.activate(1, d.hand("Raigeki", 1));
        d.passAll();
        fire(d, loki);
        pick(d, tuner);
        fire(d, loki, trap);
        d.settle();
        assertEquals(ZoneType.HAND, now(d, trap).zone());
    }

    @Test
    void draupnirBoostsAndSearchesWhenDestroyedByACard() {
        RealDuel d = turn(1);
        CardInstance thor = d.monster(THOR, 0);
        CardInstance drau = d.hand("Nordic Relic Draupnir", 0);
        d.activate(0, drau, thor);
        d.settle();
        assertEquals(4300, d.atk(thor));
        CardInstance found = d.deck("Nordic Relic Gungnir", 0);
        d.activate(0, d.hand("Mystical Space Typhoon", 0), drau);
        d.passAll();
        fire(d, drau);
        pick(d, found);
        d.settle();
        assertEquals(ZoneType.HAND, now(d, found).zone());
    }

    @Test
    void gotterdammerungDestroysTheGiftedAesirAndBanishesTheRest() {
        RealDuel d = turn(1);
        CardInstance thor = d.monster(THOR, 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        CardInstance card = d.hand("Gotterdammerung", 0);
        d.activate(0, card, thor);
        d.settle();
        assertEquals(1, now(d, thor).controller());
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, now(d, thor).zone());
        assertEquals(ZoneType.BANISHED, now(d, foe).zone());
    }

    @Test
    void marchNegatesAndShieldsTheAesir() {
        RealDuel d = turn(1);
        CardInstance thor = d.monster(THOR, 0);
        CardInstance knight = d.monster("Command Knight", 1);
        d.activate(0, d.hand("March Towards Ragnarok", 0), thor);
        d.settle();
        d.activate(0, thor);                                              // effet annulé
        d.settle();
        assertEquals(1600, d.atk(knight));
        d.activate(0, d.hand("Dark Hole", 0));                             // non affecté
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, now(d, thor).zone());
    }

    @Test
    void mjollnirGivesASecondAttack() {
        RealDuel d = turn(3);
        CardInstance thor = d.monster(THOR, 0);
        CardInstance card = d.setCard("Divine Relic Mjollnir", 0);
        d.activate(0, card, thor);
        d.settle();
        d.toBattle(3);
        attack(d, thor, null);
        d.settle();
        attack(d, thor, null);
        d.settle();
        assertEquals(8000 - 7000, d.lp(1));
    }

    @Test
    void solemnAuthorityProtectsAndLeavesAtYourSecondStandby() {
        RealDuel d = turn(1);
        CardInstance thor = d.monster(THOR, 0);
        CardInstance solemn = d.setCard("Solemn Authority", 0);
        d.activate(0, solemn, thor);
        d.settle();
        CardInstance smash = d.hand("Smashing Ground", 1);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance lance = d.hand("Forbidden Lance", 1);
        assertTrue(d.offer(1, lance).map(a -> !a.targetCandidates().contains(thor.uid)).orElse(true));
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, now(d, solemn).zone());
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, now(d, solemn).zone());
    }

    @Test
    void brisingamenCopiesTheOriginalAtk() {
        RealDuel d = turn(1);
        CardInstance mine = d.monster("Kuriboh", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        d.activate(0, d.setCard("Nordic Relic Brisingamen", 0), mine, foe);
        d.settle();
        assertEquals(2500, d.atk(mine));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(300, d.atk(mine));
    }

    @Test
    void laevateinnDestroysOnlyABattleVictorAndCannotBeAnswered() {
        RealDuel d = turn(3);
        CardInstance killer = d.monster("Summoned Skull", 0);
        CardInstance idle = d.monster("Gemini Elf", 0);
        CardInstance victim = d.monster("Kuriboh", 1);
        CardInstance card = d.setCard("Nordic Relic Laevateinn", 0);
        CardInstance counter = d.setCard("Mystical Space Typhoon", 1);
        attack(d, killer, victim);
        d.settle();
        d.advanceTo(3, Phase.MAIN2);
        assertFalse(d.offer(0, card).map(a -> a.targetCandidates().contains(idle.uid)).orElse(false));
        d.activate(0, card, killer);
        assertFalse(d.canUse(1, counter), "personne ne peut répondre");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, now(d, killer).zone());
    }

    @Test
    void gungnirBanishesAnAesirDestroysAndGivesItBack() {
        RealDuel d = turn(1);
        CardInstance thor = d.monster(THOR, 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        CardInstance gungnir = d.setCard("Nordic Relic Gungnir", 0);
        d.activate(0, gungnir, foe);
        pick(d, thor);
        d.settle();
        assertEquals(ZoneType.BANISHED, now(d, thor).zone());
        assertEquals(ZoneType.GRAVEYARD, now(d, foe).zone());
        d.advanceTo(2, Phase.MAIN1);                                          // 1re End Phase à vous : tour 1
        assertEquals(ZoneType.BANISHED, now(d, thor).zone());
        d.advanceTo(4, Phase.MAIN1);                                          // 2e : tour 3
        assertEquals(ZoneType.MONSTER_ZONE, now(d, thor).zone());
    }

    @Test
    void odinsEyeNegatesAnAesirDuringAStandbyWithoutAnyResponse() {
        RealDuel d = turn(1);
        CardInstance odin = d.monster(ODIN, 0);
        CardInstance eye = d.setCard("Odin's Eye", 0);
        eye.setFaceUp(true);
        CardInstance trap = d.setCard("Mystical Space Typhoon", 1);
        d.advanceTo(2, Phase.STANDBY);
        d.untilOffered(0, eye);
        d.activate(0, eye, "eye_look", odin);
        assertFalse(d.canUse(1, trap));
        d.settle();
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, now(d, odin).zone());
    }

    @Test
    void gleipnirSearchesANordicMonster() {
        RealDuel d = turn(1);
        CardInstance found = d.deck("Dverg of the Nordic Alfar", 0);
        d.deck("Nordic Relic Gungnir", 0);
        CardInstance trap = d.setCard("Gleipnir, the Fetters of Fenrir", 0);
        d.activate(0, trap);
        d.passAll();
        pick(d, found);
        d.settle();
        assertEquals(ZoneType.HAND, now(d, found).zone());
    }

    @Test
    void theNordicLightsShieldInBattleAndTakeThemAllWhenDestroyed() {
        RealDuel d = turn(3);
        CardInstance lights = d.hand("The Nordic Lights", 0);
        d.activate(0, lights);
        d.settle();
        CardInstance mine = d.monster("Tanngrisnir of the Nordic Beasts", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        attack(d, mine, foe);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, now(d, mine).zone());
        d.advanceTo(3, Phase.MAIN2);
        d.activate(0, d.hand("Mystical Space Typhoon", 0), lights);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, now(d, mine).zone());
    }

    @Test
    void megingjordDoublesButForbidsDirectAttacks() {
        RealDuel d = turn(3);
        CardInstance thor = d.monster(THOR, 0);
        d.activate(0, d.setCard("Nordic Relic Megingjord", 0), thor);
        d.settle();
        assertEquals(7000, d.atk(thor));
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(thor.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void forbiddenLanceWeakensAndProtects() {
        RealDuel d = turn(1);
        CardInstance skull = d.monster("Summoned Skull", 0);
        d.activate(0, d.hand("Forbidden Lance", 0), skull);
        d.settle();
        assertEquals(1700, d.atk(skull));
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, now(d, skull).zone());
    }

    @Test
    void resonatorEngineSearchesALevelFourAndShufflesTheResonators() {
        RealDuel d = turn(1);
        CardInstance a = d.grave("Dark Resonator", 0), b = d.grave("Flare Resonator", 0);
        CardInstance four = d.deck("Gemini Elf", 0);
        d.activate(0, d.hand("Resonator Engine", 0), a, b);
        d.passAll();
        pick(d, four);
        d.settle();
        assertEquals(ZoneType.HAND, now(d, four).zone());
        assertEquals(0, d.where(0, ZoneType.GRAVEYARD, c -> c.data.name().contains("Resonator") && !c.data.name().contains("Engine")).size());
    }

    @Test
    void foolishReturnShufflesBackAnOpposingCard() {
        RealDuel d = turn(1);
        CardInstance theirs = d.grave("Summoned Skull", 1);
        CardInstance mine = d.grave("Kuriboh", 0);
        CardInstance card = d.hand("Foolish Return", 0);
        assertFalse(d.offer(0, card).orElseThrow().targetCandidates().contains(mine.uid));
        d.activate(0, card, theirs);
        d.settle();
        assertEquals(0, d.graveSize(1));
    }

    @Test
    void tyrantsTemperShieldsTheMonstersYouOwnFromTraps() {
        RealDuel d = turn(3);
        CardInstance fodder = d.monster("Kuriboh", 0);
        CardInstance skull = d.monster("Summoned Skull", 0);
        CardInstance temper = d.setCard("Tyrant's Temper", 0);
        d.activate(0, temper);
        pick(d, fodder);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, now(d, fodder).zone());
        CardInstance mirror = d.setCard("Mirror Force", 1);
        attack(d, skull, null);
        d.activate(1, mirror);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, now(d, skull).zone());
    }

    @Test
    void tyrantsTiradeSilencesMonsterEffects() {
        RealDuel d = turn(1);
        CardInstance a = d.monster("Kuriboh", 0), b = d.monster("Kuriboh", 0);
        CardInstance card = d.setCard("Tyrant's Tirade", 0);
        d.activate(0, card);
        pick(d, a, b);
        d.settle();
        CardInstance odin = d.monster(ODIN, 1);
        d.advanceTo(2, Phase.MAIN1);
        assertFalse(d.canUse(1, odin));
    }

    @Test
    void darkfallWipesEverySameNameCard() {
        RealDuel d = turn(2);
        CardInstance fall = d.setCard("Darkfall", 0);
        d.monster("Summoned Skull", 0);
        CardInstance v = d.hand("Valkyrie of the Nordic Ascendant", 1);
        CardInstance x = d.hand("Tanngrisnir of the Nordic Beasts", 1), y = d.hand("Dverg of the Nordic Alfar", 1);
        normal(d, 1, v);
        fire(d, v);
        pick(d, x, y);
        d.untilOffered(0, fall);
        d.activate(0, fall);
        d.settle();
        assertEquals(1, d.where(1, ZoneType.MONSTER_ZONE, c -> true).size(), "seule la Valkyrie reste");
    }

    @Test
    void starSiphonMovesTheLevelToAToken() {
        RealDuel d = turn(2);
        CardInstance siphon = d.setCard("Star Siphon", 0);
        CardInstance junk = extra(d, "Colossal Fighter", 1);
        CardInstance tuner = d.monster("Svartalf of the Nordic Alfar", 1);
        CardInstance mat = d.monster("Tanngrisnir of the Nordic Beasts", 1);
        d.ok(1, new Action.ProcedureSummon(junk.uid, java.util.List.of(tuner.uid, mat.uid), Action.ANY_ZONE));
        d.untilOffered(0, siphon);
        d.activate(0, siphon, junk);
        d.settle();
        CardInstance token = d.onField(0, "Siphon Token");
        assertNotNull(token);
        var view = d.e.viewFor(0).cards();
        assertEquals(8, view.stream().filter(c -> c.uid() == token.uid).findFirst().orElseThrow().level());
        assertEquals(1, view.stream().filter(c -> c.uid() == junk.uid).findFirst().orElseThrow().level());
    }

    @Test
    void d2ShieldDoublesTheOriginalDefForGood() {
        RealDuel d = turn(1);
        CardInstance wall = d.monster("Beaver Warrior", 0, DEF);
        d.activate(0, d.setCard("D2 Shield", 0), wall);
        d.settle();
        int twice = 2 * wall.data.monster().def();
        assertEquals(twice, d.e.effectiveDef(now(d, wall)));
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(twice, d.e.effectiveDef(now(d, wall)));
    }
    @Test
    void gungnirCannotTargetTheOnlyMonsterThatCouldPay() {
        RealDuel d = turn(1);
        CardInstance thor = d.monster(THOR, 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        CardInstance gungnir = d.setCard("Nordic Relic Gungnir", 0);
        var targets = d.offer(0, gungnir).orElseThrow().targetCandidates();
        assertTrue(targets.contains(foe.uid));
        assertFalse(targets.contains(thor.uid));
    }
}
