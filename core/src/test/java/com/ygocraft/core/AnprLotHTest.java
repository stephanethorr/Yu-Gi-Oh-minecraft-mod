package com.ygocraft.core;

import com.ygocraft.cards.mrl.MrlScripts;
import com.ygocraft.engine.DuelDeck;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Lot H (ANPR, SOVR, Tragoedia, Gemini Soldier, Regretful Rebirth). */
class AnprLotHTest {
    private static final String B = "Beaver Warrior";

    static {
        // Ritual of Grace est au lot G : branchée ici sur la Magie Rituelle commune tant qu'elle n'est pas fusionnée.
        if (!RealDuel.scripts().has(60234913L)) RealDuel.scripts().register(MrlScripts.ritualSpell(60234913L, 61757117L));
    }

    private static int count(RealDuel d, int p, String name) {
        return (int) d.e.state().player(p).monsters().stream().filter(c -> c.data.name().equals(name)).count();
    }

    /** Résout la Magie Rituelle activée : Sacrifie {@code tributes}, en Attaque. */
    private static void ritualWith(RealDuel d, CardInstance... tributes) {
        d.passAll();
        for (int i = 0; i < 4 && d.decision() instanceof PendingDecision.SelectCards s; i++)
            d.ok(s.player(), new Action.Select(s.candidates().contains(tributes[0].uid)
                    ? java.util.Arrays.stream(tributes).map(c -> c.uid).toList() : s.candidates().subList(0, 1)));
    }

    // ------------------------------------------------------------------ Tragoedia

    @Test
    void tragoediaRisesOnBattleDamageAndGrowsWithTheHand() {
        RealDuel d = turn(2);
        CardInstance trag = d.hand("Tragoedia", 0);
        d.monster("Summoned Skull", 1);
        attack(d, d.e.state().player(1).monsters().getFirst(), null);
        fire(d, trag);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, trag));
        assertEquals(600 * d.handSize(0), d.atk(trag));
        assertEquals(600 * d.handSize(0), d.e.effectiveDef(now(d, trag)));
    }

    @Test
    void tragoediaTakesAMonsterOfTheSentLevelAndCopiesALevel() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance trag = d.monster("Tragoedia", 0), sent = d.hand("Kuriboh", 0), dead = d.grave("Dark Magician", 0);
        CardInstance wrong = d.monster(B, 1), right = d.monster("Petit Moth", 1);
        var offer = d.offer(0, trag, "take").orElseThrow();
        d.ok(0, new Action.Activate(trag.uid, offer.effectKey(), List.of()));
        pick(d, sent);
        var t = (PendingDecision.SelectCards) d.decision();
        assertTrue(t.candidates().contains(right.uid));
        assertFalse(t.candidates().contains(wrong.uid), "Niveau 4 ≠ Niveau 1");
        pick(d, right);
        d.settle();
        assertEquals(0, now(d, right).controller());
        assertEquals(ZoneType.GRAVEYARD, zone(d, sent));
        assertFalse(d.offer(0, trag, "take").isPresent(), "une fois par tour");
        d.activate(0, trag, "level", dead);
        d.settle();
        assertEquals(7, d.e.effectiveLevel(now(d, trag)));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(10, d.e.effectiveLevel(now(d, trag)));
    }

    // ------------------------------------------------------------------ Gemini

    @Test
    void geminiSoldierSurvivesOnceAndCallsAGemini() {
        RealDuel d = turn(3);
        CardInstance soldier = d.monster("Gemini Soldier", 0), friend = onDeck(d, "Infinity Dark", 0);
        onDeck(d, "Gemini Soldier", 0);
        soldier.unlockGemini();
        CardInstance skull = d.monster("Summoned Skull", 1);
        attack(d, soldier, skull);
        d.toTrigger(soldier);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(0, new Action.Activate(soldier.uid, t.trigger().effectKey(), List.of()));
        d.passAll();
        var s = (PendingDecision.SelectCards) d.decision();
        assertEquals(List.of(friend.uid), s.candidates(), "ni lui-même ni un autre Gemini Soldier");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, soldier), "1re destruction au combat évitée");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, friend));
    }

    @Test
    void dormantGeminiSoldierHasNoEffect() {
        RealDuel d = turn(3);
        CardInstance soldier = d.monster("Gemini Soldier", 0), skull = d.monster("Summoned Skull", 1);
        attack(d, soldier, skull);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, soldier));
    }

    @Test
    void crusaderPlacesASpellCounterAndGains600() {
        RealDuel d = turn(3);
        CardInstance crusader = d.monster("Crusader of Endymion", 0), magician = d.monster("Skilled Dark Magician", 0);
        assertFalse(d.canUse(0, crusader), "Gemini endormi");
        crusader.unlockGemini();
        assertFalse(d.offer(0, crusader).orElseThrow().targetCandidates().contains(crusader.uid));
        d.activate(0, crusader, magician);
        d.settle();
        assertEquals(2500, d.atk(crusader));
        assertFalse(d.canUse(0, crusader));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1900, d.atk(crusader));
    }

    @Test
    void geminiBoosterEquipsAndAwakensWhenDestroyed() {
        RealDuel d = turn(3);
        CardInstance gem = d.monster("Gemini Soldier", 0), other = d.monster("Infinity Dark", 0), booster = d.setCard("Gemini Booster", 0);
        CardInstance duster = d.hand("Harpie's Feather Duster", 1);
        d.activate(0, booster, gem);
        d.passAll();
        assertEquals(1200, d.atk(gem));
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, duster);
        d.passAll();
        d.toTrigger(booster);
        fire(d, booster, other);
        d.settle();
        assertTrue(now(d, other).geminiUnlocked());
        assertEquals(500, d.atk(gem));
    }

    @Test
    void geminiCounterHidesAGeminiAndNegatesASpell() {
        RealDuel d = turn(2);
        CardInstance gem = d.monster("Gemini Soldier", 0), counter = d.setCard("Gemini Counter", 0);
        CardInstance hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.untilOffered(0, counter);
        d.activate(0, counter);
        pick(d, gem);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gem));
        assertEquals(DOWN, now(d, gem).position());
        assertEquals(ZoneType.GRAVEYARD, zone(d, hole));
    }

    // ------------------------------------------------------------------ monstres ANPR

    @Test
    void cardBlockerTurnsToDefenseAndTakesTheAttack() {
        RealDuel d = turn(3);
        CardInstance blocker = d.hand("Card Blocker", 0);
        normal(d, 0, blocker);
        d.settle();
        assertEquals(DEF, now(d, blocker).position());
        CardInstance mine = d.monster(B, 0), skull = d.monster("Kuriboh", 1);
        d.advanceTo(4, Phase.MAIN1);
        attack(d, skull, mine);
        fire(d, blocker);          // détourne l'attaque
        d.passAll();
        d.toTrigger(blocker);      // puis, devenue la cible, envoie des cartes
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(0, new Action.Activate(blocker.uid, t.trigger().effectKey(), List.of()));
        int grave = d.graveSize(0);
        option(d, 2);
        assertEquals(grave + 3, d.graveSize(0));
        assertEquals(1900, d.e.effectiveDef(now(d, blocker)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine));
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(400, d.e.effectiveDef(now(d, blocker)));
    }

    @Test
    void arcanaJokerNegatesByDiscardingTheSameType() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        CardInstance joker = d.monster("Arcana Knight Joker", 0);
        CardInstance fissure = d.hand("Raigeki Break", 1);
        CardInstance hole = d.setCard("Raigeki Break", 1), fodder = d.hand(B, 1);
        d.activate(1, hole, joker);
        pick(d, fodder);
        assertFalse(d.canUse(0, joker), "aucun Piège à défausser");
        d.hand("Kuriboh", 0);
        assertFalse(d.canUse(0, joker), "un monstre n'annule pas un Piège");
        CardInstance trap = d.hand("Jar of Greed", 0);
        d.activate(0, joker);
        pick(d, trap);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, joker));
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
        assertNotNull(fissure);
    }

    @Test
    void arcanaJokerNeedsItsThreeKnights() {
        RealDuel d = turn(3);
        CardInstance joker = extra(d, "Arcana Knight Joker", 0), poly = d.hand("Polymerization", 0);
        d.monster("Queen's Knight", 0);
        d.monster("Jack's Knight", 0);
        d.monster(B, 0);
        assertFalse(d.canUse(0, poly));
        d.monster("King's Knight", 0);
        d.activate(0, poly);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, joker));
    }

    @Test
    void seaHunterNegatesWhatItFoughtEvenInTheGraveyard() {
        RealDuel d = turn(3);
        CardInstance hunter = d.monster("Armed Sea Hunter", 0), sangan = d.monster("Sangan", 1);
        d.monster("Turu-Purun", 0);
        attack(d, hunter, sangan);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, sangan));
        assertTrue(d.events(com.ygocraft.engine.event.DuelEvent.CardRevealed.class).isEmpty(), "Sangan n'a rien cherché");
    }

    @Test
    void seaHunterWithoutAnotherWaterDoesNothing() {
        RealDuel d = turn(3);
        CardInstance hunter = d.monster("Armed Sea Hunter", 0), sangan = d.monster("Sangan", 1);
        onDeck(d, "Kuriboh", 1);
        attack(d, hunter, sangan);
        d.settle();
        assertFalse(d.events(com.ygocraft.engine.event.DuelEvent.CardRevealed.class).isEmpty(), "Sangan cherche");
        assertFalse(d.log.stream().anyMatch(x -> x instanceof com.ygocraft.engine.event.DuelEvent.ChainLinkAdded a && a.uid() == hunter.uid));
    }

    @Test
    void seaHunterNegatesASurvivor() {
        RealDuel d = turn(3);
        CardInstance hunter = d.monster("Armed Sea Hunter", 0), blocker = d.monster("Card Blocker", 1, DEF);
        d.monster("Turu-Purun", 0);
        blocker.setPosition(DEF);
        CardInstance wall = d.monster("Mystical Elf", 1, DEF), worm = d.monster("Man-Eater Bug", 1, DOWN);
        attack(d, hunter, worm);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, hunter), "FLIP du Ver annulé, même détruit");
        assertNotNull(wall);
    }

    @Test
    void seaHunterSacrificesASmallWaterInsteadOfItself() {
        RealDuel d = turn(2);
        CardInstance hunter = d.monster("Armed Sea Hunter", 0), shield = d.monster("Turu-Purun", 0);
        CardInstance skull = d.monster("Summoned Skull", 1);
        attack(d, skull, hunter);
        d.passAll();
        for (int i = 0; i < 5 && !(d.decision() instanceof PendingDecision.SelectCards); i++) d.settleOneForTest();
        pick(d, shield);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, hunter));
        assertEquals(ZoneType.GRAVEYARD, zone(d, shield));
    }

    @Test
    void armityleIsSummonedByBanishingTheThreeBeasts() {
        RealDuel d = turn(3);
        CardInstance arm = extra(d, "Armityle the Chaos Phantasm", 0);
        CardInstance u = d.monster("Uria, Lord of Searing Flames", 0), h = d.monster("Hamon, Lord of Striking Thunder", 0),
                r = d.monster("Raviel, Lord of Phantasms", 0);
        procedure(d, 0, arm, u, h, r);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, u));
        assertEquals(10_000, d.atk(arm));
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(0, d.atk(arm));
        attack(d, skull, now(d, arm));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, arm), "indestructible au combat");
    }

    @Test
    void gaiaPlateComesFromTwoRocksHalvesItsEnemyAndNeedsRocks() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance gaia = d.hand("Gaia Plate the Earth Giant", 0);
        CardInstance r1 = d.grave("Haniwa", 0), r2 = d.grave("Haniwa", 0), r3 = d.grave("Stone Dragon", 0);
        d.ok(0, new Action.ProcedureSummon(gaia.uid, List.of(), Action.ANY_ZONE));
        pick(d, r1, r2);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gaia));
        CardInstance skull = d.monster("Summoned Skull", 1);
        attack(d, gaia, skull);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, skull));
        assertEquals(8000 - (2800 - 1250), d.lp(1), "ATK du Crâne divisée par 2");
        d.advanceTo(4, Phase.MAIN1);
        d.ok(1, new Action.NextPhase());
        for (int i = 0; i < 40 && !(d.decision() instanceof PendingDecision.SelectCards); i++)
            if (d.decision() instanceof PendingDecision.OpenGameState) d.ok(d.e.state().turnPlayer(), new Action.NextPhase());
            else d.settleOneForTest();
        pick(d, r3);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gaia));
        assertEquals(ZoneType.BANISHED, zone(d, r3));
        d.advanceTo(7, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, gaia), "plus de Rocher");
    }

    // ------------------------------------------------------------------ autres monstres SOVR

    @Test
    void northwemkoIsProtectedWhileTheSelectedCardsStay() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance ritual = d.hand("Divine Grace - Northwemko", 0), spell = d.hand("Ritual of Grace", 0);
        CardInstance t1 = d.monster(B, 0), t2 = d.monster(B, 0), foe = d.monster("Summoned Skull", 1);
        d.activate(0, spell);
        ritualWith(d, t1, t2);
        d.toTrigger(ritual);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertFalse(t.trigger().targetCandidates().contains(ritual.uid));
        d.ok(0, new Action.Activate(ritual.uid, t.trigger().effectKey(), List.of(foe.uid)));
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, d.hand("Raigeki", 1));     // détruit les monstres de p0 : protégée par le Crâne choisi
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ritual));
        d.e.state().moveCard(now(d, foe), ZoneType.GRAVEYARD, 1, -1);
        d.activate(1, d.hand("Raigeki", 1));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, ritual), "carte choisie partie : plus de protection");
    }

    @Test
    void clearViceDragonDoublesTheTargetAttackAndPaysInsteadOfDying() {
        RealDuel d = turn(3);
        CardInstance vice = d.monster("Clear Vice Dragon", 0), skull = d.monster("Summoned Skull", 1);
        assertEquals(0, d.atk(vice));
        attack(d, vice, skull);
        d.settle();
        assertEquals(8000 - 2500, d.lp(1));
        assertEquals(0, d.atk(vice));
        assertTrue(RealDuel.scripts().effectsOf(97811903L).stream().anyMatch(e -> e.restriction() != null
                && e.restriction().kind() == com.ygocraft.engine.effect.EffectParts.RestrictionKind.IGNORES_CLEAR_WORLD));
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, d.hand("Raigeki", 1));
        d.passAll();
        var s = (PendingDecision.SelectCards) d.decision();
        assertEquals(0, s.player());
        d.ok(0, new Action.Select(s.candidates().subList(0, 1)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, vice));
        d.activate(1, d.hand("Raigeki", 1));
        d.passAll();
        d.ok(0, new Action.Select(List.of()));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, vice), "« you can »");
    }

    @Test
    void clearViceDragonOwnEffectsStillDestroyIt() {
        RealDuel d = turn(3);
        CardInstance vice = d.monster("Clear Vice Dragon", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, vice));
    }

    @Test
    void oshaleonLuresAttacksAndSearchesASmallReptile() {
        RealDuel d = turn(2);
        CardInstance osha = d.monster("Oshaleon", 0), other = d.monster(B, 0), skull = d.monster("Summoned Skull", 1);
        CardInstance serpent = onDeck(d, "Sinister Serpent", 0);
        d.toBattle(2);
        assertFalse(d.submit(1, new Action.DeclareAttack(skull.uid, other.uid)).accepted());
        attack(d, skull, osha);
        fire(d, osha);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, serpent));
    }

    @Test
    void oshaleonInDefenseLuresNothing() {
        RealDuel d = turn(2);
        d.monster("Oshaleon", 0, DEF);
        CardInstance other = d.monster(B, 0), skull = d.monster("Summoned Skull", 1);
        attack(d, skull, other);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
    }

    @Test
    void presiderIsARitualTributeFromTheGraveAndItsMonsterDrawsOnKills() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance ritual = d.hand("Divine Grace - Northwemko", 0), spell = d.hand("Ritual of Grace", 0);
        CardInstance djinn = d.grave("Djinn Presider of Rituals", 0), t1 = d.monster(B, 0);
        d.activate(0, spell);
        ritualWith(d, djinn, t1);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, djinn));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ritual));
        CardInstance prey = d.monster(B, 1);
        d.toBattle(3);
        int hand = d.handSize(0);
        attack(d, now(d, ritual), prey);
        d.settle();
        assertEquals(hand + 1, d.handSize(0));
    }

    @Test
    void levelEaterLowersALevelAndCannotBeTributedOtherwise() {
        RealDuel d = turn(3);
        CardInstance eater = d.grave("Level Eater", 0), small = d.monster(B, 0), skull = d.monster("Summoned Skull", 0);
        var offer = d.offer(0, eater).orElseThrow();
        assertFalse(offer.targetCandidates().contains(small.uid), "Niveau 5 ou plus");
        d.activate(0, eater, skull);
        d.settle();
        assertEquals(5, d.e.effectiveLevel(skull));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, eater));
        assertTrue(d.e.cannotBeTributed(now(d, eater), false));
        assertFalse(d.e.cannotBeTributed(now(d, eater), true));
    }

    // ------------------------------------------------------------------ Pièges

    @Test
    void skillSuccessorBoostsThenAgainFromTheGraveNextTurns() {
        RealDuel d = turn(3);
        CardInstance mine = d.monster(B, 0), skill = d.setCard("Skill Successor", 0);
        d.activate(0, skill, mine);
        d.settle();
        assertEquals(1600, d.atk(mine));
        assertFalse(d.canUse(0, skill), "pas le tour où elle arrive au Cimetière");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1200, d.atk(mine));
        assertFalse(d.canUse(0, skill), "tour adverse");
        d.advanceTo(5, Phase.MAIN1);
        d.activate(0, skill, mine);
        d.settle();
        assertEquals(2000, d.atk(mine));
        assertEquals(ZoneType.BANISHED, zone(d, skill));
    }

    @Test
    void sealNegatesAChosenCardAndAsksForUpkeep() {
        RealDuel d = turn(3);
        CardInstance seal = d.setCard("Seal of Wickedness", 0), aura = d.monster("Armityle the Chaos Phantasm", 1);
        d.activate(0, seal);
        d.settle();
                d.toTrigger(seal);
        var p = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(0, new Action.Activate(seal.uid, p.trigger().effectKey(), List.of(aura.uid)));
        d.settle();
        assertEquals(0, d.atk(aura), "effets annulés ce tour");
        d.advanceTo(5, Phase.STANDBY);
        d.passAll();
        option(d, 0);
        d.settle();
        assertEquals(7500, d.lp(0));
        d.advanceTo(7, Phase.STANDBY);
        d.passAll();
        option(d, 1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, seal));
    }

    @Test
    void enlightenmentGivesAnotherAttackAndForbidsSummons() {
        RealDuel d = turn(3);
        CardInstance mage = d.monster("Skilled Dark Magician", 0), trap = d.setCard("Enlightenment", 0);
        CardInstance a = d.monster(B, 1), b = d.monster(B, 1);
        attack(d, mage, a);
        d.untilOffered(0, trap);
        d.activate(0, trap);
        d.settle();
        attack(d, mage, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        d.advanceTo(3, Phase.MAIN2);
        assertFalse(tryNormal(d, 0, d.hand(B, 0)));
    }

    @Test
    void spiderEggNeedsThreeInsectsAndAnswersADirectAttack() {
        RealDuel d = turn(2);
        CardInstance egg = d.setCard("Spider Egg", 0), skull = d.monster("Summoned Skull", 1);
        d.grave("Man-Eater Bug", 0);
        d.grave("Man-Eater Bug", 0);
        d.toBattle(2);
        attack(d, skull, null);
        assertFalse(d.canUse(0, egg));
        d.settle();
        d.grave("Man-Eater Bug", 0);
        d.advanceTo(4, Phase.MAIN1);
        d.toBattle(4);
        attack(d, skull, null);
        d.activate(0, egg);
        d.settle();
        assertEquals(3, count(d, 0, "Spider Token"));
        assertEquals(8000 - 2500, d.lp(0), "seule la 1re attaque est passée");
    }

    @Test
    void wolfSummonsTheTwinsAfterADirectHit() {
        RealDuel d = turn(2);
        CardInstance wolf = d.setCard("Wolf in Sheep's Clothing", 0), skull = d.monster("Summoned Skull", 1);
        CardInstance h = d.hand("Kuriboh", 0), twin = onDeck(d, "Kuriboh", 0);
        attack(d, skull, null);
        d.untilOffered(0, wolf);
        d.activate(0, wolf);
        d.passAll();
        pick(d, h);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, h));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, twin));
    }

    @Test
    void regretfulRebirthBringsTheFallenBackUntilYourEndPhase() {
        RealDuel d = turn(2);
        CardInstance trap = d.setCard("Regretful Rebirth", 0), mine = d.monster(B, 0), skull = d.monster("Summoned Skull", 1);
        attack(d, skull, mine);
        d.untilOffered(0, trap);
        d.activate(0, trap, mine);
        d.settle();
        assertEquals(DEF, now(d, mine).position());
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine), "pas à l'End Phase adverse");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
    }

    @Test
    void slipSummonBorrowsAMonsterUntilTheEndPhase() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        CardInstance trap = d.setCard("Slip Summon", 0), mine = d.hand(B, 0), big = d.hand("Summoned Skull", 0), theirs = d.hand(B, 1);
        normal(d, 1, theirs);
        d.activate(0, trap);
        d.passAll();
        if (d.decision() instanceof PendingDecision.SelectCards s) assertFalse(s.candidates().contains(big.uid));
        d.settle();
        assertEquals(DEF, now(d, mine).position());
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.HAND, zone(d, mine));
    }

    @Test
    void appointerBanishesACardUntilTheOpponentsEndPhase() {
        RealDuel d = turn(3);
        emptyHand(d, 1);
        CardInstance trap = d.setCard("Appointer of the Red Lotus", 0), card = d.hand("Raigeki", 1);
        d.activate(0, trap);
        d.settle();
        assertEquals(6000, d.lp(0));
        assertEquals(ZoneType.BANISHED, zone(d, card));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.BANISHED, zone(d, card), "pas avant SA End Phase");
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.HAND, zone(d, card));
    }

    @Test
    void depthAmuletDiscardsToStopAttacksForThreeOpponentTurns() {
        RealDuel d = turn(2);
        CardInstance amulet = d.setCard("Depth Amulet", 0), skull = d.monster("Summoned Skull", 1);
        attack(d, skull, null);
        d.activate(0, amulet);
        d.untilOffered(0, amulet);
        d.activate(0, amulet);
        if (d.decision() instanceof PendingDecision.SelectCards s) d.ok(0, new Action.Select(s.candidates().subList(0, 1)));
        d.settle();
        assertEquals(8000, d.lp(0));
        d.advanceTo(6, Phase.MAIN1);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, amulet));
        d.advanceTo(7, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, amulet));
    }

    @Test
    void battleOfTheElementsKeepsOneAttributePerPlayer() {
        RealDuel d = turn(3);
        CardInstance trap = d.setCard("Battle of the Elements", 0);
        CardInstance earth = d.monster(B, 0), dark = d.monster("Summoned Skull", 0);
        CardInstance light = d.monster("Mystical Elf", 1), dark2 = d.monster("Sangan", 1);
        CardInstance hidden = d.monster(B, 1, DOWN);
        assertFalse(d.canUse(0, trap));
        d.e.state().moveCard(hidden, ZoneType.GRAVEYARD, 1, -1);
        d.activate(0, trap);
        d.passAll();
        pick(d, dark);
        pick(d, light);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dark));
        assertEquals(ZoneType.GRAVEYARD, zone(d, earth));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, light));
        assertEquals(ZoneType.GRAVEYARD, zone(d, dark2));
    }

    @Test
    void battleTeleportationAttacksDirectlyThenChangesSides() {
        RealDuel d = turn(3);
        CardInstance trap = d.setCard("Battle Teleportation", 0), psy = d.monster("Krebons", 0);
        d.monster("Summoned Skull", 1);
        d.activate(0, trap, psy);
        d.settle();
        attack(d, psy, null);
        d.settle();
        assertEquals(8000 - 1200, d.lp(1));
        d.advanceTo(3, Phase.MAIN2);
        assertEquals(1, now(d, psy).controller());
    }

    @Test
    void battleTeleportationNeedsExactlyOnePsychic() {
        RealDuel d = turn(3);
        CardInstance trap = d.setCard("Battle Teleportation", 0);
        d.monster("Krebons", 0);
        d.monster("Krebons", 0);
        assertFalse(d.canUse(0, trap));
    }

    @Test
    void damageTranslationHalvesAndCountsTheHits() {
        RealDuel d = turn(2);
        CardInstance trap = d.setCard("Damage Translation", 0);
        d.activate(1, d.hand("Hinotama", 1));
        d.settle();
        assertEquals(7500, d.lp(0));
        d.activate(1, d.hand("Hinotama", 1));
        d.untilOffered(0, trap);
        d.activate(0, trap);
        d.settle();
        assertEquals(7250, d.lp(0));
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(2, count(d, 0, "Ghost Token"), "les 2 dommages du tour");
        d.activate(0, d.hand("Hinotama", 0));
        d.settle();
        assertEquals(7500, d.lp(1), "pas les dommages de l'adversaire, ni le tour d'après");
    }

    @Test
    void fairyWindBlowsEveryFaceUpSpellTrapAndBurnsBoth() {
        RealDuel d = turn(3);
        CardInstance wind = d.setCard("Fairy Wind", 0);
        CardInstance mine = d.setCard("Spirit Barrier", 0), theirs = d.setCard("Spirit Barrier", 1), hidden = d.setCard("Jar of Greed", 1);
        assertFalse(d.canUse(0, wind), "rien face recto");
        mine.setFaceUp(true);
        theirs.setFaceUp(true);
        d.activate(0, wind);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
        assertEquals(ZoneType.GRAVEYARD, zone(d, theirs));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, hidden));
        assertEquals(7400, d.lp(0));
        assertEquals(7400, d.lp(1));
    }

    @Test
    void imperialCustomProtectsOtherContinuousTrapsOnly() {
        RealDuel d = turn(3);
        CardInstance custom = d.setCard("Imperial Custom", 0), second = d.setCard("Imperial Custom", 0);
        CardInstance barrier = d.setCard("Spirit Barrier", 1), normal = d.setCard("Jar of Greed", 1);
        barrier.setFaceUp(true);
        d.activate(0, custom);
        d.settle();
        assertFalse(d.canUse(0, second), "un seul");
        d.activate(0, d.hand("Harpie's Feather Duster", 0));
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, barrier));
        assertEquals(ZoneType.GRAVEYARD, zone(d, normal));
    }

    @Test
    void reinforceTruthRecruitsAndCostsTheBattlePhase() {
        RealDuel d = turn(3);
        CardInstance trap = d.setCard("Reinforce Truth", 0), kage = onDeck(d, "Kagemusha of the Blue Flame", 0);
        d.activate(0, trap);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, kage));
        d.ok(0, new Action.NextPhase());
        d.passAll();
        assertNotEquals(Phase.BATTLE, d.e.state().phase());
    }

    @Test
    void ritualBusterLocksTheOpponentsSpellsAndTraps() {
        RealDuel d = turn(2);
        emptyHand(d, 1);
        CardInstance buster = d.setCard("Ritual Buster", 0);
        CardInstance ritual = d.hand("Divine Grace - Northwemko", 1), spell = d.hand("Ritual of Grace", 1);
        d.monster("Summoned Skull", 1);
        d.monster(B, 1);
        CardInstance raigeki = d.hand("Raigeki", 1);
        d.monster(B, 0);
        d.activate(1, spell);
        ritualWith(d, d.e.state().player(1).monsters().toArray(CardInstance[]::new));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ritual));
        if (d.decision() instanceof PendingDecision.PlaceTrigger) d.settleOneForTest();
        d.untilOffered(0, buster);
        d.activate(0, buster);
        d.settle();
        assertFalse(d.canUse(1, raigeki));
        d.advanceTo(3, Phase.MAIN1);
        d.advanceTo(4, Phase.MAIN1);
        assertTrue(d.canUse(1, raigeki), "fini depuis votre Standby Phase");
    }

    @Test
    void limitImpulseSendsTwoCardsForTwoSoulTokens() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance trap = d.setCard("Limit Impulse", 0), a = d.hand(B, 0);
        assertFalse(d.canUse(0, trap));
        CardInstance b = d.hand(B, 0);
        d.activate(0, trap);
        pick(d, a, b);
        d.settle();
        assertEquals(2, count(d, 0, "Soul Token"));
        CardInstance token = d.onField(0, "Soul Token");
        assertTrue(d.e.cannotBeTributed(token, false));
        assertFalse(d.e.cannotBeTributed(token, true));
    }

    // ------------------------------------------------------------------ cas limites

    @Test
    void armityleRefusesPolymerization() {
        RealDuel d = turn(3);
        extra(d, "Armityle the Chaos Phantasm", 0);
        CardInstance poly = d.hand("Polymerization", 0);
        d.monster("Uria, Lord of Searing Flames", 0);
        d.monster("Hamon, Lord of Striking Thunder", 0);
        d.monster("Raviel, Lord of Phantasms", 0);
        assertFalse(d.canUse(0, poly));
    }

    @Test
    void tragoediaAndLevelEaterNeedAMatchingTarget() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance trag = d.monster("Tragoedia", 0), eater = d.grave("Level Eater", 0);
        d.hand("Kuriboh", 0);
        d.monster(B, 1);
        assertFalse(d.offer(0, trag, "take").isPresent());
        d.e.state().moveCard(trag, ZoneType.DECK, 0, -1);
        d.monster(B, 0);
        assertFalse(d.canUse(0, eater));
    }

    @Test
    void geminiCounterIgnoresTrapsAndDormantIsStillAGemini() {
        RealDuel d = turn(2);
        d.monster("Gemini Soldier", 0);
        CardInstance counter = d.setCard("Gemini Counter", 0), jar = d.setCard("Jar of Greed", 1);
        d.activate(1, jar);
        assertFalse(d.canUse(0, counter));
    }

    @Test
    void appointerAndDepthAmuletNeedTheirCost() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        CardInstance appointer = d.setCard("Appointer of the Red Lotus", 0), amulet = d.setCard("Depth Amulet", 0);
        for (int i = 0; i < 8; i++) { d.activate(1, d.hand("Ookazi", 1)); d.settle(); }
        CardInstance skull = d.monster("Summoned Skull", 1);
        attack(d, skull, null);
        assertFalse(d.canUse(0, appointer), "1600 LP, il en faut 2000");
        d.activate(0, amulet);
        d.settle();
        assertEquals(0, d.lp(0), "aucune carte à défausser : l'attaque passe");
    }

    @Test
    void trapsFizzleWhenTheirMonsterLeftFirst() {
        RealDuel d = turn(3);
        CardInstance teleport = d.setCard("Battle Teleportation", 0), psy = d.monster("Krebons", 0);
        d.activate(0, teleport, psy);
        d.e.state().moveCard(psy, ZoneType.GRAVEYARD, 0, -1);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, psy));
        assertEquals(ZoneType.GRAVEYARD, zone(d, teleport));
    }

    /** Bug trouvé par le fuzz en Équipe : un Piège-Monstre détruit au combat n'est plus un monstre au Cimetière. */
    @Test
    void truckroidIgnoresADestroyedTrapMonster() {
        RealDuel d = turn(2);
        CardInstance truck = d.monster("Truckroid", 0), apophis = d.setCard("Embodiment of Apophis", 1);
        d.activate(1, apophis);
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, d.hand("Axe of Despair", 0), truck);
        d.settle();
        attack(d, truck, now(d, apophis));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, apophis));
    }

    // ------------------------------------------------------------------ fuzz

    private static final String[] CARDS = {"Tragoedia", "Gemini Soldier", "Crusader of Endymion", "Card Blocker",
            "Divine Grace - Northwemko", "Ritual of Grace", "Arcana Knight Joker", "Armed Sea Hunter", "Gaia Plate the Earth Giant",
            "Clear Vice Dragon", "Oshaleon", "Djinn Presider of Rituals", "Skill Successor", "Level Eater", "Seal of Wickedness",
            "Enlightenment", "Gemini Booster", "Spider Egg", "Wolf in Sheep's Clothing", "Battle Teleportation", "Damage Translation",
            "Fairy Wind", "Regretful Rebirth", "Slip Summon", "Appointer of the Red Lotus", "Depth Amulet", "Battle of the Elements",
            "Ritual Buster", "Limit Impulse", "Gemini Counter", "Imperial Custom", "Reinforce Truth", "Sinister Serpent", "Krebons",
            "Kuriboh", "Kuriboh", "Haniwa", "Man-Eater Bug", "Turu-Purun", "Skilled Dark Magician", "Summoned Skull", "Raigeki",
            "Hinotama", "Spirit Barrier", "Infinity Dark"};

    private static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 40) ids.add(RealDuel.card(CARDS[rng.nextInt(CARDS.length)]).id());
        return new DuelDeck(ids, List.of(RealDuel.card("Armityle the Chaos Phantasm").id()));
    }

    @Test
    void fuzzLotH() { FocusFuzzTest.run(170, 910_001, AnprLotHTest::deck); }

    @Test
    void fuzzLotHTeams() { FocusFuzzTest.run(30, 920_001, AnprLotHTest::deck, true); }

    @Test
    void clearViceDragonControllerIgnoresClearWorld() {
        RealDuel d = turn(3);
        d.setCard("Clear World", 0).setFaceUp(true);
        d.monster("Clear Vice Dragon", 1);              // DARK/LIGHT... : joueur 1 n'est plus concerné
        d.monster("Mystical Elf", 1);                   // LIGHT : sans Vice, sa main serait révélée
        d.monster("Mystical Elf", 0);
        CardInstance mine = d.hand("Raigeki", 0), his = d.hand("Raigeki", 1);
        assertTrue(d.e.viewFor(0).cards().stream().noneMatch(c -> c.uid() == his.uid && !c.hidden()));
        assertTrue(d.e.viewFor(1).cards().stream().anyMatch(c -> c.uid() == mine.uid && !c.hidden()));
    }
}
