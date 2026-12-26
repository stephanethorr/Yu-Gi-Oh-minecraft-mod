package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** DREV, lot G : 29 cartes. */
class DrevGTest {
    private static CardInstance banished(RealDuel d, String name, int p) {
        CardInstance c = d.hand(name, p);
        d.e.state().moveCard(c, ZoneType.BANISHED, p, -1);
        c.setFaceUp(true);
        return c;
    }

    private static RealDuel clean(int t) {
        RealDuel d = turn(t);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    private static void change(RealDuel d, int p, CardInstance c) { d.ok(p, new Action.ChangePosition(c.uid)); }

    private static void synchro(RealDuel d, CardInstance s, CardInstance... mats) {
        SynchroTest.synchro(d, s, mats);
    }

    @Test
    void earthquakeGiantTurnsAnOpposingMonsterOncePerTurn() {
        RealDuel d = clean(3);
        CardInstance giant = d.monster("Earthquake Giant", 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        change(d, 0, giant);
        fire(d, giant, foe);
        d.settle();
        assertEquals(DEF, now(d, foe).position());
    }

    @Test
    void earthquakeGiantIsNotTriggeredByBeingFlippedByAnAttack() {
        RealDuel d = clean(3);
        CardInstance giant = d.monster("Earthquake Giant", 1, DOWN), weak = d.monster("Kuriboh", 0);
        attack(d, weak, giant);
        d.settle();
        assertEquals(ATK, now(d, weak).position());
    }

    @Test
    void dashWarriorGains1200OnlyWhenAttackingInTheDamageStep() {
        RealDuel d = clean(3);
        CardInstance dash = d.monster("Dash Warrior", 0), beaver = d.monster("Beaver Warrior", 1);
        assertEquals(600, d.atk(dash));
        attack(d, dash, beaver);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, beaver), "1800 contre 1200");
        assertEquals(600, d.atk(dash));
        RealDuel d2 = clean(4);
        CardInstance dash2 = d2.monster("Dash Warrior", 0), foe = d2.monster("Beaver Warrior", 1);
        attack(d2, foe, dash2);
        d2.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d2, dash2), "attaqué : pas de bonus");
    }

    @Test
    void adChangerBanishesItselfFromTheGraveyard() {
        RealDuel d = clean(3);
        CardInstance changer = d.grave("A/D Changer", 0), foe = d.monster("Beaver Warrior", 1, DOWN);
        d.activate(0, changer, foe);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, changer));
        assertEquals(ATK, now(d, foe).position(), "face verso : Attaque face recto");
    }

    @Test
    void playfulPossumDestroysItselfAndComesBackAtTheNextStandby() {
        RealDuel d = clean(3);
        CardInstance possum = d.monster("Playful Possum", 0);
        assertFalse(d.canUse(0, possum), "aucun monstre adverse plus fort");
        d.monster("Blue-Eyes White Dragon", 1);
        d.activate(0, possum);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, possum));
        d.advanceTo(4, Phase.MAIN1);
        d.toTrigger(possum);
        PgdBatchDTest.fire(d, possum, "wake");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, possum));
        assertEquals(5, d.e.state().turnNumber(), "MA Standby Phase");
    }

    @Test
    void playfulPossumStaysInTheGraveyardIfDestroyedOtherwise() {
        RealDuel d = clean(3);
        CardInstance possum = d.monster("Playful Possum", 0), hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, possum));
    }

    @Test
    void uniHornedFamiliarEscapesTheAttackForcesItAndReturns() {
        RealDuel d = clean(4);
        CardInstance uni = d.monster("Uni-Horned Familiar", 0, DEF), other = d.monster("Beaver Warrior", 0);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, foe, uni);
        fire(d, uni);
        pick(d, other);
        d.passAll();
        assertEquals(ZoneType.BANISHED, zone(d, uni));
        assertEquals(ZoneType.BANISHED, zone(d, other));
        d.ok(1, new Action.NextPhase());                       // fin de la Battle Phase demandée : il doit attaquer
        d.settle();
        assertEquals(5000, d.lp(0), "attaque directe imposée");
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, uni), "revenu à ma Standby Phase");
    }

    @Test
    void ddUnicornKnightNeedsTunerAndOpponentAndRevivesANegatedMonster() {
        RealDuel d = clean(3);
        CardInstance knight = d.hand("D.D. Unicorn Knight", 0);
        d.monster("Junk Synchron", 0);
        assertFalse(tryNormal(d, 0, knight));
        assertFalse(tryProcedure(d, 0, knight), "pas de monstre adverse");
        d.monster("Beaver Warrior", 1);
        CardInstance small = banished(d, "Kuriboh", 0), tuner = banished(d, "Junk Synchron", 0), big = banished(d, "Beaver Warrior", 0);
        CardInstance beaver = d.hand("Beaver Warrior", 0);
        procedure(d, 0, knight);
        d.toTrigger(knight);
        var offer = (PendingDecision.PlaceTrigger) d.decision();
        assertEquals(List.of(small.uid), offer.trigger().targetCandidates(), "ni Syntoniseur ni Niveau 4 : " + tuner + big);
        fire(d, knight, small);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, small));
        assertTrue(d.e.state().player(0).monsters().size() == 3);
        assertFalse(tryNormal(d, 0, beaver), "plus d'Invocation Normale ce tour");
    }

    @Test
    void ddUnicornKnightIsBlockedAfterANormalSummonAndRevivableOnlyWithItsCondition() {
        RealDuel d = clean(3);
        d.monster("Junk Synchron", 0);
        d.monster("Beaver Warrior", 1);
        CardInstance knight = d.hand("D.D. Unicorn Knight", 0), beaver = d.hand("Beaver Warrior", 0);
        normal(d, 0, beaver);
        d.settle();
        assertFalse(tryProcedure(d, 0, knight));
        RealDuel d2 = clean(3);
        CardInstance dead = d2.grave("D.D. Unicorn Knight", 0), reborn = d2.hand("Monster Reborn", 0);
        assertFalse(d2.canUse(0, reborn), "condition non remplie");
        d2.monster("Junk Synchron", 0);
        d2.monster("Beaver Warrior", 1);
        d2.activate(0, reborn, dead);
        d2.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d2, dead));
    }

    @Test
    void bicornReemMillsTwoWhenUsedForASynchro() {
        RealDuel d = clean(3);
        CardInstance reem = d.monster("Bicorn Re'em", 0), tuner = d.monster("Uni-Horned Familiar", 0);
        int before = d.e.state().player(1).deck().size();
        synchro(d, extra(d, "Gaia Knight, the Force of Earth", 0), tuner, reem);
        d.settle();
        assertEquals(before - 2, d.e.state().player(1).deck().size());
        assertEquals(2, d.graveSize(1));
    }

    @Test
    void synchroFusionistSearchesAFusionSpell() {
        RealDuel d = clean(3);
        CardInstance fusionist = d.monster("Synchro Fusionist", 0), tuner = d.monster("Junk Synchron", 0);
        CardInstance poly = d.deck("Polymerization", 0), wave = d.deck("Diffusion Wave-Motion", 0);
        synchro(d, extra(d, "Junk Warrior", 0), tuner, fusionist);
        fire(d, fusionist);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, poly));
        assertEquals(ZoneType.DECK, zone(d, wave));
    }

    @Test
    void tridentWarriorSummonsALevel3FromHand() {
        RealDuel d = clean(3);
        CardInstance trident = d.hand("Trident Warrior", 0), dash = d.hand("Dash Warrior", 0), kuri = d.hand("Kuriboh", 0);
        normal(d, 0, trident);
        fire(d, trident);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dash));
        assertEquals(ZoneType.HAND, zone(d, kuri));
    }

    @Test
    void lockCatRevivesALevel1BeastNegatedInDefense() {
        RealDuel d = clean(3);
        CardInstance cat = d.hand("Lock Cat", 0), mokey = d.grave("Des Koala", 0), one = d.grave("Key Mouse", 0);
        normal(d, 0, cat);
        d.toTrigger(cat);
        var offer = (PendingDecision.PlaceTrigger) d.decision();
        assertEquals(List.of(one.uid), offer.trigger().targetCandidates(), "Niveau 1 seulement : " + mokey);
        fire(d, cat, one);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, one));
        assertEquals(DEF, now(d, one).position());
    }

    @Test
    void rhinotaurusAttacksTwiceAfterTwoDestructions() {
        RealDuel d = clean(3);
        CardInstance rhino = d.monster("Rhinotaurus", 0), a = d.monster("Blue-Eyes White Dragon", 0);
        CardInstance x = d.monster("Kuriboh", 1), y = d.monster("Kuriboh", 1), z = d.monster("Kuriboh", 1);
        attack(d, rhino, x);
        d.settle();
        assertFalse(d.submit(0, new Action.DeclareAttack(rhino.uid, y.uid)).accepted(), "une seule destruction");
        attack(d, a, y);
        d.settle();
        attack(d, rhino, z);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, z));
    }

    @Test
    void ultimateAxonKickerIsFusionOnlyToughPiercingAndGainsLp() {
        RealDuel d = clean(3);
        CardInstance axon = extra(d, "Ultimate Axon Kicker", 0), poly = d.hand("Polymerization", 0);
        CardInstance syn = d.monster("Thought Ruler Archfiend", 0), psy = d.monster("Krebons", 0);
        d.activate(0, poly);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, axon), "matériels : " + syn + psy);
        CardInstance wall = d.monster("Beaver Warrior", 1, DEF), hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, axon), "indestructible par effet");
        CardInstance wall2 = d.monster("Beaver Warrior", 1, DEF);
        attack(d, axon, wall2);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, wall2), "" + wall);
        assertEquals(8000 - (2900 - 1500), d.lp(1), "perçant");
        assertEquals(8000 + 1200, d.lp(0), "ATK du détruit");
    }

    @Test
    void ultimateAxonKickerCannotBeRevived() {
        RealDuel d = clean(3);
        CardInstance axon = d.grave("Ultimate Axon Kicker", 0), reborn = d.hand("Monster Reborn", 0);
        axon.markProperlySummoned();
        assertFalse(d.canUse(0, reborn));
    }

    @Test
    void voltaicBicornMillsBothWhenDestroyedByTheOpponentOnly() {
        RealDuel d = clean(4);
        CardInstance bicorn = d.monster("Voltic Bicorn", 0), hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.settle();
        assertEquals(7 + 1, d.graveSize(0), "7 cartes + Bicorne " + bicorn);
        assertEquals(7 + 1, d.graveSize(1), "7 cartes + Dark Hole");
        RealDuel d2 = clean(3);
        d2.monster("Voltic Bicorn", 0);
        d2.activate(0, d2.hand("Dark Hole", 0));
        d2.settle();
        assertEquals(0, d2.graveSize(1));
    }

    @Test
    void ddDestroyerDestroysWhenBanished() {
        RealDuel d = clean(3);
        CardInstance destroyer = d.monster("D.D. Destroyer", 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance uni = d.monster("Uni-Horned Familiar", 0);
        CardInstance inferno = d.grave("A/D Changer", 0);
        CardInstance escape = d.hand("Interdimensional Matter Transporter", 0);
        d.e.state().moveCard(escape, ZoneType.SPELL_TRAP_ZONE, 0, 0);
        escape.setFaceUp(false);
        escape.setTurnPlaced(0);
        d.activate(0, escape, destroyer);
        d.passAll();
        fire(d, destroyer, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe), "" + uni + inferno);
    }

    @Test
    void stygianStreetPatrolBurnsAndCallsAFiendFromTheGraveyard() {
        RealDuel d = clean(3);
        CardInstance patrol = d.monster("Stygian Street Patrol", 0), beaver = d.monster("Beaver Warrior", 1);
        attack(d, patrol, beaver);
        d.settle();
        assertEquals(8000 - 400 - 400, d.lp(1), "combat 400 + Niveau 4 x 100");
        RealDuel d2 = clean(3);
        CardInstance grave = d2.grave("Stygian Street Patrol", 0), fiend = d2.hand("Sangan", 0), big = d2.hand("Summoned Skull", 0);
        d2.activate(0, grave);
        d2.passAll();
        d2.settle();
        assertEquals(ZoneType.BANISHED, zone(d2, grave));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d2, fiend));
        assertEquals(ZoneType.HAND, zone(d2, big), "2500 ATK");
    }

    @Test
    void alectorSpecialSummonsItselfNegatesAndStaysUnique() {
        RealDuel d = clean(3);
        CardInstance alector = d.hand("Alector, Sovereign of Birds", 0), twin = d.hand("Alector, Sovereign of Birds", 0);
        d.monster("Beaver Warrior", 1);
        assertFalse(tryProcedure(d, 0, alector), "un seul EARTH");
        CardInstance second = d.monster("Giant Soldier of Stone", 1);
        procedure(d, 0, alector);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, alector), "" + second);
        assertFalse(tryProcedure(d, 0, twin), "un seul face recto");
        CardInstance curse = d.hand("Cursed Armaments", 0);
        d.activate(0, curse, second);
        d.settle();
        int weakened = d.atk(second);
        d.activate(0, alector, now(d, curse));
        d.settle();
        assertEquals(weakened + 600 * 1, d.atk(second), "Magie annulée ce tour");
        assertFalse(d.canUse(0, alector), "une fois par tour");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(weakened, d.atk(second), "de nouveau active au tour suivant");
    }

    @Test
    void blindSpotStrikeAddsTheDefense() {
        RealDuel d = clean(3);
        CardInstance mine = d.monster("Beaver Warrior", 0), wall = d.monster("Giant Soldier of Stone", 1, DEF);
        CardInstance strike = d.hand("Blind Spot Strike", 0);
        d.activate(0, strike, mine, wall);
        d.settle();
        assertEquals(1200 + 2000, d.atk(mine));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1200, d.atk(mine));
    }

    @Test
    void unicornBeaconBanishesACardAndRevivesABanishedBeast() {
        RealDuel d = clean(3);
        CardInstance beacon = d.hand("Unicorn Beacon", 0), cost = d.hand("Kuriboh", 0);
        CardInstance beast = banished(d, "Lock Cat", 0), dragon = banished(d, "Blue-Eyes White Dragon", 0);
        d.activate(0, beacon, beast);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, cost));
        assertEquals(ATK, now(d, beast).position());
        assertEquals(ZoneType.BANISHED, zone(d, dragon));
        RealDuel d2 = clean(3);
        CardInstance lone = d2.hand("Unicorn Beacon", 0);
        banished(d2, "Lock Cat", 0);
        assertFalse(d2.canUse(0, lone), "rien à bannir de la main");
    }

    @Test
    void miracleSynchroFusionUsesFieldAndGraveyardAndDrawsWhenDestroyedSet() {
        RealDuel d = clean(3);
        CardInstance axon = extra(d, "Ultimate Axon Kicker", 0), spell = d.hand("Miracle Synchro Fusion", 0);
        CardInstance syn = d.monster("Thought Ruler Archfiend", 0), psy = d.grave("Krebons", 0);
        d.activate(0, spell);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, axon));
        assertEquals(ZoneType.BANISHED, zone(d, syn));
        assertEquals(ZoneType.BANISHED, zone(d, psy));

        RealDuel d2 = clean(4);
        CardInstance set = d2.setCard("Miracle Synchro Fusion", 0);
        d2.activate(1, d2.hand("Mystical Space Typhoon", 1), set);
        d2.settle();
        assertEquals(1, d2.handSize(0));
    }

    @Test
    void cursedArmamentsWeakensAndReequips() {
        RealDuel d = clean(3);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1), other = d.monster("Summoned Skull", 1);
        d.monster("Beaver Warrior", 0);
        d.monster("Kuriboh", 0);
        CardInstance curse = d.hand("Cursed Armaments", 0);
        d.activate(0, curse, foe);
        d.settle();
        assertEquals(3000 - 1200, d.atk(foe));
        d.activate(0, d.hand("Mystical Space Typhoon", 0), now(d, curse));
        d.passAll();
        fire(d, curse, other);
        d.settle();
        assertEquals(2500 - 1200, d.atk(other));
        assertEquals(3000, d.atk(foe));
    }

    @Test
    void summoningCurseTaxesSpecialSummonsAndUpkeep() {
        RealDuel d = clean(3);
        CardInstance curse = field(d, "Summoning Curse", 0);
        CardInstance card1 = d.hand("Kuriboh", 1), dead = d.grave("Beaver Warrior", 1);
        d.activate(0, d.hand("Monster Reborn", 0), dead);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, card1), "le contrôleur du monstre est moi, main vide : " + curse);
        RealDuel d2 = clean(3);
        field(d2, "Summoning Curse", 0);
        CardInstance mine = d2.hand("Kuriboh", 0), target = d2.grave("Beaver Warrior", 0);
        d2.activate(0, d2.hand("Monster Reborn", 0), target);
        d2.settle();
        assertEquals(ZoneType.BANISHED, zone(d2, mine));
        d2.advanceTo(3, Phase.END);
        d2.settle();
    }

    @Test
    void summoningCurseUpkeepPaysOrDies() {
        RealDuel d = clean(3);
        CardInstance curse = field(d, "Summoning Curse", 0);
        d.ok(0, new Action.NextPhase());
        for (int i = 0; i < 20 && d.e.state().turnNumber() == 3; i++) {
            if (d.decision() instanceof PendingDecision.SelectCards) option(d, 0);
            else if (d.decision() instanceof PendingDecision.OpenGameState) d.ok(0, new Action.NextPhase());
            else d.settleOneForTest();
        }
        assertEquals(7500, d.lp(0));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, curse));
        setLifePoints(d, 0, 400);
        d.advanceTo(5, Phase.MAIN1);
        d.ok(0, new Action.NextPhase());
        d.advanceTo(6, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, curse));
    }

    @Test
    void halfShutHalvesAndProtects() {
        RealDuel d = clean(3);
        CardInstance big = d.monster("Blue-Eyes White Dragon", 0), foe = d.monster("Summoned Skull", 1);
        CardInstance shut = d.hand("Half Shut", 0);
        d.activate(0, shut, big);
        d.settle();
        assertEquals(1500, d.atk(big));
        attack(d, big, foe);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, big));
        assertEquals(7000, d.lp(0));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(3000, d.atk(big));
    }

    @Test
    void desperateTagCancelsTheDamageAndSummonsAWarrior() {
        RealDuel d = clean(4);
        CardInstance tag = field(d, "Desperate Tag", 0), mine = d.monster("Beaver Warrior", 0), warrior = d.hand("Dash Warrior", 0);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, foe, mine);
        d.untilOffered(0, tag);
        d.activate(0, tag);
        d.settle();
        assertEquals(8000, d.lp(0));
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, warrior));
    }

    @Test
    void howlOfTheWildBurnsPerBeast() {
        RealDuel d = clean(3);
        field(d, "Howl of the Wild", 0);
        CardInstance cat = d.monster("Lock Cat", 0), beast2 = d.monster("Des Koala", 0), foe = d.monster("Kuriboh", 1);
        attack(d, cat, foe);
        d.settle();
        assertEquals(8000 - 900 - 600, d.lp(1), "" + beast2);
    }

    @Test
    void reanimationWaveHalvesAndRevivesAtTheEndOfTheDamageStep() {
        RealDuel d = clean(4);
        CardInstance wave = d.setCard("Reanimation Wave", 0), dead = d.grave("Gaia Knight, the Force of Earth", 0);
        dead.markProperlySummoned();
        CardInstance high = d.grave("Stardust Dragon", 0);
        high.markProperlySummoned();
        CardInstance foe = d.monster("Summoned Skull", 1);
        attack(d, foe, null);
        d.activate(0, wave, dead);
        d.settle();
        assertEquals(8000 - 1250, d.lp(0));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dead), "Niveau 6 <= 6, pas " + high);
    }

    @Test
    void chainWhirlwindDestroysTwoSpellTrapsAfterAnEffectDestruction() {
        RealDuel d = clean(3);
        CardInstance wind = d.setCard("Chain Whirlwind", 1), a = d.setCard("Trap Hole", 0), b = d.setCard("Mirror Force", 0);
        d.monster("Beaver Warrior", 0);
        d.assertNeverOffered(1, wind);
        d.activate(0, d.hand("Dark Hole", 0));
        d.untilOffered(1, wind);
        d.activate(1, wind, a, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
    }

    @Test
    void hornOfThePhantomBeastEquipsBoostsAndDraws() {
        RealDuel d = clean(3);
        CardInstance horn = d.setCard("Horn of the Phantom Beast", 0), cat = d.monster("Lock Cat", 0), foe = d.monster("Kuriboh", 1);
        d.activate(0, horn, cat);
        d.settle();
        assertEquals(2000, d.atk(cat));
        attack(d, cat, foe);
        d.settle();
        assertEquals(1, d.handSize(0));
    }

    @Test
    void antiMagicPrismPunishesAQuickPlay() {
        RealDuel d = clean(3);
        CardInstance prism = d.setCard("Anti-Magic Prism", 1), victim = d.monster("Beaver Warrior", 0);
        CardInstance trap = d.setCard("Trap Hole", 1);
        d.activate(0, d.hand("Mystical Space Typhoon", 0), trap);
        d.activate(1, prism, victim);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, victim));
    }

    @Test
    void superRushDestroysTheBeastAndShufflesTheOpposingMonster() {
        RealDuel d = clean(3);
        CardInstance rush = d.setCard("Super Rush Recklessly", 0), cat = d.monster("Lock Cat", 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        int deck = d.e.state().player(1).deck().size();
        d.activate(0, rush, cat, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, cat));
        assertEquals(deck + 1, d.e.state().player(1).deck().size());
    }

    /** Duels au hasard avec les cartes du lot. */
    @Test
    void randomDuelsWithTheseCardsNeverBreakTheEngine() {
        String[] cards = {"Earthquake Giant", "Dash Warrior", "A/D Changer", "Playful Possum", "Uni-Horned Familiar", "D.D. Unicorn Knight",
                "Bicorn Re'em", "Trident Warrior", "Rhinotaurus", "Lock Cat", "Synchro Fusionist", "D.D. Destroyer", "Stygian Street Patrol",
                "Alector, Sovereign of Birds", "Blind Spot Strike", "Unicorn Beacon", "Miracle Synchro Fusion", "Cursed Armaments",
                "Summoning Curse", "Half Shut", "Desperate Tag", "Howl of the Wild", "Reanimation Wave", "Chain Whirlwind",
                "Horn of the Phantom Beast", "Anti-Magic Prism", "Super Rush Recklessly", "Junk Synchron", "Krebons", "Key Mouse",
                "Dark Hole", "Mystical Space Typhoon", "Monster Reborn", "Polymerization", "Interdimensional Matter Transporter"};
        List<Long> extra = List.of(RealDuel.card("Ultimate Axon Kicker").id(), RealDuel.card("Voltic Bicorn").id(),
                RealDuel.card("Gaia Knight, the Force of Earth").id(), RealDuel.card("Junk Warrior").id(), RealDuel.card("Thought Ruler Archfiend").id());
        FocusFuzzTest.run(100, 930_071, rng -> {
            java.util.List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
            return new DuelDeck(ids, extra);
        });
    }

    @Test
    void desperateTagIsNotOfferedForAMonsterThatCannotBeDestroyedByBattle() {
        RealDuel d = clean(4);
        CardInstance tag = field(d, "Desperate Tag", 0), reaper = d.monster("Spirit Reaper", 0);
        d.hand("Dash Warrior", 0);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, foe, reaper);
        for (int i = 0; i < 20 && !(d.decision() instanceof com.ygocraft.engine.decision.PendingDecision.OpenGameState); i++) {
            assertFalse(d.canUse(0, tag));
            d.settleOneForTest();
        }
    }


    @Test
    void rhinotaurusDoesNotCountAnEarlierBattlePhase() {
        RealDuel d = clean(3);
        CardInstance rhino = d.monster("Rhinotaurus", 0), a = d.monster("Blue-Eyes White Dragon", 0);
        CardInstance x = d.monster("Kuriboh", 1), y = d.monster("Kuriboh", 1), z = d.monster("Kuriboh", 1);
        CardInstance swords = d.hand("Swords of Revealing Light", 1);
        d.e.state().moveCard(swords, ZoneType.SPELL_TRAP_ZONE, 1, 0);
        swords.setFaceUp(true);
        CardInstance report = d.monster("Weather Report", 0, com.ygocraft.engine.state.BattlePosition.FACE_DOWN_DEFENSE);
        d.ok(0, new Action.FlipSummon(report.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, swords));
        attack(d, a, x);
        d.settle();
        attack(d, rhino, y);
        d.settle();
        for (int i = 0; i < 6 && d.e.state().phase() == com.ygocraft.engine.phase.Phase.BATTLE; i++) {
            if (d.submit(0, new Action.DeclareAttack(rhino.uid, z.uid)).accepted()) break;   // 2e Battle Phase
            d.ok(0, new Action.NextPhase());
            d.settle();
        }
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, z), "rhino attaque de nouveau en 2e Battle Phase");
    }

}
