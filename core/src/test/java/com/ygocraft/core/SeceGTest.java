package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Secrets of Eternity, lot G : Performapal, Superheavy Samurai, Raidraptor, Gogogo / Dododo. */
class SeceGTest {
    /** Tours impairs : joueur 0 ; pairs : joueur 1. Mains vides. */
    private static RealDuel start(int t) {
        RealDuel d = turn(t);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    private static CardInstance scale(RealDuel d, int p, String name) { return NechDTest.scale(d, p, name); }

    private static int def(RealDuel d, CardInstance c) { return d.e.effectiveDef(now(d, c)); }

    private static int level(RealDuel d, CardInstance c) { return d.e.effectiveLevel(now(d, c)); }

    private static CardInstance top(RealDuel d, String name, int p) {
        CardInstance c = d.deck(name, p);
        d.e.state().reorderDeckTop(p, List.of(c));
        return c;
    }

    /** Fin de la Damage Step et de ses déclencheurs, optionnels refusés. */
    private static void finish(RealDuel d) { d.settle(); }

    private static boolean canAttack(RealDuel d, CardInstance a, CardInstance t) {
        return d.submit(d.e.state().turnPlayer(), new Action.DeclareAttack(a.uid, t == null ? Action.DeclareAttack.DIRECT : t.uid)).accepted();
    }

    // ------------------------------------------------------------------ Fire Mufflerlion

    @Test
    void mufflerlionLeavesThePendulumZoneWhenAPendulumMonsterFalls() {
        RealDuel d = start(4);
        CardInstance lion = scale(d, 0, "Performapal Fire Mufflerlion");
        CardInstance mole = d.monster("Performapal Cheermole", 0), foe = d.monster("Summoned Skull", 1);
        attack(d, foe, mole);
        fire(d, lion);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, lion));
        assertEquals(ZoneType.EXTRA_DECK, zone(d, mole));
    }

    @Test
    void mufflerlionScaleIgnoresNonPendulumAndEffectDestruction() {
        RealDuel d = start(4);
        CardInstance lion = scale(d, 0, "Performapal Fire Mufflerlion");
        CardInstance elf = d.monster("Gemini Elf", 0), foe = d.monster("Summoned Skull", 1);
        attack(d, foe, elf);
        d.passAll();
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger, "Gemini Elf n'est pas un Pendule");
        RealDuel e = start(4);
        CardInstance lion2 = scale(e, 0, "Performapal Fire Mufflerlion");
        e.monster("Performapal Cheermole", 0);
        e.activate(1, e.hand("Dark Hole", 1));
        e.passAll();
        assertFalse(e.decision() instanceof PendingDecision.PlaceTrigger, "détruit par un effet");
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(e, lion2));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, lion));
    }

    @Test
    void mufflerlionGivesThePendulumKiller200AtkAndASecondAttack() {
        RealDuel d = start(3);
        CardInstance lion = d.monster("Performapal Fire Mufflerlion", 0), corp = d.monster("Performapal Cheermole", 0);
        now(d, corp).addStatModifier(2000, 0);
        CardInstance a = d.monster("Gemini Elf", 1), b = d.monster("Gemini Elf", 1), c = d.monster("Gemini Elf", 1);
        attack(d, corp, a);
        fire(d, lion);
        finish(d);
        assertEquals(2800, d.atk(corp), "celui qui a détruit, pas Mufflerlion");
        assertEquals(800, d.atk(lion));
        attack(d, corp, b);
        d.passAll();
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger, "une fois par tour");
        finish(d);
        assertFalse(canAttack(d, corp, c), "2 attaques seulement");
        d.ok(0, new Action.NextPhase());
        finish(d);
        assertEquals(2600, d.atk(corp), "+200 jusqu'à la fin de la Battle Phase");
    }

    @Test
    void mufflerlionAlsoHelpsADefendingPendulumWithoutAnyAttack() {
        RealDuel d = start(4);
        CardInstance lion = d.monster("Performapal Fire Mufflerlion", 0), mole = d.monster("Performapal Cheermole", 0);
        now(d, mole).addStatModifier(2000, 0);
        CardInstance foe = d.monster("Gemini Elf", 1), foe2 = d.monster("Gemini Elf", 1);
        attack(d, foe, mole);
        fire(d, lion);
        finish(d);
        assertEquals(2800, d.atk(mole));
        assertTrue(canAttack(d, foe2, lion), "la Battle Phase adverse continue");
    }

    @Test
    void mufflerlionNotOfferedForANonPendulumKiller() {
        RealDuel d = start(3);
        d.monster("Performapal Fire Mufflerlion", 0);
        CardInstance skull = d.monster("Summoned Skull", 0), elf = d.monster("Gemini Elf", 1);
        attack(d, skull, elf);
        d.passAll();
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger);
    }

    // ------------------------------------------------------------------ Partnaga

    @Test
    void partnagaScaleCountsAllPerformapalCardsUntilEndOfTurn() {
        RealDuel d = start(3);
        CardInstance naga = scale(d, 0, "Performapal Partnaga"), elf = d.monster("Gemini Elf", 0), theirs = d.monster("Gemini Elf", 1);
        d.monster("Performapal Turn Toad", 0);
        d.monster("Performapal Turn Toad", 0, DOWN);
        d.monster("Performapal Turn Toad", 1);
        assertFalse(d.offer(0, naga).orElseThrow().targetCandidates().contains(theirs.uid));
        d.activate(0, naga, elf);
        finish(d);
        assertEquals(1900 + 600, d.atk(elf), "l'Échelle et le Toad face recto");
        assertFalse(d.canUse(0, naga));
        d.endTurn();
        assertEquals(1900, d.atk(elf));
    }

    @Test
    void partnagaSummonedBoostsForGoodAndStopsLevel5OrLower() {
        RealDuel d = start(3);
        scale(d, 0, "Performapal Turn Toad");
        CardInstance naga = d.hand("Performapal Partnaga", 0), fodder = d.monster("Beaver Warrior", 0);
        CardInstance big = d.monster("Summoned Skull", 0), small = d.monster("Gemini Elf", 0);
        CardInstance xyz = OrcsEKit.xyz(d, "Raidraptor - Rise Falcon", 0, 1);
        d.monster("Performapal Turn Toad", 0);
        normal(d, 0, naga, fodder);
        fire(d, naga, big);
        finish(d);
        assertEquals(2500 + 600, d.atk(big), "2 monstres, pas l'Échelle");
        d.toBattle(3);
        assertFalse(canAttack(d, small, null), "Niveau 4");
        assertTrue(canAttack(d, xyz, null), "un Xyz n'a pas de Niveau");
        finish(d);
        assertTrue(canAttack(d, big, null), "Niveau 6");
        finish(d);
        d.endTurn();
        assertEquals(3100, d.atk(big), "sans limite de durée");
        CardInstance theirs = d.monster("Gemini Elf", 1);
        d.toBattle(4);
        assertFalse(canAttack(d, theirs, naga), "l'adversaire aussi");
    }

    @Test
    void partnagaInThePendulumZoneDoesNotStopAttacks() {
        RealDuel d = start(3);
        scale(d, 0, "Performapal Partnaga");
        CardInstance elf = d.monster("Gemini Elf", 0);
        d.toBattle(3);
        assertTrue(canAttack(d, elf, null));
    }

    // ------------------------------------------------------------------ Friendonkey, Spikeagle, Stamp Turtle

    @Test
    void friendonkeyCallsFromHandOrGraveOnlyWhenNormalSummoned() {
        RealDuel d = start(3);
        CardInstance donkey = d.hand("Performapal Friendonkey", 0), snake = d.grave("Performapal Whip Snake", 0);
        CardInstance toad = d.hand("Performapal Turn Toad", 0), corp = d.hand("Performapal Kaleidoscorp", 0);
        normal(d, 0, donkey);
        fire(d, donkey);
        var q = untilQuestion(d);
        assertTrue(q.candidates().containsAll(List.of(snake.uid, toad.uid)));
        assertFalse(q.candidates().contains(corp.uid), "Niveau 6");
        pick(d, snake);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, snake));

        RealDuel e = start(3);
        CardInstance back = e.grave("Performapal Friendonkey", 0);
        e.hand("Performapal Turn Toad", 0);
        e.activate(0, e.hand("Monster Reborn", 0), back);
        e.passAll();
        if (e.decision() instanceof PendingDecision.SelectCards) option(e, 0);
        e.passAll();
        assertFalse(e.decision() instanceof PendingDecision.PlaceTrigger, "Invocation Spéciale");
    }

    @Test
    void spikeagleGivesPiercingThisTurnOnly() {
        RealDuel d = start(3);
        CardInstance eagle = d.monster("Performapal Spikeagle", 0), elf = d.monster("Gemini Elf", 0);
        CardInstance wall = d.monster("Kuriboh", 1, DEF);
        d.activate(0, eagle, elf);
        finish(d);
        assertFalse(d.canUse(0, eagle));
        int lp = d.lp(1);
        attack(d, elf, wall);
        finish(d);
        assertEquals(lp - 1700, d.lp(1), "1900 - 200");
        d.advanceTo(5, Phase.MAIN1);
        CardInstance wall2 = d.monster("Kuriboh", 1, DEF);
        lp = d.lp(1);
        attack(d, elf, wall2);
        finish(d);
        assertEquals(lp, d.lp(1), "ce tour seulement");
    }

    @Test
    void spikeagleUselessWithoutBattlePhase() {
        RealDuel d = start(1);
        CardInstance eagle = d.monster("Performapal Spikeagle", 0);
        assertFalse(d.canUse(0, eagle), "1er tour : pas de Battle Phase");
    }

    @Test
    void stampTurtleRaisesUpToTwoLevelsForGood() {
        RealDuel d = start(3);
        CardInstance turtle = d.monster("Performapal Stamp Turtle", 0), foe = d.monster("Gemini Elf", 1);
        CardInstance xyz = OrcsEKit.xyz(d, "Raidraptor - Rise Falcon", 0, 1), hidden = d.monster("Gemini Elf", 1, DOWN);
        var offer = d.offer(0, turtle).orElseThrow();
        assertEquals(2, offer.maxTargets());
        assertFalse(offer.targetCandidates().contains(xyz.uid), "pas de Niveau");
        assertFalse(offer.targetCandidates().contains(hidden.uid));
        d.activate(0, turtle, turtle, foe);
        finish(d);
        assertEquals(5, level(d, turtle));
        assertEquals(5, level(d, foe));
        assertFalse(d.canUse(0, turtle));
        d.endTurn();
        assertEquals(5, level(d, foe));
    }

    // ------------------------------------------------------------------ Trump Witch

    @Test
    void trumpWitchFusesWithMonstersOnTheFieldOnly() {
        RealDuel d = start(3);
        CardInstance witch = scale(d, 0, "Performapal Trump Witch"), dragon = extra(d, "Flame Swordsman", 0);
        CardInstance flame = d.monster("Flame Manipulator", 0), masaki = d.hand("Masaki the Legendary Swordsman", 0);
        assertFalse(d.canUse(0, witch), "Matériel en main");
        d.e.state().moveCard(masaki, ZoneType.MONSTER_ZONE, 0, 1);
        now(d, masaki).setPosition(ATK);
        d.activate(0, witch);
        pick(d, dragon);
        pick(d, flame, masaki);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dragon));
        assertEquals(ZoneType.GRAVEYARD, zone(d, flame));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, witch));
    }

    @Test
    void trumpWitchTributesItselfForPolymerization() {
        RealDuel d = start(3);
        CardInstance witch = d.monster("Performapal Trump Witch", 0);
        assertFalse(d.canUse(0, witch), "aucune Polymerization");
        CardInstance inGrave = d.grave("Polymerization", 0), inDeck = d.deck("Polymerization", 0);
        d.activate(0, witch, "trump_search");
        assertEquals(ZoneType.EXTRA_DECK, zone(d, witch), "Pendule Sacrifié : Extra Deck");
        var q = untilQuestion(d);
        assertTrue(q.candidates().contains(inDeck.uid));
        pick(d, inGrave);
        finish(d);
        assertEquals(ZoneType.HAND, zone(d, inGrave));
    }

    // ------------------------------------------------------------------ Flutist, Trumpeter

    @Test
    void flutistTributesItselfAndFillsItsOwnZone() {
        RealDuel d = start(3);
        CardInstance flute = d.monster("Superheavy Samurai Flutist", 0), benkei = d.hand("Superheavy Samurai Big Benkei", 0);
        CardInstance second = d.monster("Superheavy Samurai Flutist", 0);
        for (int i = 0; i < 3; i++) d.monster("Beaver Warrior", 0);
        d.hand("Superheavy Samurai Scales", 0);
        d.activate(0, flute);
        pick(d, benkei);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, benkei));
        assertFalse(d.canUse(0, second), "chaque effet une fois par tour");
    }

    @Test
    void flutistNegatesAndDestroysACardTargetingASamuraiFromTheGrave() {
        RealDuel d = start(4);
        CardInstance flute = d.grave("Superheavy Samurai Flutist", 0), benkei = d.monster("Superheavy Samurai Big Benkei", 0, DEF);
        CardInstance cane = d.hand("Book of Moon", 1);
        d.activate(1, cane, benkei);
        d.windowFor(0);
        d.activate(0, flute);
        assertEquals(ZoneType.BANISHED, zone(d, flute), "coût");
        finish(d);
        assertEquals(DEF, now(d, benkei).position(), "Book of Moon annulé");
        assertEquals(ZoneType.GRAVEYARD, zone(d, cane));
    }

    @Test
    void flutistDoesNotAnswerOtherTargetsNorUntargetedEffects() {
        RealDuel d = start(4);
        CardInstance flute = d.grave("Superheavy Samurai Flutist", 0);
        d.monster("Superheavy Samurai Big Benkei", 0, DEF);
        CardInstance mst = d.hand("Mystical Space Typhoon", 1), set = d.setCard("Mirror Force", 0);
        d.activate(1, mst, set);
        d.assertNeverOffered(0, flute);
        d.activate(1, d.hand("Dark Hole", 1));
        d.assertNeverOffered(0, flute);
    }

    @Test
    void trumpeterNeedsNoSpellTrapInGraveAndLocksOtherSpecialSummons() {
        RealDuel d = start(3);
        CardInstance trumpet = d.hand("Superheavy Samurai Trumpeter", 0), other = d.hand("Superheavy Samurai Trumpeter", 0);
        CardInstance spell = d.grave("Dark Hole", 0);
        assertFalse(tryProcedure(d, 0, trumpet));
        d.e.state().moveCard(spell, ZoneType.BANISHED, 0, -1);
        CardInstance reborn = d.hand("Monster Reborn", 0), elf = d.grave("Gemini Elf", 0), blue = d.grave("Superheavy Samurai Swordsman", 0);
        assertTrue(d.offer(0, reborn).orElseThrow().targetCandidates().contains(elf.uid));
        procedure(d, 0, trumpet);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, trumpet));
        var targets = d.offer(0, reborn).orElseThrow().targetCandidates();
        assertFalse(targets.contains(elf.uid), "seulement des Superheavy Samurai");
        assertTrue(targets.contains(blue.uid));
        procedure(d, 0, other);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, other));
        d.advanceTo(5, Phase.MAIN1);
        assertTrue(d.offer(0, reborn).orElseThrow().targetCandidates().contains(elf.uid), "ce tour seulement");
    }

    @Test
    void trumpeterNormalSummonedDoesNotLock() {
        RealDuel d = start(3);
        CardInstance trumpet = d.hand("Superheavy Samurai Trumpeter", 0), reborn = d.hand("Monster Reborn", 0), elf = d.grave("Gemini Elf", 0);
        normal(d, 0, trumpet);
        finish(d);
        assertTrue(d.offer(0, reborn).orElseThrow().targetCandidates().contains(elf.uid));
    }

    @Test
    void trumpeterReturnsWhenTributedForASamuraiOnly() {
        RealDuel d = start(3);
        CardInstance trumpet = d.monster("Superheavy Samurai Trumpeter", 0), filler = d.monster("Beaver Warrior", 0);
        normal(d, 0, d.hand("Superheavy Samurai Big Benkei", 0), trumpet, filler);
        fire(d, trumpet);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, trumpet));

        RealDuel e = start(3);
        CardInstance t2 = e.monster("Superheavy Samurai Trumpeter", 0);
        normal(e, 0, e.hand("Summoned Skull", 0), t2);
        e.passAll();
        assertFalse(e.decision() instanceof PendingDecision.PlaceTrigger, "Summoned Skull");

        RealDuel f = start(3);
        CardInstance t3 = f.monster("Superheavy Samurai Trumpeter", 0), b = f.monster("Beaver Warrior", 0);
        f.grave("Dark Hole", 0);
        normal(f, 0, f.hand("Superheavy Samurai Big Benkei", 0), t3, b);
        f.passAll();
        assertFalse(f.decision() instanceof PendingDecision.PlaceTrigger && ((PendingDecision.PlaceTrigger) f.decision()).trigger().uid() == t3.uid,
                "une Magie au Cimetière");
    }

    // ------------------------------------------------------------------ Soulpiercer, Soulbeads

    @Test
    void soulpiercerEquipsFromTheHandPiercesAndSearchesWhenSentFromTheField() {
        RealDuel d = start(3);
        CardInstance piercer = d.hand("Superheavy Samurai Soulpiercer", 0), brawler = d.monster("Superheavy Samurai Swordsman", 0);
        CardInstance wall = d.monster("Kuriboh", 1, DEF), found = d.deck("Superheavy Samurai Big Benkei", 0), same = d.deck("Superheavy Samurai Soulpiercer", 0);
        d.activate(0, piercer, "equip_hand", brawler);
        finish(d);
        assertEquals(brawler.uid, now(d, piercer).equippedToUid());
        int lp = d.lp(1);
        attack(d, brawler, wall);
        finish(d);
        assertEquals(lp - 800, d.lp(1), "1000 - 200");
        d.ok(0, new Action.NextPhase());
        finish(d);
        d.activate(0, d.hand("Mystical Space Typhoon", 0), piercer);
        fire(d, piercer);
        var q = untilQuestion(d);
        assertFalse(q.candidates().contains(same.uid));
        pick(d, found);
        finish(d);
        assertEquals(ZoneType.HAND, zone(d, found));
    }

    @Test
    void soulpiercerEquipsFromTheFieldButNotToItselfNorToOthers() {
        RealDuel d = start(3);
        CardInstance piercer = d.monster("Superheavy Samurai Soulpiercer", 0), elf = d.monster("Gemini Elf", 0);
        CardInstance theirs = d.monster("Superheavy Samurai Swordsman", 1);
        assertFalse(d.canUse(0, piercer));
        CardInstance mine = d.monster("Superheavy Samurai Swordsman", 0);
        var targets = d.offer(0, piercer).orElseThrow().targetCandidates();
        assertEquals(List.of(mine.uid), targets);
        assertFalse(targets.contains(elf.uid) || targets.contains(theirs.uid));
        d.activate(0, piercer, "equip_field", mine);
        finish(d);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, piercer));
    }

    @Test
    void soulpiercerGoesToTheGraveWhenItsTargetIsGone() {
        RealDuel d = start(3);
        CardInstance piercer = d.hand("Superheavy Samurai Soulpiercer", 0), mine = d.monster("Superheavy Samurai Swordsman", 0);
        CardInstance cage = d.setCard("Compulsory Evacuation Device", 1);
        d.deck("Superheavy Samurai Big Benkei", 0);
        d.activate(0, piercer, "equip_hand", mine);
        d.windowFor(1);
        d.activate(1, cage, mine);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, piercer));
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger, "envoyée de la main, pas du Terrain");
    }

    @Test
    void soulbeadsSaveTheWearerOncePerTurnFromEffectsNotFromBattle() {
        RealDuel d = start(3);
        CardInstance beads = d.hand("Superheavy Samurai Soulbeads", 0), beads2 = d.hand("Superheavy Samurai Soulbeads", 0);
        CardInstance mine = d.monster("Superheavy Samurai Swordsman", 0);
        d.activate(0, beads, "equip_hand", mine);
        finish(d);
        d.activate(0, beads2, "equip_hand", mine);
        finish(d);
        d.activate(0, d.hand("Dark Hole", 0));
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine), "1re fois");
        d.endTurn();
        d.activate(1, d.hand("Dark Hole", 1));
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine), "de nouveau au tour suivant");
        d.activate(1, d.hand("Dark Hole", 1));
        finish(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine), "« the first time » : la 2e copie a servi avec la 1re");

        RealDuel e = start(4);
        CardInstance worn = e.monster("Superheavy Samurai Swordsman", 0), b = e.hand("Superheavy Samurai Soulbeads", 0);
        e.advanceTo(5, Phase.MAIN1);
        e.activate(0, b, "equip_hand", worn);
        finish(e);
        e.endTurn();
        CardInstance skull = e.monster("Summoned Skull", 1);
        attack(e, skull, worn);
        finish(e);
        assertEquals(ZoneType.GRAVEYARD, zone(e, worn), "au combat, aucune protection");
    }

    @Test
    void soulbeadsReviveAFallenDefenderInAttack() {
        RealDuel d = start(4);
        CardInstance beads = d.hand("Superheavy Samurai Soulbeads", 0), wall = d.monster("Gemini Elf", 0, DEF);
        CardInstance skull = d.monster("Summoned Skull", 1);
        attack(d, skull, wall);
        fire(d, beads);
        assertEquals(ZoneType.GRAVEYARD, zone(d, beads), "coût");
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wall));
        assertEquals(ATK, now(d, wall).position());

        RealDuel e = start(4);
        e.hand("Superheavy Samurai Soulbeads", 0);
        CardInstance attackPos = e.monster("Gemini Elf", 0), foe = e.monster("Summoned Skull", 1);
        attack(e, foe, attackPos);
        e.passAll();
        assertFalse(e.decision() instanceof PendingDecision.PlaceTrigger, "il était en Attaque");
    }

    // ------------------------------------------------------------------ Susanowo

    @Test
    void susanowoIsSynchroSummonedWithAMachineTunerAndSamurai() {
        RealDuel d = start(3);
        CardInstance boss = extra(d, "Superheavy Samurai Warlord Susanowo", 0);
        CardInstance tuner = d.monster("Superheavy Samurai Trumpeter", 0), benkei = d.monster("Superheavy Samurai Big Benkei", 0);
        d.synchro(0, boss, tuner, benkei);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, boss));

        RealDuel e = start(3);
        CardInstance boss2 = extra(e, "Superheavy Samurai Warlord Susanowo", 0);
        CardInstance t2 = e.monster("Superheavy Samurai Trumpeter", 0), other = e.monster("Blue-Eyes White Dragon", 0);
        assertFalse(e.submit(0, SynchroTest.summonOf(boss2, t2, other)).accepted(), "non-Syntoniseur hors Superheavy Samurai");
    }

    @Test
    void susanowoAttacksInDefenseWithItsDef() {
        RealDuel d = start(3);
        CardInstance boss = d.summonedMonster("Superheavy Samurai Warlord Susanowo", 0);
        now(d, boss).setPosition(DEF);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        int lp = d.lp(1);
        attack(d, boss, foe);
        finish(d);
        assertEquals(lp - 800, d.lp(1), "3800 - 3000");
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(3800, def(d, boss));
    }

    @Test
    void susanowoSetsAnOpponentSpellThatIsBanishedWhenItLeaves() {
        RealDuel d = start(3);
        CardInstance boss = d.summonedMonster("Superheavy Samurai Warlord Susanowo", 0);
        CardInstance hole = d.grave("Dark Hole", 1), dead = d.grave("Gemini Elf", 1);
        assertEquals(List.of(hole.uid), d.offer(0, boss).orElseThrow().targetCandidates());
        d.activate(0, boss, hole);
        finish(d);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, hole));
        assertEquals(0, now(d, hole).controller());
        assertFalse(now(d, hole).isFaceUp());
        assertFalse(d.canUse(0, boss), "une fois par tour");
        d.monster("Beaver Warrior", 1);
        d.activate(0, hole);
        finish(d);
        assertEquals(ZoneType.BANISHED, zone(d, hole));
        assertEquals(1, now(d, hole).owner);
        assertNotNull(dead);
    }

    @Test
    void susanowoWorksOnTheOpponentTurnButNotWithASpellInMyGrave() {
        RealDuel d = start(4);
        CardInstance boss = d.summonedMonster("Superheavy Samurai Warlord Susanowo", 0), force = d.grave("Mirror Force", 1);
        d.activate(1, d.hand("Pot of Greed", 1));
        d.windowFor(0);
        d.activate(0, boss, force);
        finish(d);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, force));
        RealDuel e = start(3);
        CardInstance boss2 = e.summonedMonster("Superheavy Samurai Warlord Susanowo", 0);
        e.grave("Mirror Force", 1);
        e.grave("Dark Hole", 0);
        assertFalse(e.canUse(0, boss2));
    }

    // ------------------------------------------------------------------ Raidraptor

    @Test
    void laniusCallsARaidraptorOnlyTheTurnItIsSummoned() {
        RealDuel d = start(3);
        CardInstance lanius = d.hand("Raidraptor - Vanishing Lanius", 0), second = d.hand("Raidraptor - Vanishing Lanius", 0);
        normal(d, 0, lanius);
        finish(d);
        d.activate(0, lanius);
        pick(d, second);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, second));
        CardInstance third = d.hand("Raidraptor - Vanishing Lanius", 0);
        assertFalse(d.canUse(0, lanius), "une fois par tour");
        assertTrue(d.canUse(0, second), "Invoquée Spécialement ce tour");
        d.advanceTo(5, Phase.MAIN1);
        assertFalse(d.canUse(0, second), "pas Invoquée ce tour");
        assertEquals(ZoneType.HAND, zone(d, third));
    }

    @Test
    void riseFalconNeedsThreeWingedBeasts() {
        RealDuel d = start(3);
        CardInstance falcon = extra(d, "Raidraptor - Rise Falcon", 0);
        CardInstance a = d.monster("Raidraptor - Vanishing Lanius", 0), b = d.monster("Raidraptor - Vanishing Lanius", 0);
        CardInstance c = d.monster("Raidraptor - Vanishing Lanius", 0), elf = d.monster("Gemini Elf", 0);
        assertFalse(tryProcedure(d, 0, falcon, a, b, elf));
        assertFalse(tryProcedure(d, 0, falcon, a, b));
        OrcsEKit.summonXyz(d, 0, falcon, a, b, c);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, falcon));
        assertEquals(3, OrcsEKit.units(d, falcon));
    }

    @Test
    void riseFalconGainsAtkAndSweepsSpecialSummonedMonsters() {
        RealDuel d = start(4);
        CardInstance skull = d.grave("Summoned Skull", 1), elf2 = d.grave("Gemini Elf", 1);
        for (CardInstance c : List.of(skull, elf2)) {
            d.activate(1, d.hand("Monster Reborn", 1), c);
            d.passAll();
            if (d.decision() instanceof PendingDecision.SelectCards) option(d, 0);
            finish(d);
        }
        CardInstance plain = d.monster("Kuriboh", 1);
        d.advanceTo(5, Phase.MAIN1);
        CardInstance falcon = OrcsEKit.xyz(d, "Raidraptor - Rise Falcon", 0, 2);
        var offer = d.offer(0, falcon).orElseThrow();
        assertFalse(offer.targetCandidates().contains(plain.uid), "pas Invoquée Spécialement");
        d.activate(0, falcon, skull);
        if (d.decision() instanceof PendingDecision.SelectCards s) d.ok(0, new Action.Select(s.candidates().subList(0, 1)));
        finish(d);
        assertEquals(2600, d.atk(falcon));
        assertEquals(1, OrcsEKit.units(d, falcon));
        assertFalse(d.canUse(0, falcon));
        attack(d, falcon, skull);
        finish(d);
        attack(d, falcon, elf2);
        finish(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, elf2));
        assertFalse(canAttack(d, falcon, plain), "monstre non Invoqué Spécialement après une 1re attaque");
        d.endTurn();
        assertEquals(2600, d.atk(falcon), "durable");
    }

    @Test
    void nestSearchesFromDeckOrGraveOncePerTurnWithTwoRaidraptors() {
        RealDuel d = start(3);
        CardInstance nest = d.hand("Raidraptor - Nest", 0), nest2 = d.hand("Raidraptor - Nest", 0);
        CardInstance inDeck = d.deck("Raidraptor - Vanishing Lanius", 0), inGrave = d.grave("Raidraptor - Vanishing Lanius", 0);
        CardInstance spell = d.deck("Raidraptor - Readiness", 0);
        d.monster("Raidraptor - Vanishing Lanius", 0);
        d.activate(0, nest);
        finish(d);
        assertFalse(d.canUse(0, nest), "un seul Raidraptor");
        d.monster("Raidraptor - Vanishing Lanius", 0);
        d.activate(0, nest, "nest_search");
        var q = untilQuestion(d);
        assertTrue(q.candidates().containsAll(List.of(inDeck.uid, inGrave.uid)));
        assertFalse(q.candidates().contains(spell.uid), "monstre seulement");
        pick(d, inGrave);
        finish(d);
        assertEquals(ZoneType.HAND, zone(d, inGrave));
        d.activate(0, nest2);
        finish(d);
        assertFalse(d.canUse(0, nest2), "une fois par tour pour toutes les copies");
    }

    @Test
    void readinessProtectsRaidraptorsFromBattleThisTurn() {
        RealDuel d = start(4);
        CardInstance trap = d.setCard("Raidraptor - Readiness", 0), lanius = d.monster("Raidraptor - Vanishing Lanius", 0);
        CardInstance elf = d.monster("Kuriboh", 0), skull = d.monster("Summoned Skull", 1), skull2 = d.monster("Summoned Skull", 1);
        d.untilOffered(0, trap);
        d.activate(0, trap);
        finish(d);
        int lp = d.lp(0);
        attack(d, skull, lanius);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, lanius));
        assertEquals(lp - 1200, d.lp(0), "les dommages passent");
        attack(d, skull2, elf);
        finish(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, elf));
    }

    @Test
    void readinessInTheGraveStopsAllDamageThisTurn() {
        RealDuel d = start(4);
        CardInstance trap = d.grave("Raidraptor - Readiness", 0), skull = d.monster("Summoned Skull", 1);
        CardInstance bird = d.deck("Raidraptor - Vanishing Lanius", 0);
        d.activate(1, d.hand("Ookazi", 1));
        d.windowFor(0);
        assertFalse(d.canUse(0, trap), "aucun Raidraptor au Cimetière");
        d.e.state().moveCard(bird, ZoneType.GRAVEYARD, 0, -1);
        d.activate(0, trap);
        assertEquals(ZoneType.BANISHED, zone(d, trap));
        int lp = d.lp(0);
        finish(d);
        assertEquals(lp, d.lp(0), "dommages d'effet");
        attack(d, skull, null);
        finish(d);
        assertEquals(lp, d.lp(0), "dommages de combat");
        d.advanceTo(6, Phase.MAIN1);
        attack(d, skull, null);
        finish(d);
        assertEquals(lp - 2500, d.lp(0));
    }

    // ------------------------------------------------------------------ Illusion Balloons

    @Test
    void balloonsExcavateFiveAfterADestruction() {
        RealDuel d = start(3);
        CardInstance balloons = d.hand("Illusion Balloons", 0);
        CardInstance corp = top(d, "Performapal Kaleidoscorp", 0);
        CardInstance deep = d.deck("Performapal Turn Toad", 0);
        assertFalse(d.canUse(0, balloons), "rien de détruit");
        d.monster("Gemini Elf", 0, DOWN);
        d.activate(0, d.hand("Dark Hole", 0));
        finish(d);
        int deck = d.e.state().player(0).deck().size();
        d.activate(0, balloons);
        var q = untilQuestion(d);
        assertEquals(List.of(corp.uid), q.candidates(), "seulement parmi les 5 excavées");
        assertEquals(0, q.min(), "facultatif");
        pick(d, corp);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, corp));
        assertEquals(deck - 1, d.e.state().player(0).deck().size());
        assertEquals(ZoneType.DECK, zone(d, deep));
    }

    @Test
    void balloonsMayBeDeclinedAndIgnoreTheOpponentsLosses() {
        RealDuel d = start(3);
        CardInstance balloons = d.hand("Illusion Balloons", 0);
        d.monster("Gemini Elf", 1);
        d.activate(0, d.hand("Dark Hole", 0));
        finish(d);
        assertFalse(d.canUse(0, balloons), "monstre de l'adversaire");
        CardInstance mole = d.monster("Performapal Cheermole", 0);
        top(d, "Performapal Turn Toad", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        finish(d);
        assertEquals(ZoneType.EXTRA_DECK, zone(d, mole), "un Pendule détruit compte aussi");
        d.activate(0, balloons);
        d.settle();
        assertTrue(d.e.state().player(0).monsters().isEmpty(), "refusé");
    }

    @Test
    void balloonsCountADestroyedTokenAndForgetItNextTurn() {
        RealDuel d = start(3);
        CardInstance balloons = d.setCard("Illusion Balloons", 0);
        d.activate(0, d.hand("Scapegoat", 0));
        finish(d);
        assertEquals(4, d.e.state().player(0).monsters().size());
        d.activate(0, d.hand("Dark Hole", 0));
        finish(d);
        assertTrue(d.canUse(0, balloons), "Jetons détruits");
        d.advanceTo(5, Phase.MAIN1);
        assertFalse(d.canUse(0, balloons), "ce tour seulement");
    }

    // ------------------------------------------------------------------ Performapal Call, Last Minute Cancel

    @Test
    void callNegatesADirectAttackAndAddsTwoWithinTheAtk() {
        RealDuel d = start(4);
        CardInstance call = d.setCard("Performapal Call", 0), skull = d.monster("Summoned Skull", 1);
        CardInstance snake = d.deck("Performapal Whip Snake", 0), skeeter = d.deck("Performapal Skeeter Skimmer", 0);
        CardInstance corp = d.deck("Performapal Kaleidoscorp", 0);
        int lp = d.lp(0);
        attack(d, skull, null);
        d.windowFor(0);
        d.activate(0, call, skull);
        var q = untilQuestion(d);
        assertTrue(q.candidates().containsAll(List.of(snake.uid, skeeter.uid, corp.uid)));
        pick(d, snake);
        q = untilQuestion(d);
        assertEquals(List.of(skeeter.uid), q.candidates(), "900 + 1600 = 2500 ; 900 + 2300 dépasse");
        pick(d, skeeter);
        finish(d);
        assertEquals(lp, d.lp(0));
        assertEquals(ZoneType.HAND, zone(d, snake));
        assertEquals(ZoneType.HAND, zone(d, skeeter));
        // plus d'Invocation de l'Extra Deck jusqu'à la fin de mon prochain tour
        d.advanceTo(5, Phase.MAIN1);
        CardInstance falcon = extra(d, "Raidraptor - Rise Falcon", 0);
        CardInstance a = d.monster("Raidraptor - Vanishing Lanius", 0), b = d.monster("Raidraptor - Vanishing Lanius", 0), c = d.monster("Raidraptor - Vanishing Lanius", 0);
        assertFalse(tryProcedure(d, 0, falcon, a, b, c));
        d.advanceTo(7, Phase.MAIN1);
        assertTrue(tryProcedure(d, 0, falcon, a, b, c));
    }

    @Test
    void callNeedsADirectAttackAndAFittingMonster() {
        RealDuel d = start(4);
        CardInstance call = d.setCard("Performapal Call", 0), skull = d.monster("Summoned Skull", 1), elf = d.monster("Gemini Elf", 0);
        d.deck("Performapal Whip Snake", 0);
        attack(d, skull, elf);
        d.assertNeverOffered(0, call);
        RealDuel e = start(4);
        CardInstance call2 = e.setCard("Performapal Call", 0), weak = e.monster("Kuriboh", 1);
        e.deck("Performapal Whip Snake", 0);
        attack(e, weak, null);
        e.assertNeverOffered(0, call2);
    }

    @Test
    void lastMinuteCancelTurnsToDefenseAndSavesPerformapalsToTheHand() {
        RealDuel d = start(4);
        CardInstance cancel = d.setCard("Last Minute Cancel", 0), snake = d.monster("Performapal Whip Snake", 0);
        CardInstance elf = d.monster("Gemini Elf", 0), mole = d.monster("Performapal Cheermole", 0), hidden = d.monster("Performapal Sword Fish", 0, DOWN);
        CardInstance skull = d.monster("Summoned Skull", 1);
        attack(d, skull, snake);
        d.windowFor(0);
        d.activate(0, cancel);
        finish(d);
        assertEquals(DEF, now(d, elf).position());
        assertEquals(ZoneType.HAND, zone(d, snake), "détruite au combat");
        d.ok(1, new Action.NextPhase());
        finish(d);
        d.activate(1, d.hand("Dark Hole", 1));
        finish(d);
        assertEquals(ZoneType.HAND, zone(d, mole), "Pendule compris (référence EDOPro)");
        assertEquals(ZoneType.GRAVEYARD, zone(d, elf));
        assertEquals(ZoneType.GRAVEYARD, zone(d, hidden), "face verso : non protégée");
    }

    @Test
    void lastMinuteCancelNeedsAnAttackPositionMonsterAndLastsThisTurn() {
        RealDuel d = start(4);
        CardInstance cancel = d.setCard("Last Minute Cancel", 0), snake = d.monster("Performapal Whip Snake", 0, DEF);
        CardInstance foe = d.monster("Kuriboh", 1);
        attack(d, foe, snake);
        d.assertNeverOffered(0, cancel);

        RealDuel e = start(4);
        CardInstance cancel2 = e.setCard("Last Minute Cancel", 0), snake2 = e.monster("Performapal Whip Snake", 0);
        CardInstance weak = e.monster("Kuriboh", 1);
        attack(e, weak, snake2);
        e.windowFor(0);
        e.activate(0, cancel2);
        finish(e);
        e.endTurn();
        e.activate(0, e.hand("Dark Hole", 0));
        finish(e);
        assertEquals(ZoneType.GRAVEYARD, zone(e, snake2), "fini au tour suivant");
    }

    // ------------------------------------------------------------------ Gogogo, Dododo

    private static CardInstance golden(RealDuel d) {
        CardInstance golem = d.hand("Gogogo Golem - Golden Form", 0), food = d.monster("Gogogo Golem", 0);
        assertFalse(tryNormal(d, 0, golem));
        procedure(d, 0, golem, food);
        finish(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, food));
        return golem;
    }

    @Test
    void goldenGolemDoublesTheTributeAndHalvesDamage() {
        RealDuel d = start(3);
        CardInstance golem = golden(d), foe = d.monster("Gemini Elf", 1);
        assertEquals(3600, d.atk(golem));
        int lp = d.lp(1);
        attack(d, golem, foe);
        finish(d);
        assertEquals(lp - 850, d.lp(1), "(3600 - 1900) / 2");
    }

    @Test
    void goldenGolemCannotComeBackAndNeedsAGogogo() {
        RealDuel d = start(3);
        CardInstance golem = d.hand("Gogogo Golem - Golden Form", 0), elf = d.monster("Gemini Elf", 0);
        assertFalse(tryProcedure(d, 0, golem, elf));
        CardInstance dead = d.grave("Gogogo Golem - Golden Form", 0);
        d.grave("Kuriboh", 0);
        assertFalse(d.offer(0, d.hand("Monster Reborn", 0)).orElseThrow().targetCandidates().contains(dead.uid));
    }

    @Test
    void goldenGolemNegatesTheFirstOpponentMonsterEffectByItself() {
        RealDuel d = start(3);
        CardInstance golem = golden(d);
        d.endTurn();
        CardInstance turtle = d.monster("Performapal Stamp Turtle", 1), turtle2 = d.monster("Performapal Stamp Turtle", 1);
        d.activate(1, turtle, turtle);
        finish(d);
        assertEquals(4, level(d, turtle), "effet annulé, sans question");
        assertEquals(2100, d.atk(golem));
        d.activate(1, turtle2, turtle2);
        finish(d);
        assertEquals(5, level(d, turtle2), "une fois par tour");
        assertEquals(2100, d.atk(golem));
    }

    @Test
    void goldenGolemNeedsExactly1500AtkAndIgnoresMyOwnEffects() {
        RealDuel d = start(3);
        CardInstance golem = golden(d), mine = d.monster("Performapal Stamp Turtle", 0);
        d.activate(0, mine, mine);
        finish(d);
        assertEquals(5, level(d, mine));
        now(d, golem).addStatModifier(-2500, 0);
        d.endTurn();
        CardInstance turtle = d.monster("Performapal Stamp Turtle", 1);
        d.activate(1, turtle, turtle);
        finish(d);
        assertEquals(5, level(d, turtle), "1100 ATK : ne peut pas perdre exactement 1500");
        assertEquals(1100, d.atk(golem));
    }

    @Test
    void dododoWitchCallsInAttackOrFaceDown() {
        RealDuel d = start(3);
        CardInstance witch = d.hand("Dododo Witch", 0), other = d.hand("Dododo Witch", 0), sword = d.hand("Dododo Swordsman", 0);
        normal(d, 0, witch);
        fire(d, witch);
        var q = untilQuestion(d);
        assertFalse(q.candidates().contains(other.uid), "sauf Dododo Witch");
        pick(d, sword);
        option(d, 1);
        finish(d);
        assertEquals(DOWN, now(d, sword).position());

        RealDuel e = start(3);
        CardInstance w2 = e.hand("Dododo Witch", 0), s2 = e.hand("Dododo Swordsman", 0);
        normal(e, 0, w2);
        fire(e, w2);
        pick(e, s2);
        option(e, 0);
        finish(e);
        assertEquals(ATK, now(e, s2).position());
        assertEquals(0, e.atk(s2), "pas Invoqué par Flip");
    }

    @Test
    void dododoSwordsmanFlipSummonedGains3500AndDestroysTwo() {
        RealDuel d = start(3);
        CardInstance sword = d.monster("Dododo Swordsman", 0, DOWN), a = d.monster("Gemini Elf", 1), b = d.monster("Summoned Skull", 1);
        d.ok(0, new Action.FlipSummon(sword.uid));
        assertEquals(3500, d.atk(sword));
        fire(d, sword, a, b);
        finish(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        d.endTurn();
        d.activate(1, d.hand("Book of Moon", 1), sword);
        finish(d);
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(DOWN, now(d, sword).position());
        d.e.state().card(sword.uid).setPosition(BattlePosition.FACE_UP_ATTACK);
        assertEquals(0, d.atk(sword), "perdu une fois face verso");
    }

    @Test
    void dododoSwordsmanFlippedByAnAttackDestroysWithoutTheAtk() {
        RealDuel d = start(4);
        CardInstance sword = d.monster("Dododo Swordsman", 0, DOWN), foe = d.monster("Summoned Skull", 1), other = d.monster("Gemini Elf", 1);
        attack(d, foe, sword);
        fire(d, sword, foe, other);
        finish(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
        assertEquals(0, d.atk(sword));
    }

    @Test
    void mufflerlionCountsAnOpponentPendulumVictim() {
        RealDuel d = start(3);
        CardInstance lion = d.monster("Performapal Fire Mufflerlion", 0), victim = d.monster("Performapal Turn Toad", 1);
        attack(d, lion, victim);
        fire(d, lion);
        finish(d);
        assertEquals(1000, d.atk(lion), "la victime est partie dans l'Extra Deck");
    }

    @Test
    void ownGainsAreLostForGoodWhenEffectsAreNegated() {
        RealDuel d = start(3);
        CardInstance golem = golden(d), drain = d.setCard("Skill Drain", 0);
        now(d, golem).addStatModifier(500, 0);
        assertEquals(4100, d.atk(golem));
        d.activate(0, drain);
        finish(d);
        assertEquals(500, d.atk(golem), "seul le gain venu de sa propre carte est perdu");
        d.activate(0, d.hand("Mystical Space Typhoon", 0), drain);
        finish(d);
        assertEquals(500, d.atk(golem));
    }

    @Test
    void swordsmanFlippedUnderSkillDrainGainsNothing() {
        RealDuel d = start(3);
        CardInstance sword = d.monster("Dododo Swordsman", 0, DOWN), foe = d.monster("Gemini Elf", 1);
        field(d, "Skill Drain", 0);
        d.ok(0, new Action.FlipSummon(sword.uid));
        finish(d);
        assertEquals(0, d.atk(sword));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe));
    }

    // ------------------------------------------------------------------ réponses en chaîne

    @Test
    void falconNegatedAfterDetachingGainsNothing() {
        RealDuel d = start(4);
        CardInstance skull = d.grave("Summoned Skull", 1);
        d.activate(1, d.hand("Monster Reborn", 1), skull);
        d.passAll();
        if (d.decision() instanceof PendingDecision.SelectCards) option(d, 0);
        finish(d);
        CardInstance drain = d.setCard("Skill Drain", 1);
        d.advanceTo(5, Phase.MAIN1);
        CardInstance falcon = OrcsEKit.xyz(d, "Raidraptor - Rise Falcon", 0, 2);
        d.activate(0, falcon, skull);
        if (d.decision() instanceof PendingDecision.SelectCards s) d.ok(0, new Action.Select(s.candidates().subList(0, 1)));
        d.windowFor(1);
        d.activate(1, drain);
        finish(d);
        assertEquals(1, OrcsEKit.units(d, falcon), "Matériel détaché quand même");
        assertEquals(100, d.atk(falcon));
    }

    @Test
    void scaleAndNestDestroyedInResponseDoNothing() {
        RealDuel d = start(3);
        CardInstance naga = scale(d, 0, "Performapal Partnaga"), elf = d.monster("Gemini Elf", 0), mst = d.setCard("Mystical Space Typhoon", 1);
        d.activate(0, naga, elf);
        d.windowFor(1);
        d.activate(1, mst, naga);
        finish(d);
        assertEquals(1900, d.atk(elf));

        CardInstance nest = field(d, "Raidraptor - Nest", 0), found = d.deck("Raidraptor - Vanishing Lanius", 0);
        d.monster("Raidraptor - Vanishing Lanius", 0);
        d.monster("Raidraptor - Vanishing Lanius", 0);
        CardInstance mst2 = d.setCard("Mystical Space Typhoon", 1);
        d.activate(0, nest, "nest_search");
        d.windowFor(1);
        d.activate(1, mst2, nest);
        finish(d);
        assertEquals(ZoneType.DECK, zone(d, found));
    }

    @Test
    void goldenGolemIgnoresMonsterEffectsActivatedInTheGraveAndSpells() {
        RealDuel d = start(3);
        CardInstance golem = golden(d);
        d.endTurn();
        CardInstance flute = d.grave("Superheavy Samurai Flutist", 1), benkei = d.monster("Superheavy Samurai Big Benkei", 1);
        CardInstance book = d.setCard("Book of Moon", 0);
        d.activate(1, d.hand("Pot of Greed", 1));
        d.windowFor(0);
        d.activate(0, book, benkei);
        d.windowFor(1);
        d.activate(1, flute);
        finish(d);
        assertEquals(3600, d.atk(golem), "ni Magie, ni effet du Cimetière");
        assertTrue(now(d, benkei).isFaceUp(), "Flutist n'est pas annulé");
    }

    @Test
    void flutistDestroysAMonsterWhoseEffectTargets() {
        RealDuel d = start(3);
        CardInstance flute = d.grave("Superheavy Samurai Flutist", 1), benkei = d.monster("Superheavy Samurai Big Benkei", 1);
        CardInstance turtle = d.monster("Performapal Stamp Turtle", 0);
        d.activate(0, turtle, benkei);
        d.windowFor(1);
        d.activate(1, flute);
        finish(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, turtle));
        assertEquals(8, level(d, benkei));
    }

    @Test
    void susanowoMaySetAFieldSpellEvenWithAFullSpellTrapZone() {
        RealDuel d = start(3);
        CardInstance boss = d.summonedMonster("Superheavy Samurai Warlord Susanowo", 0);
        CardInstance umi = d.grave("Umi", 1), force = d.grave("Mirror Force", 1);
        for (int i = 0; i < 5; i++) d.setCard("Mirror Force", 0);
        assertEquals(List.of(umi.uid), d.offer(0, boss).orElseThrow().targetCandidates());
        d.activate(0, boss, umi);
        finish(d);
        assertEquals(ZoneType.FIELD_ZONE, zone(d, umi));
        assertEquals(ZoneType.GRAVEYARD, zone(d, force));
    }

    @Test
    void callStillLocksTheExtraDeckWhenTheAttackerLeft() {
        RealDuel d = start(4);
        CardInstance call = d.setCard("Performapal Call", 0), skull = d.monster("Summoned Skull", 1), snake = d.deck("Performapal Whip Snake", 0);
        CardInstance device = d.setCard("Compulsory Evacuation Device", 1);
        attack(d, skull, null);
        d.windowFor(0);
        d.activate(0, call, skull);
        d.windowFor(1);
        d.activate(1, device, skull);
        finish(d);
        assertEquals(ZoneType.DECK, zone(d, snake), "attaque non annulée : aucune recherche");
        d.advanceTo(5, Phase.MAIN1);
        CardInstance falcon = extra(d, "Raidraptor - Rise Falcon", 0);
        CardInstance a = d.monster("Raidraptor - Vanishing Lanius", 0), b = d.monster("Raidraptor - Vanishing Lanius", 0), c = d.monster("Raidraptor - Vanishing Lanius", 0);
        assertFalse(tryProcedure(d, 0, falcon, a, b, c));
    }
}
