package com.ygocraft.core;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.state.DuelView;
import org.junit.jupiter.api.Test;

/** High-Speed Riders, lot B : Chanbara, Magies, Piège, Résonateurs, Red Dragon Archfiend. */
class HsrdBCardsTest {

    /** Répond aux questions de résolution avec le premier choix jusqu'à l'état libre. */
    private static void answer(RealDuel d) {
        for (int i = 0; i < 12; i++) {
            d.passAll();
            if (!(d.decision() instanceof PendingDecision.SelectCards s)) return;
            d.ok(s.player(), new Action.Select(s.candidates().subList(0, s.min())));
        }
    }

    @Test
    void chanbaraGains200PerBattleAndAttacksTwice() {
        RealDuel d = turn(3);
        CardInstance c = d.summonedMonster("Hi-Speedroid Chanbara", 0);
        CardInstance a = d.monster("Kuriboh", 1), b = d.monster("Kuriboh", 1);
        attack(d, c, a);
        d.settle();
        assertEquals(2200, d.atk(c));
        d.ok(0, new Action.DeclareAttack(c.uid, b.uid));
        d.settle();
        assertEquals(2400, d.atk(c));
        assertFalse(d.submit(0, new Action.DeclareAttack(c.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void chanbaraSentToGraveAddsBanishedSpeedroid() {
        RealDuel d = turn(1);
        CardInstance c = d.summonedMonster("Hi-Speedroid Chanbara", 0);
        CardInstance top = d.banished("Speedroid Terrortop", 0);
        d.hand("Fissure", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.where(1, ZoneType.HAND, x -> x.data.name().equals("Fissure")).getFirst());
        d.passAll();
        fire(d, c, top);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, top));
    }

    @Test
    void speedRecoveryRevivesThenFromGraveOnLaterTurnOnly() {
        RealDuel d = turn(1);
        CardInstance card = d.hand("Speed Recovery", 0), top = d.grave("Speedroid Terrortop", 0), yoyo = d.grave("Speedroid Double Yoyo", 0);
        d.activate(0, card, top);
        answer(d);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, top));
        d.assertNeverOffered(0, card);   // envoyée ce tour
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, card, "grave_recovery", yoyo);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, yoyo));
        assertEquals(ZoneType.BANISHED, zone(d, card));
    }

    @Test
    void shockSurpriseBanishesUpToTwoAndDestroysThatMany() {
        RealDuel d = turn(1);
        CardInstance card = d.hand("Shock Surprise", 0), a = d.grave("Speedroid Terrortop", 0), b = d.grave("Speedroid Double Yoyo", 0);
        CardInstance x = d.monster("Gemini Elf", 1), y = d.setCard("Mirror Force", 1);
        d.activate(0, card);
        for (int i = 0; i < 6 && d.decision() instanceof PendingDecision.SelectCards s; i++) {
            var want = s.candidates().contains(a.uid) ? java.util.List.of(a.uid, b.uid) : java.util.List.of(x.uid, y.uid);
            d.ok(s.player(), new Action.Select(want));
        }
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, x));
        assertEquals(ZoneType.GRAVEYARD, zone(d, y));
    }

    @Test
    void shockSurpriseNeedsASpeedroidAndATarget() {
        RealDuel d = turn(1);
        CardInstance card = d.hand("Shock Surprise", 0);
        d.monster("Gemini Elf", 1);
        d.assertNeverOffered(0, card);
    }

    @Test
    void diceRollBattleBanishesBothAndSummonsFromExtra() {
        RealDuel d = turn(2);
        CardInstance trap = d.setCard("Dice Roll Battle", 0), yoyo = d.grave("Speedroid Double Yoyo", 0);
        CardInstance red = d.hand("Speedroid Red-Eyed Dice", 0), ch = extra(d, "Hi-Speedroid Chanbara", 0);
        CardInstance foe = d.monster("Gemini Elf", 1);
        attack(d, foe, null);
        d.windowFor(0);
        d.activate(0, trap, yoyo);
        answer(d);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, yoyo));
        assertEquals(ZoneType.BANISHED, zone(d, red));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ch));
    }

    @Test
    void diceRollBattleFromGraveForcesAnOpponentSynchroToAttack() {
        RealDuel d = turn(2);
        CardInstance card = d.grave("Dice Roll Battle", 0), mine = d.summonedMonster("Stardust Dragon", 0);
        CardInstance foe = d.summonedMonster("Hi-Speedroid Chanbara", 1);
        d.assertNeverOffered(0, card);       // Main Phase : pas la Battle Step
        CardInstance elf = d.monster("Gemini Elf", 1), kuri = d.monster("Kuriboh", 0);
        attack(d, elf, kuri);
        d.windowFor(0);
        d.activate(0, card, "grave_dicebattle", mine, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.BANISHED, zone(d, card));
        assertTrue(d.lp(1) <= 7500);
    }

    @Test
    void redResonatorSummonsFromHandThenHealsByAtk() {
        RealDuel d = turn(1);
        CardInstance red = d.hand("Red Resonator", 0), small = d.hand("Gemini Elf", 0), big = d.hand("Gaia The Fierce Knight", 0);
        normal(d, 0, red);
        fire(d, red);
        d.passAll();
        var q = (PendingDecision.SelectCards) d.decision();
        assertFalse(q.candidates().contains(big.uid));
        pick(d, small);
        option(d, 0);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, small));
        CardInstance red2 = d.grave("Red Resonator", 0), reborn = d.hand("Monster Reborn", 0);
        d.activate(0, reborn, red2);
        answer(d);
        fire(d, red2, small);
        d.settle();
        assertEquals(9900, d.lp(0));
    }

    @Test
    void synkronResonatorFromHandWithASynchroOnceAndRecoversFromField() {
        RealDuel d = turn(1);
        CardInstance a = d.hand("Synkron Resonator", 0), b = d.hand("Synkron Resonator", 0);
        assertFalse(tryProcedure(d, 0, a));
        d.summonedMonster("Stardust Dragon", 1);
        procedure(d, 0, a);
        d.settle();
        assertFalse(tryProcedure(d, 0, b), "1 fois par tour par ce moyen");
        CardInstance red = d.grave("Red Resonator", 0), fissure = d.hand("Fissure", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, fissure);
        d.passAll();
        fire(d, a, red);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, red));
    }

    @Test
    void chainResonatorSummonsAResonatorOnlyWithASynchro() {
        RealDuel d = turn(1);
        CardInstance red = d.deck("Red Resonator", 0), c = d.hand("Chain Resonator", 0);
        d.summonedMonster("Stardust Dragon", 1);
        normal(d, 0, c);
        fire(d, c);
        d.passAll();
        pick(d, red);
        option(d, 0);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, red));
    }

    @Test
    void chainResonatorWithoutSynchroDoesNothing() {
        RealDuel d = turn(1);
        d.deck("Red Resonator", 0);
        normal(d, 0, d.hand("Chain Resonator", 0));
        d.passAll();
        assertTrue(d.decision() instanceof PendingDecision.OpenGameState);
    }

    @Test
    void mirrorResonatorSummonsFromGraveWhenOnlyTheOpponentHasExtraMonsters() {
        RealDuel d = turn(2);
        CardInstance m = d.grave("Mirror Resonator", 0);
        CardInstance red = d.monster("Red Resonator", 1), kuri = d.monster("Summoned Skull", 1);
        CardInstance syn = extra(d, "Stardust Dragon", 1);
        d.synchro(1, syn, red, kuri);
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, m, "grave_mres#grave");
        answer(d);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, m));

        d.activate(0, m, "mirror_level", now(d, syn));
        d.settle();
        assertTrue(d.e.viewFor(0).markersOf(m.uid).stream().anyMatch(k -> k.key().equals(DuelView.Marker.SYNCHRO_LEVEL) && k.value() == 8));
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, m), "bannie quand elle quitte le Terrain");
    }

    @Test
    void mirrorResonatorUsesTheCopiedLevelForSynchro() {
        RealDuel d = turn(1);
        CardInstance m = d.monster("Mirror Resonator", 0), yoyo = d.monster("Speedroid Double Yoyo", 0);
        CardInstance foe = d.monster("Gemini Elf", 1), syn = extra(d, "Stardust Dragon", 0);
        d.activate(0, m, "mirror_level", foe);        // Niveau 4
        d.settle();
        d.synchro(0, syn, m, yoyo);                   // 4 + 4 = 8
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, syn));
    }

    @Test
    void redCocoonEquipsAndNegatesOnlyWhileBattlingAnOpponentMonster() {
        RealDuel d = turn(3);
        CardInstance drake = d.summonedMonster("Scarlight Red Dragon Archfiend", 0), cocoon = d.setCard("Red Cocoon", 0);
        CardInstance foe = d.monster("Gemini Elf", 1), bystander = d.monster("Sangan", 1), mine = d.monster("Sangan", 0);
        d.activate(0, cocoon, drake);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, cocoon));
        assertFalse(d.e.isNegated(bystander.uid));
        attack(d, drake, foe);
        assertTrue(d.e.isNegated(bystander.uid), "annulé pendant le combat");
        assertFalse(d.e.isNegated(mine.uid), "seulement les monstres adverses");
        d.settle();
        assertFalse(d.e.isNegated(bystander.uid), "fini avec la Damage Step");
        attack(d, mine, bystander);
        assertFalse(d.e.isNegated(foe.uid), "un monstre non équipé ne compte pas");
    }

    @Test
    void redCocoonSentThisTurnRevivesRedDragonArchfiendInTheEndPhase() {
        RealDuel d = turn(1);
        CardInstance drake = d.grave("Scarlight Red Dragon Archfiend", 0), cocoon = d.hand("Red Cocoon", 0);
        d.e.state().card(drake.uid).markProperlySummoned();
        cocoon = d.setCard("Red Cocoon", 0);
        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, cocoon);
        d.settle();
        d.ok(0, new Action.NextPhase());
        fire(d, cocoon, drake);
        answer(d);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, drake));
    }

    @Test
    void abyssNegatesAFaceUpCardAndRevivesATuner() {
        RealDuel d = turn(3);
        CardInstance abyss = d.summonedMonster("Hot Red Dragon Archfiend Abyss", 0), tuner = d.grave("Red Resonator", 0);
        CardInstance jinzo = d.monster("Jinzo", 1);
        d.activate(0, abyss, "abyss_negate", jinzo);
        d.settle();
        assertTrue(d.e.isNegated(jinzo.uid));
        assertTrue(d.offer(0, abyss, "abyss_negate").isEmpty(), "1 par tour");
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(abyss.uid, jinzo.uid));
        d.passAll();
        fire(d, abyss, tuner);
        d.settle();
        assertEquals(DEF, now(d, tuner).position());
        d.endTurn();
        assertFalse(d.e.isNegated(jinzo.uid));
    }

    @Test
    void baneTributesToReviveArchfiendAndSummonsTwoTuners() {
        RealDuel d = turn(3);
        CardInstance bane = d.summonedMonster("Hot Red Dragon Archfiend Bane", 0), fodder = d.monster("Kuriboh", 0);
        CardInstance drake = d.grave("Scarlight Red Dragon Archfiend", 0);
        d.e.state().card(drake.uid).markProperlySummoned();
        d.activate(0, bane, "bane_revive", drake);
        pick(d, fodder);
        answer(d);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, drake));
        assertEquals(ZoneType.GRAVEYARD, zone(d, fodder));
        CardInstance inDeck = d.deck("Red Resonator", 0), inGrave = d.grave("Red Resonator", 0);
        attack(d, bane, null);
        d.passAll();
        fire(d, bane);
        answer(d);
        d.settle();
        assertEquals(DEF, now(d, inDeck).position());
        assertEquals(DEF, now(d, inGrave).position());
    }

    @Test
    void synchroMaterialsOfTheHotRedDragons() {
        RealDuel d = turn(1);
        CardInstance drake = d.summonedMonster("Scarlight Red Dragon Archfiend", 0), tuner = d.monster("Red Resonator", 0);
        CardInstance bane = extra(d, "Hot Red Dragon Archfiend Bane", 0);
        d.synchro(0, bane, tuner, drake);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, bane));
    }

    @Test
    void synchroAbyssNeedsDarkDragonSynchro() {
        RealDuel d = turn(1);
        CardInstance drake = d.summonedMonster("Scarlight Red Dragon Archfiend", 0), tuner = d.monster("Chain Resonator", 0);
        CardInstance abyss = extra(d, "Hot Red Dragon Archfiend Abyss", 0);
        d.synchro(0, abyss, tuner, drake);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, abyss));
    }

    @Test
    void scarlightDestroysWeakerSpecialSummonedEffectMonsters() {
        RealDuel d = turn(1);
        CardInstance drake = d.summonedMonster("Scarlight Red Dragon Archfiend", 0);
        CardInstance normal = d.monster("Gemini Elf", 1);
        d.assertNeverOffered(0, drake);
        CardInstance r1 = d.grave("Red Resonator", 0), reborn = d.hand("Monster Reborn", 0);
        d.activate(0, reborn, r1);
        answer(d);
        d.settle();
        d.activate(0, drake, "scarlight");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, r1));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, normal));
        assertEquals(7500, d.lp(1));
    }

    @Test
    void mirrorResonatorFromHandNotWhileYouControlAnExtraDeckMonster() {
        RealDuel d = turn(2);
        CardInstance m = d.hand("Mirror Resonator", 0);
        CardInstance red = d.monster("Red Resonator", 1), skull = d.monster("Summoned Skull", 1);
        CardInstance theirs = extra(d, "Stardust Dragon", 1);
        d.synchro(1, theirs, red, skull);
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        assertTrue(d.offer(0, m, "grave_mres#hand").isPresent(), "depuis la main");
        CardInstance mine = extra(d, "Stardust Dragon", 0), tuner = d.monster("Red Resonator", 0), big = d.monster("Summoned Skull", 0);
        d.synchro(0, mine, tuner, big);
        d.settle();
        assertTrue(d.offer(0, m, "grave_mres#hand").isEmpty());
    }

    @Test
    void chanbaraAlsoGainsWhenAttacked() {
        RealDuel d = turn(2);
        CardInstance c = d.summonedMonster("Hi-Speedroid Chanbara", 0), foe = d.monster("Gemini Elf", 1);
        attack(d, foe, c);
        d.settle();
        assertEquals(2200, d.atk(c));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe), "2200 contre 1900");
    }

    @Test
    void terrortopSearchOnlyOncePerTurn() {
        RealDuel d = turn(1);
        CardInstance top = d.hand("Speedroid Terrortop", 0), second = d.hand("Speedroid Terrortop", 0);
        d.deck("Speedroid Double Yoyo", 0);
        d.deck("Speedroid Menko", 0);
        procedure(d, 0, top);
        d.passAll();
        fire(d, top);
        answer(d);
        d.settle();
        normal(d, 0, second);
        d.passAll();
        assertTrue(d.decision() instanceof PendingDecision.OpenGameState, d.decision().toString());
    }
}
