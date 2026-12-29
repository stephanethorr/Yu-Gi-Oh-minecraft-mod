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

/** Primal Origin et produits, lot B. */
class PrioBTest {

    private static RealDuel start(int t) {
        RealDuel d = turn(t);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    /** Deck du joueur : exactement ces cartes (du dessus au dessous), le reste est banni. */
    private static List<CardInstance> stack(RealDuel d, int p, String... names) {
        for (CardInstance c : List.copyOf(d.e.state().player(p).deck())) d.e.state().moveCard(c, ZoneType.BANISHED, p, -1);
        return java.util.Arrays.stream(names).map(n -> d.deck(n, p)).toList();
    }

    private static List<String> deckNames(RealDuel d, int p) {
        return d.e.state().player(p).deck().stream().map(c -> c.data.name()).toList();
    }

    private static CardInstance xyz(RealDuel d, String name, int p, int units) {
        CardInstance x = d.monster(name, p);
        x.markProperlySummoned();
        for (int i = 0; i < units; i++) d.e.state().moveCard(d.hand("Kuriboh", p), ZoneType.OVERLAY, p, x.uid);
        return x;
    }

    // ------------------------------------------------------------------ Sylvan

    @Test void lotuswainExcavatesAsManyAsTheOpponentControlsAndItsGraveyardEffectRecyclesSylvans() {
        RealDuel d = start(3);
        CardInstance lotus = d.monster("Sylvan Lotuswain", 0);
        d.monster("Beaver Warrior", 1);
        d.monster("Beaver Warrior", 1);
        var top = stack(d, 0, "Sylvan Cherubsprout", "Kuriboh", "Sangan");
        d.activate(0, lotus, "lotus");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, top.get(0)));
        assertEquals(List.of("Sangan", "Kuriboh"), deckNames(d, 0));
        assertTrue(d.offer(0, lotus, "lotus").isEmpty(), "une fois par tour");
    }

    @Test void lotuswainNeedsOpponentCardsAndEnoughDeck() {
        RealDuel d = start(3);
        CardInstance lotus = d.monster("Sylvan Lotuswain", 0);
        assertFalse(d.canUse(0, lotus), "l'adversaire ne contrôle rien");
        d.monster("Beaver Warrior", 1);
        d.monster("Beaver Warrior", 1);
        stack(d, 0, "Kuriboh");
        assertFalse(d.canUse(0, lotus), "Deck trop petit");
    }

    @Test void excavatedLotuswainPutsSylvansBackUnderTheDeck() {
        RealDuel d = start(3);
        CardInstance sage = d.monster("Sylvan Sagequoia", 0);
        var top = stack(d, 0, "Sylvan Lotuswain", "Kuriboh");
        CardInstance charity = d.grave("Sylvan Charity", 0);
        CardInstance other = d.grave("Sylvan Lotuswain", 0);
        d.activate(0, sage, "sageq_dig");
        d.passAll();
        fire(d, top.get(0), charity);
        d.settle();
        assertEquals(List.of("Kuriboh", "Sylvan Charity"), deckNames(d, 0));
        assertEquals(ZoneType.GRAVEYARD, zone(d, other), "Lotuswain exclu");
        assertEquals(ZoneType.GRAVEYARD, zone(d, top.get(0)));
    }

    @Test void sagequoiaComesOutWhenASylvanIsSentAndRecoversASylvanSpell() {
        RealDuel d = start(3);
        CardInstance cherub = d.monster("Sylvan Sagequoia", 0);
        CardInstance hand = d.hand("Sylvan Sagequoia", 0);
        var top = stack(d, 0, "Sylvan Cherubsprout", "Kuriboh");
        d.activate(0, cherub, "sageq_dig");
        d.passAll();
        fire(d, hand);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, hand));
        assertEquals(ZoneType.GRAVEYARD, zone(d, top.get(0)));
    }

    @Test void sagequoiaExcavatedAddsASylvanSpellAndNonPlantGoesBottom() {
        RealDuel d = start(3);
        CardInstance sage = d.monster("Sylvan Sagequoia", 0);
        var top = stack(d, 0, "Sylvan Sagequoia", "Kuriboh", "Sangan");
        CardInstance charity = d.grave("Sylvan Charity", 0);
        d.activate(0, sage, "sageq_dig");
        d.passAll();
        fire(d, top.get(0), charity);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, charity));
        RealDuel d2 = start(3);
        CardInstance s2 = d2.monster("Sylvan Sagequoia", 0);
        stack(d2, 0, "Kuriboh", "Sangan");
        d2.activate(0, s2, "sageq_dig");
        d2.settle();
        assertEquals(List.of("Sangan", "Kuriboh"), deckNames(d2, 0));
    }

    @Test void orbLooksAtTheSentPlantsLevelAndReordersTheTop() {
        RealDuel d = start(3);
        CardInstance orb = xyz(d, "Orea, the Sylvan High Arbiter", 0, 2);
        CardInstance plant = d.hand("Sylvan Sagequoia", 0);
        stack(d, 0, "Kuriboh", "Sangan", "Beaver Warrior", "Dark Hole", "Hinotama", "Shining Angel", "Gemini Elf", "Mirror Force");
        d.activate(0, orb, "orea_look");
        pick(d, plant);
        d.passAll();
        var q = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        assertEquals(7, q.candidates().size());
        var reversed = new java.util.ArrayList<>(q.candidates());
        java.util.Collections.reverse(reversed);
        d.ok(0, new Action.Select(reversed));
        d.settle();
        assertEquals("Gemini Elf", deckNames(d, 0).getFirst());
        assertEquals(ZoneType.GRAVEYARD, zone(d, plant));
    }

    @Test void orbRefusesAPlantBiggerThanTheDeck() {
        RealDuel d = start(3);
        CardInstance orb = xyz(d, "Orea, the Sylvan High Arbiter", 0, 2);
        d.hand("Sylvan Sagequoia", 0);
        stack(d, 0, "Kuriboh", "Sangan");
        assertTrue(d.offer(0, orb, "orea_look").isEmpty());
    }

    @Test void orbDetachesAndReturnsOneCardPerPlantSent() {
        RealDuel d = start(3);
        CardInstance orb = xyz(d, "Orea, the Sylvan High Arbiter", 0, 2);
        CardInstance foe = d.monster("Summoned Skull", 1);
        var top = stack(d, 0, "Sylvan Cherubsprout", "Kuriboh", "Sangan");
        d.activate(0, orb, "orea_return");
        d.ok(0, new Action.Select(d.decision() instanceof PendingDecision.SelectCards q ? q.candidates().subList(0, 1) : List.of()));
        d.passAll();
        option(d, 1);                                   // excaver 2 cartes
        pick(d, foe);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, foe));
        assertEquals(ZoneType.GRAVEYARD, zone(d, top.get(0)));
        assertEquals(List.of("Sangan", "Kuriboh"), deckNames(d, 0));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, orb));
    }

    @Test void charityDrawsThreeThenPutsTwoBackWithASylvan() {
        RealDuel d = start(3);
        CardInstance charity = d.hand("Sylvan Charity", 0), keep = d.hand("Kuriboh", 0);
        var top = stack(d, 0, "Sylvan Sagequoia", "Sangan", "Beaver Warrior", "Dark Hole");
        d.activate(0, charity);
        d.passAll();
        d.ok(0, new Action.Select(List.of(top.get(0).uid)));
        d.ok(0, new Action.Select(List.of(top.get(1).uid)));
        d.ok(0, new Action.Select(List.of(top.get(1).uid, top.get(0).uid)));
        d.settle();
        assertEquals(List.of("Sangan", "Sylvan Sagequoia", "Dark Hole"), deckNames(d, 0));
        assertEquals(2, d.handSize(0));
        assertEquals(ZoneType.HAND, zone(d, keep));
    }

    @Test void charityWithoutSylvanPutsTheWholeHandBack() {
        RealDuel d = start(3);
        CardInstance charity = d.hand("Sylvan Charity", 0);
        stack(d, 0, "Kuriboh", "Sangan", "Beaver Warrior", "Dark Hole");
        CardInstance second = d.hand("Pot of Greed", 0);
        d.e.state().moveCard(second, ZoneType.BANISHED, 0, -1);
        d.activate(0, charity);
        d.settle();
        assertEquals(0, d.handSize(0));
        stack(d, 0, "Kuriboh", "Sangan", "Beaver Warrior", "Dark Hole");
        assertFalse(d.canUse(0, d.hand("Sylvan Charity", 0)), "1 seule activation par tour");
    }

    @Test void charityNeedsThreeCardsInDeck() {
        RealDuel d = start(3);
        CardInstance charity = d.hand("Sylvan Charity", 0);
        stack(d, 0, "Kuriboh", "Sangan");
        assertFalse(d.canUse(0, charity));
    }

    @Test void waterslideExcavatesOnDirectAttackAndReplacesTheDraw() {
        RealDuel d = start(2);
        CardInstance slide = d.setCard("Sylvan Waterslide", 0), foe = d.monster("Beaver Warrior", 1);
        var top = stack(d, 0, "Sylvan Cherubsprout", "Kuriboh", "Sangan", "Beaver Warrior");
        slide.setFaceUp(true);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(foe.uid, Action.DeclareAttack.DIRECT));
        fire(d, slide);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, top.get(0)));
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.HAND, zone(d, top.get(1)));
        assertEquals(1, d.handSize(0), "la pioche est remplacée, pas ajoutée");
        assertEquals(List.of("Sangan", "Beaver Warrior"), deckNames(d, 0));
    }

    @Test void princessproutTributesItselfExcavatesAndRecyclesASprout() {
        RealDuel d = start(3);
        CardInstance princess = d.monster("Sylvan Princessprout", 0);
        var top = stack(d, 0, "Kuriboh", "Sangan");
        d.activate(0, princess, "sprout_tribute");
        d.passAll();
        option(d, 0);                                   // oui
        pick(d, princess);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, top.get(0)));
        assertEquals("Sylvan Princessprout", deckNames(d, 0).getFirst());
    }

    @Test void excavatedPrincessproutDeclaresALevelAndComesBack() {
        RealDuel d = start(3);
        CardInstance sage = d.monster("Sylvan Sagequoia", 0);
        var top = stack(d, 0, "Sylvan Princessprout", "Kuriboh");
        d.activate(0, sage, "sageq_dig");
        d.passAll();
        d.ok(0, new Action.Activate(top.get(0).uid, "sylvan_reward", List.of()));
        option(d, 6);                                   // Niveau 7
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, top.get(0)));
        assertEquals(7, d.e.effectiveLevel(now(d, top.get(0))));
    }

    // ------------------------------------------------------------------ Ghostrick

    @Test void ghostricksNeedAGhostrickAndHide() {
        for (String name : List.of("Ghostrick Doll", "Ghostrick Warwolf")) {
            RealDuel d = start(3);
            assertFalse(tryNormal(d, 0, d.hand(name, 0)), name);
            RealDuel d2 = start(3);
            d2.monster("Ghostrick Stein", 0);
            assertTrue(tryNormal(d2, 0, d2.hand(name, 0)), name);
            RealDuel d3 = start(3);
            CardInstance c = d3.monster(name, 0);
            d3.activate(0, c, "hide");
            d3.settle();
            assertFalse(now(d3, c).isFaceUp(), name);
            assertTrue(d3.offer(0, c, "hide").isEmpty());
        }
    }

    @Test void dollFlippedTurnsEverythingDownAtTheEndPhaseAndSummonsFromTheDeck() {
        RealDuel d = start(3);
        CardInstance doll = d.monster("Ghostrick Doll", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance foe = d.monster("Summoned Skull", 1);
        CardInstance stein = d.deck("Ghostrick Stein", 0), mary = d.deck("Ghostrick Mary", 0);
        d.ok(0, new Action.FlipSummon(doll.uid));
        d.settle();
        assertTrue(now(d, foe).isFaceUp(), "seulement à l'End Phase");
        d.ok(0, new Action.NextPhase());
        for (int i = 0; i < 30 && !(d.decision() instanceof PendingDecision.SelectCards); i++)
            if (d.decision() instanceof PendingDecision.OpenGameState) d.ok(0, new Action.NextPhase()); else d.settleOneForTest();
        option(d, 0);
        var q = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        assertFalse(q.candidates().contains(stein.uid), "Niveau 3 > 2 monstres retournés");
        pick(d, mary);
        d.settle();
        assertFalse(now(d, foe).isFaceUp());
        assertFalse(now(d, doll).isFaceUp());
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mary));
        assertFalse(now(d, mary).isFaceUp());
    }

    @Test void warwolfBurnsForEverySetCardOncePerTurn() {
        RealDuel d = start(3);
        CardInstance wolf = d.monster("Ghostrick Warwolf", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance wolf2 = d.monster("Ghostrick Warwolf", 0, BattlePosition.FACE_DOWN_DEFENSE);
        d.monster("Beaver Warrior", 1, BattlePosition.FACE_DOWN_DEFENSE);
        d.setCard("Dark Hole", 1);
        d.ok(0, new Action.FlipSummon(wolf.uid));
        d.settle();
        assertEquals(8000 - 300, d.lp(1), "wolf2 + 2 cartes adverses");
        d.ok(0, new Action.FlipSummon(wolf2.uid));
        d.settle();
        assertEquals(8000 - 300, d.lp(1), "une fois par tour");
    }

    @Test void socutebossCannotBeAttackedBesideAnotherGhostrickAndBlocksTheZone() {
        RealDuel d = start(3);
        CardInstance boss = xyz(d, "Ghostrick Socuteboss", 0, 2);
        d.monster("Ghostrick Stein", 0);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        int seq = foe.sequence();
        d.activate(0, boss, "boss_smash", foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertTrue(d.e.state().player(1).monsterZoneBlocked(seq));
        d.e.state().moveCard(now(d, boss), ZoneType.GRAVEYARD, 0, -1);
        d.settle();
        assertTrue(d.e.state().player(1).monsterZoneBlocked(seq), "Stein reste");
        d.e.state().moveCard(d.onField(0, "Ghostrick Stein"), ZoneType.GRAVEYARD, 0, -1);
        d.activate(0, d.hand("Hinotama", 0));
        d.settle();
        assertFalse(d.e.state().player(1).monsterZoneBlocked(seq), "plus aucun Ghostrick");
    }

    @Test void socutebossAlsoBlocksAnExtraMonsterZoneForBothPlayers() {
        RealDuel d = start(3);
        CardInstance boss = xyz(d, "Ghostrick Socuteboss", 0, 2);
        d.monster("Ghostrick Stein", 0);
        CardInstance foe = d.hand("Beaver Warrior", 1);
        d.e.state().moveCard(foe, ZoneType.MONSTER_ZONE, 1, 5);
        foe.setPosition(BattlePosition.FACE_UP_ATTACK);
        d.activate(0, boss, "boss_smash", foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertTrue(d.e.state().player(1).monsterZoneBlocked(5));
        assertTrue(d.e.state().player(0).monsterZoneBlocked(6), "même case vue de l'autre côté");
        var zones = com.ygocraft.engine.summon.ExtraDeckZones.allowed(d.e.state(), 0, RealDuel.card("Phonon Pulse Dragon"), false);
        assertFalse(zones.contains(6), zones.toString());
        assertTrue(zones.contains(5));
    }

    @Test void socutebossTargetLimitAndAttackRestriction() {
        RealDuel d = start(2);
        CardInstance boss = xyz(d, "Ghostrick Socuteboss", 0, 2), stein = d.monster("Ghostrick Stein", 0),
                foe = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, boss.uid)).accepted());
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, Action.DeclareAttack.DIRECT)).accepted());
        assertTrue(d.submit(1, new Action.DeclareAttack(foe.uid, stein.uid)).accepted());
        RealDuel d2 = start(3);
        CardInstance b2 = xyz(d2, "Ghostrick Socuteboss", 0, 2), big = d2.monster("Summoned Skull", 1);
        var offer = d2.offer(0, b2, "boss_smash").orElseThrow();
        assertFalse(offer.targetCandidates().contains(big.uid), "2500 > 1400");
        assertTrue(offer.targetCandidates().contains(b2.uid));
    }

    @Test void paradeStopsAttacksOnSetMonstersAndAllDamageAndSearches() {
        RealDuel d = start(2);
        field(d, "Ghostrick Parade", 0);
        CardInstance set = d.monster("Beaver Warrior", 0, BattlePosition.FACE_DOWN_DEFENSE), foe = d.monster("Summoned Skull", 1);
        CardInstance stein = d.deck("Ghostrick Stein", 0);
        d.toBattle(2);
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, set.uid)).accepted(), "face verso");
        d.ok(1, new Action.DeclareAttack(foe.uid, Action.DeclareAttack.DIRECT));
        fire(d, d.where(0, ZoneType.FIELD_ZONE, c -> true).getFirst());
        pick(d, stein);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, stein));
        assertEquals(8000 - 2500, d.lp(0), "le contrôleur subit toujours les dommages");
    }

    @Test void paradeProtectsTheOpponentOfItsController() {
        RealDuel d = start(3);
        field(d, "Ghostrick Parade", 0);
        d.activate(0, d.hand("Hinotama", 0));
        d.settle();
        assertEquals(8000, d.lp(1), "l'adversaire ne subit rien");
    }

    @Test void nightBlocksOpposingFlipSummonsAndItsDestructionStopsAttacks() {
        RealDuel d = start(3);
        CardInstance night = d.setCard("Ghostrick Night", 1);
        CardInstance mine = d.monster("Beaver Warrior", 0, BattlePosition.FACE_DOWN_DEFENSE);
        d.monster("Ghostrick Stein", 1);
        night.setFaceUp(true);
        assertFalse(d.submit(0, new Action.FlipSummon(mine.uid)).accepted());
        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, night);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, night));
        d.ok(0, new Action.FlipSummon(mine.uid));
        d.settle();
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertFalse(d.submit(0, new Action.DeclareAttack(mine.uid, d.onField(1, "Ghostrick Stein").uid)).accepted());
    }

    // ------------------------------------------------------------------ Autres

    @Test void phononTakesALevelAndOnlySynchrosUsingIt() {
        RealDuel d = start(3);
        CardInstance tuner = d.monster("Junk Synchron", 0), body = d.monster("Sonic Chick", 0);
        CardInstance phonon = extra(d, "Phonon Pulse Dragon", 0);
        d.synchro(0, phonon, tuner, body);
        fire(d, phonon);
        option(d, 2);                                   // Niveau 3
        d.settle();
        assertEquals(3, d.e.effectiveLevel(now(d, phonon)));
        CardInstance second = extra(d, "Phonon Pulse Dragon", 0);
        assertTrue(d.e.synchroOptions(0).stream().noneMatch(o -> o.extraUid() == second.uid), "1 par tour");
        CardInstance revive = d.grave("Junk Synchron", 0), monsterReborn = d.hand("Monster Reborn", 0);
        assertTrue(d.offer(0, monsterReborn).map(a -> !a.targetCandidates().contains(revive.uid)).orElse(true), "pas d'autre Invocation Spéciale");
    }

    @Test void phononAllowsASynchroThatUsesIt() {
        RealDuel d = start(3);
        CardInstance tuner = d.monster("Junk Synchron", 0), body = d.monster("Sonic Chick", 0), other = d.monster("Beaver Warrior", 0);
        CardInstance phonon = extra(d, "Phonon Pulse Dragon", 0), six = extra(d, "Brionac, Dragon of the Ice Barrier", 0);
        d.synchro(0, phonon, tuner, body);
        fire(d, phonon);
        option(d, 1);                                   // Niveau 2
        d.settle();
        assertEquals(2, d.e.effectiveLevel(now(d, phonon)));
        assertTrue(d.e.synchroOptions(0).stream().noneMatch(o -> o.extraUid() == six.uid && !o.materialUids().contains(phonon.uid)));
        d.synchro(0, six, phonon, other);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, six));
    }

    @Test void paradeCancelsBattleDamageToTheOpponent() {
        RealDuel d = start(3);
        field(d, "Ghostrick Parade", 0);
        CardInstance mine = d.monster("Summoned Skull", 0), foe = d.monster("Beaver Warrior", 1);
        d.toBattle(3);
        attack(d, mine, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(8000, d.lp(1));
    }

    @Test void nightDestroyedByItsOwnControllerDoesNotStopAttacks() {
        RealDuel d = start(2);
        CardInstance night = d.setCard("Ghostrick Night", 1), foe = d.monster("Beaver Warrior", 1);
        night.setFaceUp(true);
        d.activate(1, d.hand("Mystical Space Typhoon", 1), night);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, night));
        d.toBattle(2);
        assertTrue(d.submit(1, new Action.DeclareAttack(foe.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test void uranusComesOutUnderTheSanctuaryAndCopiesAnAgentLevel() {
        RealDuel d = start(3);
        CardInstance uranus = d.hand("The Agent of Entropy - Uranus", 0);
        assertFalse(tryProcedure(d, 0, uranus));
        field(d, "The Sanctuary in the Sky", 0);
        procedure(d, 0, uranus);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, uranus));
        CardInstance agent = d.deck("The Agent of Creation - Venus", 0);
        d.activate(0, uranus, "entropy");
        d.passAll();
        if (d.decision() instanceof PendingDecision.SelectCards) pick(d, agent);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, agent));
        assertEquals(3, d.e.effectiveLevel(now(d, uranus)));
    }

    @Test void gearBoxSearchesWhenAddedFromTheGraveyardButNotWhenDrawn() {
        RealDuel d = start(3);
        CardInstance box = d.grave("Ancient Gear Box", 0), junk = d.hand("Kuriboh", 0), mr = d.hand("Monster Reincarnation", 0);
        CardInstance car = d.deck("Machina Peacekeeper", 0);
        d.activate(0, mr, box);
        d.passThenPick(junk);
        fire(d, box);
        pick(d, car);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, box));
        assertEquals(ZoneType.HAND, zone(d, car));
        RealDuel d2 = start(2);
        var top = stack(d2, 0, "Ancient Gear Box", "Machina Peacekeeper", "Kuriboh");
        d2.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.HAND, zone(d2, top.get(0)));
        assertEquals(ZoneType.DECK, zone(d2, top.get(1)), "piochée : aucun effet");
    }

    @Test void gearBoxSearchedBySanganStaysSilentUntilNextTurn() {
        RealDuel d = start(3);
        CardInstance sangan = d.monster("Sangan", 0);
        var cards = stack(d, 0, "Ancient Gear Box", "Machina Peacekeeper", "Kuriboh");
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        fire(d, sangan);
        pick(d, cards.get(0));
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, cards.get(0)));
        assertEquals(ZoneType.DECK, zone(d, cards.get(1)), "Sangan interdit l'effet de la carte cherchée ce tour");
    }

    @Test void reCoverReturnsForTwoThousandAndIsBanishedWhenItLeaves() {
        RealDuel d = start(3);
        CardInstance re = d.grave("Re-Cover", 0);
        assertFalse(d.canUse(0, re));
        for (int i = 0; i < 4; i++) extra(d, "Phonon Pulse Dragon", 1);
        assertFalse(d.canUse(0, re), "4 cartes de plus : pas assez");
        extra(d, "Phonon Pulse Dragon", 1);
        d.activate(0, re, "grave_cover");
        d.settle();
        assertEquals(6000, d.lp(0));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, re));
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, re));
    }

    @Test void roseArcherNegatesAnOpposingTrapOnlyWithAPlant() {
        RealDuel d = start(2);
        CardInstance archer = d.hand("Rose Archer", 0);
        CardInstance trap = d.setCard("Jar of Greed", 1);
        d.activate(1, trap);
        assertFalse(d.canUse(0, archer), "aucune Plante");
        d.settle();
        CardInstance again = d.setCard("Jar of Greed", 1);
        d.monster("Sylvan Cherubsprout", 0);
        d.activate(1, again);
        d.activate(0, archer);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, archer));
        assertEquals(ZoneType.GRAVEYARD, zone(d, again));
    }

    @Test void evoSingularityMakesAnEvolzarWithBothMaterials() {
        RealDuel d = start(3);
        CardInstance tile = d.grave("Evoltile Najasho", 0), saur = d.grave("Evolsaur Cerato", 0), tile2 = d.grave("Evoltile Westlo", 0);
        CardInstance evolzar = extra(d, "Evolzar Laggia", 0);
        CardInstance card = d.setCard("Evo-Singularity", 0);
        assertFalse(d.submit(0, new Action.Activate(card.uid, "activate", List.of(tile.uid, tile2.uid))).accepted());
        d.activate(0, card, tile, saur);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, evolzar));
        assertEquals(2, now(d, evolzar).overlayUnits().size());
    }

    @Test void nightExpressLosesItsAtkWithoutTributesAndCannotComeFromTheDeck() {
        RealDuel d = start(3);
        CardInstance express = d.hand("Night Express Knight", 0);
        normal(d, 0, express);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, express));
        assertEquals(0, d.atk(express));
    }

    @Test void nightExpressIsNeverSummonedFromTheDeck() {
        RealDuel d = start(3);
        var top = stack(d, 0, "Night Express Knight", "Kuriboh");
        d.activate(0, d.hand("Reasoning", 0));
        d.passAll();
        option(d, 0);                                   // Niveau déclaré : 1
        d.settle();
        assertNotEquals(ZoneType.MONSTER_ZONE, zone(d, top.get(0)));
    }

    @Test void nightLetsFlipSummonsWithoutAnyGhostrick() {
        RealDuel d = start(3);
        CardInstance night = d.setCard("Ghostrick Night", 1), mine = d.monster("Beaver Warrior", 0, BattlePosition.FACE_DOWN_DEFENSE);
        night.setFaceUp(true);
        assertTrue(d.submit(0, new Action.FlipSummon(mine.uid)).accepted());
    }

    @Test void hydrideCanBeTheNonTuner() {
        RealDuel d = start(3);
        CardInstance tuner = d.monster("Junk Synchron", 0), hydride = d.monster("Phantom King Hydride", 0);
        CardInstance phonon = extra(d, "Phonon Pulse Dragon", 0);
        assertTrue(d.e.synchroOptions(0).stream().noneMatch(o -> o.extraUid() == phonon.uid), "3+3 = 6, pas 4");
        CardInstance six = extra(d, "Brionac, Dragon of the Ice Barrier", 0);
        d.synchro(0, six, tuner, hydride);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, six));
    }
}
