package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.OrcsEKit.units;
import static com.ygocraft.core.OrcsEKit.xyz;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Lot E : Judgment of the Light (et Number 106, Bracchio-raidus). */
class JotlETest {
    private static boolean negated(RealDuel d, CardInstance c) {
        try {
            var m = com.ygocraft.engine.DuelEngine.class.getDeclaredMethod("effectsNegated", CardInstance.class);
            m.setAccessible(true);
            return (boolean) m.invoke(d.e, c);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }

    private static void battle(RealDuel d) {
        d.ok(d.e.state().turnPlayer(), new Action.NextPhase());
        d.settle();
    }

    private static void attackNow(RealDuel d, CardInstance a, CardInstance t) {
        d.ok(a.controller(), new Action.DeclareAttack(a.uid, t.uid));
    }

    // ---------------- DZW - Chimera Clad

    @Test
    void chimeraEquipsFromHandAndGivesASecondAttackInARow() {
        RealDuel d = turn(3);
        emptyHand(d, 1);
        CardInstance ray = xyz(d, "Number C39: Utopia Ray", 0, 2);
        CardInstance other = d.monster("Gogogo Golem", 0);
        CardInstance wall = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance clad = d.hand("DZW - Chimera Clad", 0);
        d.activate(0, clad, "equip_hand", ray);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, clad));
        battle(d);
        attackNow(d, ray, wall);
        d.toTrigger(clad);
        fire(d, clad);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ray), "indestructible au combat");
        assertEquals(0, d.atk(wall));
        assertFalse(d.submit(0, new Action.DeclareAttack(ray.uid, Action.DeclareAttack.DIRECT)).accepted(), "même monstre seulement");
        attackNow(d, ray, wall);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, wall));
        assertNotNull(other);
    }

    @Test
    void chimeraSecondAttackIsLostWhenAnotherMonsterAttacksFirst() {
        RealDuel d = turn(3);
        emptyHand(d, 1);
        CardInstance ray = xyz(d, "Number C39: Utopia Ray", 0, 2);
        CardInstance other = d.monster("Gogogo Golem", 0);
        CardInstance wall = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance clad = d.monster("DZW - Chimera Clad", 0);          // équipé depuis le Terrain
        d.activate(0, clad, "equip_field", ray);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, clad));
        battle(d);
        attackNow(d, ray, wall);
        d.toTrigger(clad);
        fire(d, clad);
        d.settle();
        attackNow(d, other, wall);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, wall));
        assertFalse(d.submit(0, new Action.DeclareAttack(ray.uid, Action.DeclareAttack.DIRECT)).accepted(), "plus « à la suite »");
    }

    @Test
    void chimeraNeedsANumberC39() {
        RealDuel d = turn(3);
        xyz(d, "Number 39: Utopia", 0, 2);
        CardInstance clad = d.hand("DZW - Chimera Clad", 0);
        assertFalse(d.canUse(0, clad));
    }

    // ---------------- V Salamander

    @Test
    void salamanderRevivesAUtopiaWhenNormalSummoned() {
        RealDuel d = turn(3);
        CardInstance utopia = d.grave("Number 39: Utopia", 0);
        utopia.markProperlySummoned();
        CardInstance s = d.hand("V Salamander", 0);
        normal(d, 0, s);
        d.toTrigger(s);
        fire(d, s, utopia);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, utopia));
    }

    @Test
    void salamanderNegatesRayVAndWipesTheOpponent() {
        RealDuel d = turn(3);
        emptyHand(d, 1);
        CardInstance ray = xyz(d, "Number C39: Utopia Ray V", 0, 2);
        CardInstance s = d.monster("V Salamander", 0);
        CardInstance a = d.monster("Beaver Warrior", 1), b = d.monster("Gogogo Golem", 1);
        assertFalse(d.offer(0, s, "flare").isPresent(), "pas encore équipée");
        d.activate(0, s, "equip", ray);
        d.settle();
        int lp = d.lp(1);
        d.activate(0, s, "flare");
        d.choose(d.e.state().card(ray.uid).overlayUnits().getFirst());
        d.settle();
        assertEquals(1, units(d, ray));
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        assertEquals(lp - 2000, d.lp(1));
        assertFalse(d.offer(0, ray, "vee").isPresent(), "effets de Ray V annulés");
    }

    // ---------------- Xyz Agent

    @Test
    void agentAttachesFromTheGraveyardOncePerDuel() {
        RealDuel d = turn(3);
        CardInstance utopia = xyz(d, "Number 39: Utopia", 0, 1);
        xyz(d, "Number 17: Leviathan Dragon", 0, 1);
        CardInstance a = d.grave("Xyz Agent", 0), b = d.grave("Xyz Agent", 0);
        assertEquals(java.util.List.of(utopia.uid), d.offer(0, a).orElseThrow().targetCandidates());
        d.activate(0, a, utopia);
        d.settle();
        assertEquals(2, units(d, utopia));
        assertFalse(d.canUse(0, b), "une fois par Duel");
    }

    // ---------------- Number C39: Utopia Ray Victory

    @Test
    void victoryLocksSpellTrapsAndStealsTheAttack() {
        RealDuel d = turn(3);
        emptyHand(d, 1);
        CardInstance v = xyz(d, "Number C39: Utopia Ray Victory", 0, 2, "Number 39: Utopia");
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance mirror = d.setCard("Mirror Force", 1);
        battle(d);
        attackNow(d, v, foe);
        d.toTrigger(v);
        fire(d, v);
        d.passAll();
        assertFalse(d.canUse(1, mirror), "ni Magie ni Piège pendant l'attaque");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(5800, d.atk(v));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(2800, d.atk(v));
    }

    @Test
    void victoryGainsNothingWithoutAUtopiaMaterial() {
        RealDuel d = turn(3);
        CardInstance v = xyz(d, "Number C39: Utopia Ray Victory", 0, 2);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        battle(d);
        attackNow(d, v, foe);
        d.settle();
        assertEquals(2, units(d, v));
    }

    // ---------------- Number 102

    @Test
    void sentryHalvesAndSurvivesByDetachingEverything() {
        RealDuel d = turn(3);
        emptyHand(d, 1);
        CardInstance sentry = xyz(d, "Number 102: Star Seraph Sentry", 0, 3);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        d.activate(0, sentry, "judge", foe);
        d.settle();
        assertEquals(1500, d.atk(foe));
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        d.ok(0, new Action.Select(java.util.List.of(((PendingDecision.SelectCards) d.decision()).candidates().getFirst())));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, sentry));
        assertEquals(0, units(d, sentry));
        d.endTurn();
    }

    // ---------------- Number 66

    @Test
    void beetleProtectsItsTargetsAndSendsOneInsteadOfDying() {
        RealDuel d = turn(3);
        CardInstance beetle = xyz(d, "Number 66: Master Key Beetle", 0, 2);
        CardInstance golem = d.monster("Gogogo Golem", 0);
        d.activate(0, beetle, "key", golem);
        d.settle();
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        d.ok(0, new Action.Select(java.util.List.of(golem.uid)));       // envoie la cible à la place du Scarabée
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, beetle));
        assertEquals(ZoneType.GRAVEYARD, zone(d, golem));
    }

    @Test
    void beetleTargetIsProtectedFromEffects() {
        RealDuel d = turn(3);
        CardInstance beetle = xyz(d, "Number 66: Master Key Beetle", 0, 2);
        CardInstance trap = d.setCard("Jar of Greed", 0);
        d.activate(0, beetle, "key", trap);
        d.settle();
        CardInstance wipe = d.hand("Heavy Storm", 0);
        d.activate(0, wipe);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, trap));
    }

    // ---------------- Number 104 / C104

    @Test
    void masqueradeNegatesAMonsterEffectInTheBattlePhaseAndMills() {
        RealDuel d = turn(3);
        emptyHand(d, 1);
        CardInstance m = xyz(d, "Number 104: Masquerade", 0, 1);
        CardInstance ferret = d.monster("Fencing Fire Ferret", 1);
        int deck = d.e.state().player(1).deck().size(), lp = d.lp(1);
        d.activate(0, m, "mill");
        d.settle();
        assertEquals(deck - 1, d.e.state().player(1).deck().size());
        battle(d);
        attackNow(d, m, ferret);
        d.untilOffered(0, m);
        d.activate(0, m, "mask");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, m), "effet du Furet annulé");
        assertEquals(lp - 1000 - 800, d.lp(1));
    }

    @Test
    void umbralDestroysASpellTrapThenCrushesAMonsterEffect() {
        RealDuel d = turn(3);
        CardInstance sentry = xyz(d, "Number 102: Star Seraph Sentry", 1, 3);
        CardInstance c104 = xyz(d, "Number C104: Umbral Horror Masquerade", 0, 1, "Number 104: Masquerade");
        CardInstance mine = d.monster("Gogogo Golem", 0);
        d.advanceTo(4, Phase.MAIN1);
        int lp = d.lp(0);
        CardInstance card = d.hand("Beaver Warrior", 1);
        assertNotNull(card);
        d.activate(1, sentry, "judge", mine);
        d.untilOffered(0, c104);
        d.activate(0, c104, "horror");
        int hand = d.handSize(1), foeLp = d.lp(1);
        d.choose(c104.overlayUnits().getFirst());                 // le Matériel détaché
        option(d, 0);                                              // « envoyer 1 carte au hasard ? » oui
        d.settle();
        assertEquals(hand - 1, d.handSize(1));
        assertEquals(foeLp / 2, d.lp(1));
        assertEquals(1800, d.atk(mine), "activation annulée");
        assertEquals(lp, d.lp(0));
    }

    @Test
    void umbralDestroysASpellTrapWhenSpecialSummoned() {
        RealDuel d = turn(3);
        CardInstance trap = d.setCard("Jar of Greed", 1);
        CardInstance c104 = extra(d, "Number C104: Umbral Horror Masquerade", 0);
        CardInstance[] mats = new CardInstance[4];
        for (int i = 0; i < 4; i++) mats[i] = d.monster("Curse of Dragon", 0);
        procedure(d, 0, c104, mats);
        d.toTrigger(c104);
        fire(d, c104, trap);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
    }

    // ---------------- Numeron Force

    @Test
    void numeronForceRanksUpAndNegatesEverythingElse() {
        RealDuel d = turn(3);
        CardInstance base = xyz(d, "Number 39: Utopia", 0, 2);
        CardInstance foe = xyz(d, "Number 66: Master Key Beetle", 1, 2);
        CardInstance up = extra(d, "Number C39: Utopia Ray V", 0);
        CardInstance force = d.hand("Rank-Up-Magic Numeron Force", 0);
        d.activate(0, force, base);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, up));
        assertEquals(3, units(d, up));
        assertTrue(negated(d, d.e.state().card(foe.uid)));
        assertFalse(negated(d, d.e.state().card(up.uid)));
    }

    // ---------------- Xyz Reception

    @Test
    void receptionSummonsSameLevelNegatedAtZero() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance mine = d.monster("Gogogo Golem", 0);
        CardInstance card = d.hand("Xyz Reception", 0);
        assertFalse(d.canUse(0, card), "rien de même Niveau en main");
        CardInstance other = d.hand("Botanical Lion", 0);
        d.activate(0, card, mine);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, other));
        assertEquals(0, d.atk(other));
    }

    // ---------------- Revenge Shuffle / Reversal / Encore

    @Test
    void revengeShuffleSwapsTheAttackedXyz() {
        RealDuel d = turn(4);
        CardInstance mine = xyz(d, "Number 17: Leviathan Dragon", 0, 1);
        CardInstance old = d.grave("Number 39: Utopia", 0);
        old.markProperlySummoned();
        CardInstance trap = d.setCard("Xyz Revenge Shuffle", 0);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        battle(d);
        attackNow(d, foe, mine);
        d.untilOffered(0, trap);
        d.activate(0, trap, old);
        d.settle();
        assertEquals(ZoneType.EXTRA_DECK, zone(d, mine));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, old));
        assertEquals(1, units(d, old));
        assertEquals(ZoneType.OVERLAY, zone(d, trap));
    }

    @Test
    void reversalSwapsControlOfTwoXyz() {
        RealDuel d = turn(3);
        CardInstance mine = xyz(d, "Number 39: Utopia", 0, 1);
        CardInstance foe = xyz(d, "Number 17: Leviathan Dragon", 1, 1);
        CardInstance trap = d.setCard("Xyz Reversal", 0);
        d.activate(0, trap, foe, mine);
        d.settle();
        assertEquals(1, d.e.state().card(mine.uid).controller());
        assertEquals(0, d.e.state().card(foe.uid).controller());
    }

    @Test
    void encoreReturnsTheXyzAndRebuildsItsMaterials() {
        RealDuel d = turn(3);
        CardInstance foe = xyz(d, "Number 17: Leviathan Dragon", 1, 3, "Curse of Dragon", "Jar of Greed", "Beaver Warrior");
        CardInstance spell = d.hand("Xyz Encore", 0);
        CardInstance trap = d.setCard("Jar of Greed", 1);
        d.activate(0, spell, foe);
        assertFalse(d.canUse(1, trap), "aucune réponse");
        d.settle();
        assertEquals(ZoneType.EXTRA_DECK, zone(d, foe));
        CardInstance curse = d.onField(1, "Curse of Dragon"), beaver = d.onField(1, "Beaver Warrior");
        assertNotNull(curse);
        assertNotNull(beaver);
        assertEquals(BattlePosition.FACE_UP_DEFENSE, curse.position());
        assertEquals(4, d.e.effectiveLevel(curse));
        assertEquals(3, d.e.effectiveLevel(beaver));
    }

    // ---------------- Number 106

    @Test
    void giantHandSilencesAndPinsTheTarget() {
        RealDuel d = turn(3);
        CardInstance hand = xyz(d, "Number 106: Giant Hand", 0, 2);
        CardInstance sentry = xyz(d, "Number 102: Star Seraph Sentry", 1, 3);
        CardInstance mine = d.monster("Gogogo Golem", 0);
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, sentry, "judge", mine);
        d.untilOffered(0, hand);
        d.activate(0, hand, "grip", sentry);
        d.settle();
        assertEquals(0, units(d, hand));
        assertTrue(negated(d, d.e.state().card(sentry.uid)));
        assertFalse(d.submit(1, new Action.ChangePosition(sentry.uid)).accepted());
    }

    // ---------------- Ferret, Talaya, Calibrator, Reverse Glasses, Bracchio

    @Test
    void ferretDestroysAndBurnsWhenDestroyed() {
        RealDuel d = turn(3);
        CardInstance ferret = d.monster("Fencing Fire Ferret", 0);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        int lp = d.lp(1);
        CardInstance hole = d.hand("Raigeki Break", 0);
        assertNotNull(hole);
        CardInstance brk = d.setCard("Raigeki Break", 0);
        d.activate(0, brk, ferret);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, ferret));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(lp - 500, d.lp(1));
    }

    @Test
    void talayaGrowsAndShieldsOtherPlants() {
        RealDuel d = turn(3);
        CardInstance t = d.monster("Talaya, Princess of Cherry Blossoms", 0);
        CardInstance lion = d.monster("Botanical Lion", 1);
        CardInstance mine = d.monster("Botanical Lion", 0);
        assertEquals(3000, d.atk(t));
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, t), "Talaya n'est pas protégée par elle-même");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, lion));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine));
    }

    @Test
    void calibratorCountsOpposingRanks() {
        RealDuel d = turn(3);
        CardInstance c = d.monster("The Calibrator", 0);
        xyz(d, "Number 39: Utopia", 1, 1);
        xyz(d, "Number 17: Leviathan Dragon", 1, 1);
        xyz(d, "Number 39: Utopia", 0, 1);
        assertEquals(1500 + 7 * 300, d.atk(c));
    }

    @Test
    void reverseGlassesHalvesEveryFaceUpMonsterUntilEndPhase() {
        RealDuel d = turn(3);
        CardInstance a = d.monster("Blue-Eyes White Dragon", 0), b = d.monster("Gogogo Golem", 1);
        CardInstance trap = d.setCard("Reverse Glasses", 0);
        d.activate(0, trap);
        d.settle();
        assertEquals(1500, d.atk(a));
        assertEquals(900, d.atk(b));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(3000, d.atk(a));
    }

    @Test
    void bracchioRaidusIsFusionSummoned() {
        RealDuel d = turn(3);
        CardInstance b = extra(d, "Bracchio-raidus", 0);
        d.hand("Two-Headed King Rex", 0);
        d.hand("Crawling Dragon #2", 0);
        CardInstance poly = d.hand("Polymerization", 0);
        d.activate(0, poly);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
    }

    // ---------------- cas limites

    @Test
    void sentryHalvesTheBattleDamageOfTheTurnAfterDetaching() {
        RealDuel d = turn(4);
        emptyHand(d, 1);
        CardInstance sentry = xyz(d, "Number 102: Star Seraph Sentry", 0, 1);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        int lp = d.lp(0);
        battle(d);
        attackNow(d, foe, sentry);
        d.passAll();
        d.choose(d.e.state().card(sentry.uid).overlayUnits().getFirst());
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, sentry));
        assertEquals(lp - 500, d.lp(0), "le combat qui a déclenché le remplacement est déjà compté");
        CardInstance second = d.monster("Blue-Eyes White Dragon", 1);
        attackNow(d, second, sentry);
        d.settle();
        assertEquals(lp - 750, d.lp(0), "500 divisés par deux");
    }

    @Test
    void giantHandReleasesTheTargetWhenItLeaves() {
        RealDuel d = turn(3);
        CardInstance hand = xyz(d, "Number 106: Giant Hand", 0, 2);
        CardInstance sentry = xyz(d, "Number 102: Star Seraph Sentry", 1, 3);
        CardInstance mine = d.monster("Gogogo Golem", 0);
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, sentry, "judge", mine);
        d.untilOffered(0, hand);
        d.activate(0, hand, "grip", sentry);
        d.settle();
        d.activate(1, d.hand("Dark Hole", 1));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, hand));
        if (d.e.state().card(sentry.uid).zone() == ZoneType.MONSTER_ZONE) assertFalse(negated(d, d.e.state().card(sentry.uid)));
    }

    @Test
    void agentAndForceAreNotOfferedWithoutATarget() {
        RealDuel d = turn(3);
        xyz(d, "Number 17: Leviathan Dragon", 0, 1);
        assertFalse(d.canUse(0, d.grave("Xyz Agent", 0)));
        extra(d, "Number C39: Utopia Ray V", 0);
        assertFalse(d.canUse(0, d.hand("Rank-Up-Magic Numeron Force", 0)), "Dragon : pas de « Number C » Dragon de Rang 4");
    }
}
