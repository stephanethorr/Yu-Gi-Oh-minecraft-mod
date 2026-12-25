package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Duel Terminal 5b, lot B : Gishki, Gusto, Steelswarm. */
class Dt05bBCardsTest {

    private static boolean inDeck(RealDuel d, int p, String name) {
        return d.e.state().player(p).deck().stream().anyMatch(c -> c.data.name().equals(name));
    }

    private static boolean inHand(RealDuel d, int p, String name) {
        return d.e.state().player(p).hand().stream().anyMatch(c -> c.data.name().equals(name));
    }

    private static void toEnd(RealDuel d) {
        for (int i = 0; i < 6 && d.decision() instanceof com.ygocraft.engine.decision.PendingDecision.OpenGameState; i++)
            d.ok(0, new Action.NextPhase());
    }

    // ------------------------------------------------------------------ Gishki

    @Test
    void abyssSearchesALowDefenseGishkiOtherThanItself() {
        RealDuel d = turn(1);
        CardInstance abyss = d.hand("Gishki Abyss", 0);
        CardInstance vanity = onDeck(d, "Gishki Vanity", 0);
        onDeck(d, "Gishki Ariel", 0);
        onDeck(d, "Gishki Abyss", 0);
        normal(d, 0, abyss);
        fire(d, abyss);
        d.passThenPick(vanity);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, vanity));
        assertFalse(inHand(d, 0, "Gishki Ariel"));
    }

    @Test
    void vanityStopsResponsesToAGishkiRitual() {
        RealDuel d = turn(3);
        CardInstance vanity = d.hand("Gishki Vanity", 0);
        d.activate(0, vanity, "veil");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, vanity));
        CardInstance mirror = d.hand("Gishki Aquamirror", 0), trap = d.setCard("Seven Tools of the Bandit", 1);
        CardInstance jammer = d.setCard("Magic Jammer", 1);
        d.hand("Evigishki Mind Augus", 0);
        d.monster("Gishki Ariel", 0);
        d.monster("Gishki Abyss", 0);
        d.activate(0, mirror);
        assertTrue(d.offer(1, jammer).isEmpty(), "pas de réponse à la Magie Rituelle Gishki");
        assertTrue(d.offer(1, trap).isEmpty());
    }

    @Test
    void withoutVanityTheRitualCanBeAnswered() {
        RealDuel d = turn(3);
        CardInstance mirror = d.hand("Gishki Aquamirror", 0), jammer = d.setCard("Magic Jammer", 1);
        d.hand("Evigishki Mind Augus", 0);
        d.monster("Gishki Ariel", 0);
        d.monster("Gishki Abyss", 0);
        d.activate(0, mirror);
        d.untilOffered(1, jammer);
    }

    @Test
    void markerRecoversARitualCard() {
        RealDuel d = turn(1);
        CardInstance marker = d.hand("Gishki Marker", 0), mirror = d.grave("Gishki Aquamirror", 0), ariel = d.grave("Gishki Ariel", 0);
        normal(d, 0, marker);
        d.toTrigger(marker);
        assertFalse(((com.ygocraft.engine.decision.PendingDecision.PlaceTrigger) d.decision()).trigger().targetCandidates().contains(ariel.uid));
        fire(d, marker, mirror);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, mirror));
    }

    @Test
    void chainRevealsARitualCardAndOrdersTheRest() {
        RealDuel d = turn(1);
        CardInstance chain = d.hand("Gishki Chain", 0);
        List<CardInstance> deck = d.e.state().player(0).deck();
        for (CardInstance c : List.copyOf(deck)) d.e.state().moveCard(c, ZoneType.BANISHED, 0, -1);
        CardInstance ariel = onDeck(d, "Gishki Ariel", 0), mirror = onDeck(d, "Gishki Aquamirror", 0), abyss = onDeck(d, "Gishki Abyss", 0);
        assertEquals(ariel.uid, d.e.state().player(0).deck().getFirst().uid);
        normal(d, 0, chain);
        fire(d, chain);
        pick(d, mirror);
        pick(d, abyss, ariel);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, mirror));
        assertEquals(List.of(abyss.uid, ariel.uid), d.e.state().player(0).deck().subList(0, 2).stream().map(c -> c.uid).toList());
    }

    @Test
    void arielFlipSearchesAGishki() {
        RealDuel d = turn(3);
        CardInstance ariel = d.monster("Gishki Ariel", 1, DOWN), abyss = onDeck(d, "Gishki Abyss", 1);
        attack(d, d.monster("Beaver Warrior", 0), ariel);
        fire(d, ariel);
        d.passThenPick(abyss);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, abyss));
    }

    @Test
    void shadowDiscardsForARitualSpellAndPaysAWholeWaterRitual() {
        RealDuel d = turn(1);
        CardInstance shadow = d.hand("Gishki Shadow", 0), mirror = onDeck(d, "Gishki Aquamirror", 0);
        d.activate(0, shadow, "seek");
        d.passThenPick(mirror);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, mirror));

        RealDuel d2 = turn(1);
        CardInstance augus = d2.hand("Evigishki Mind Augus", 0), whole = d2.monster("Gishki Shadow", 0);
        DcrBatchABisTest.ritual(d2, "Gishki Aquamirror", augus, whole);
    }

    @Test
    void mindAugusShufflesUpToFiveFromAnyGraveyard() {
        RealDuel d = turn(1);
        CardInstance augus = d.hand("Evigishki Mind Augus", 0), a = d.monster("Gishki Ariel", 0), b = d.monster("Gishki Abyss", 0);
        CardInstance mine = d.grave("Gishki Marker", 0), theirs = d.grave("Gene-Warped Warwolf", 1);
        d.activate(0, d.hand("Gishki Aquamirror", 0));
        d.passAll();
        pick(d, augus);
        pick(d, a, b);
        TdgsKit.option(d, 0);
        d.toTrigger(augus);
        fire(d, augus, mine, theirs);
        d.settle();
        assertTrue(inDeck(d, 0, "Gishki Marker"));
        assertTrue(inDeck(d, 1, "Gene-Warped Warwolf"));
    }

    @Test
    void soulOgreShufflesAFaceUpCardOncePerTurn() {
        RealDuel d = turn(1);
        CardInstance ogre = d.monster("Evigishki Soul Ogre", 0), wolf = d.monster("Gene-Warped Warwolf", 1), down = d.monster("Beaver Warrior", 1, DOWN);
        CardInstance abyss = d.hand("Gishki Abyss", 0);
        assertFalse(d.offer(0, ogre, "drown").orElseThrow().targetCandidates().contains(down.uid));
        d.activate(0, ogre, "drown", wolf);
        d.passThenPick(abyss);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, abyss));
        assertTrue(inDeck(d, 1, "Gene-Warped Warwolf"));
        d.hand("Gishki Ariel", 0);
        assertTrue(d.offer(0, ogre, "drown").isEmpty());
    }

    @Test
    void aquamirrorNeedsExactLevelsAndRecoversARitualMonsterFromGrave() {
        RealDuel d = turn(1);
        d.hand("Evigishki Mind Augus", 0);
        emptyHandKeepingRituals(d);
        CardInstance mirror = d.hand("Gishki Aquamirror", 0);
        d.monster("Gene-Warped Warwolf", 0);   // Niveau 4
        assertTrue(d.offer(0, mirror).isEmpty(), "4 ≠ 6");

        CardInstance grave = d.grave("Gishki Aquamirror", 0), augus = d.grave("Evigishki Soul Ogre", 0);
        d.activate(0, grave, "grave_mirror", augus);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, augus));
        assertTrue(inDeck(d, 0, "Gishki Aquamirror"));
    }

    private static void emptyHandKeepingRituals(RealDuel d) {
        for (CardInstance c : List.copyOf(d.e.state().player(0).hand()))
            if (c.data.name().equals("Beaver Warrior")) d.e.state().moveCard(c, ZoneType.DECK, 0, -1);
    }

    @Test
    void meditationRevealsARitualSpellAndRecoversTwo() {
        RealDuel d = turn(2);
        CardInstance meditation = d.setCard("Aquamirror Meditation", 0);
        CardInstance a = d.grave("Gishki Ariel", 0), b = d.grave("Gishki Abyss", 0);
        CardInstance mirror = d.hand("Gishki Aquamirror", 0);
        d.untilOffered(0, meditation);
        d.activate(0, meditation, a, b);
        d.passThenPick(mirror);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, a));
        assertEquals(ZoneType.HAND, zone(d, b));
    }

    // ------------------------------------------------------------------ Gusto

    @Test
    void gulldoRecruitsALevelTwoGusto() {
        RealDuel d = turn(2);
        CardInstance gulldo = d.monster("Gusto Gulldo", 0), egul = onDeck(d, "Gusto Egul", 0), windaar = onDeck(d, "Windaar, Sage of Gusto", 0);
        d.activate(1, d.hand("Raigeki", 1));
        d.passAll();
        fire(d, gulldo);
        pick(d, egul);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, egul));
        assertEquals(ZoneType.DECK, zone(d, windaar));
    }

    @Test
    void egulRecruitsANonTunerOnBattleDeath() {
        RealDuel d = turn(3);
        CardInstance egul = d.monster("Gusto Egul", 1), thunbolt = onDeck(d, "Gusto Thunbolt", 1), gulldo = onDeck(d, "Gusto Gulldo", 1);
        attack(d, d.monster("Beaver Warrior", 0), egul);
        fire(d, egul);
        assertFalse(d.decision().toString().isEmpty());
        pick(d, thunbolt);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, thunbolt));
        assertEquals(ZoneType.DECK, zone(d, gulldo));
    }

    @Test
    void windaRecruitsATunerOnlyWhenAttacked() {
        RealDuel d = turn(3);
        CardInstance winda = d.monster("Winda, Priestess of Gusto", 1), gulldo = onDeck(d, "Gusto Gulldo", 1);
        attack(d, d.monster("Beaver Warrior", 0), winda);
        fire(d, winda);
        pick(d, gulldo);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gulldo));

        RealDuel d2 = turn(3);
        CardInstance w2 = d2.monster("Winda, Priestess of Gusto", 0);
        onDeck(d2, "Gusto Gulldo", 0);
        attack(d2, w2, d2.monster("Gene-Warped Warwolf", 1));
        d2.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d2, w2));
        assertEquals(1, d2.e.state().player(0).monsters().size() + 1, "attaquante : rien");
    }

    @Test
    void thunboltRecruitsAtTheEndOfTheBattlePhase() {
        RealDuel d = turn(3);
        CardInstance bolt = d.monster("Gusto Thunbolt", 1), winda = onDeck(d, "Winda, Priestess of Gusto", 1);
        attack(d, d.monster("Gene-Warped Warwolf", 0), bolt);
        d.settle();
        d.ok(0, new Action.NextPhase());
        fire(d, bolt);
        pick(d, bolt);
        pick(d, winda);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, bolt));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, winda));
    }

    @Test
    void caamShufflesTwoGustosAndDraws() {
        RealDuel d = turn(1);
        CardInstance caam = d.monster("Caam, Serenity of Gusto", 0);
        d.grave("Gusto Egul", 0);
        assertTrue(d.offer(0, caam, "breeze").isEmpty(), "il en faut 2");
        d.grave("Gusto Gulldo", 0);
        int hand = d.handSize(0);
        d.activate(0, caam, "breeze");
        d.settle();
        assertEquals(hand + 1, d.handSize(0));
        assertEquals(0, d.graveSize(0));
    }

    @Test
    void windaarSpecialSummonsALowGustoInDefense() {
        RealDuel d = turn(3);
        CardInstance windaar = d.monster("Windaar, Sage of Gusto", 0), egul = d.grave("Gusto Egul", 0);
        attack(d, windaar, d.monster("Beaver Warrior", 1));
        d.toTrigger(windaar);
        fire(d, windaar, egul);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, egul));
        assertTrue(now(d, egul).position().isDefense());
    }

    @Test
    void daigustoGulldosDestroysAFaceUpMonster() {
        RealDuel d = turn(1);
        CardInstance gulldos = d.monster("Daigusto Gulldos", 0), wolf = d.monster("Gene-Warped Warwolf", 1);
        d.grave("Gusto Egul", 0);
        d.grave("Gusto Gulldo", 0);
        d.activate(0, gulldos, "gale", wolf);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, wolf));
        assertTrue(inDeck(d, 0, "Gusto Egul"));
    }

    @Test
    void daigustoEgulsDestroysASetCardAtTheEndPhase() {
        RealDuel d = turn(1);
        CardInstance eguls = d.monster("Daigusto Eguls", 0), set = d.setCard("Mirror Force", 1), banish = d.grave("Gusto Egul", 0);
        toEnd(d);
        fire(d, eguls, set);
        d.passThenPick(banish);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, set));
        assertEquals(ZoneType.BANISHED, zone(d, banish));
    }

    @Test
    void contactWithGustoShufflesTwoThenDestroys() {
        RealDuel d = turn(1);
        CardInstance a = d.grave("Gusto Egul", 0), b = d.grave("Gusto Gulldo", 0), wolf = d.monster("Gene-Warped Warwolf", 1);
        CardInstance contact = d.hand("Contact with Gusto", 0);
        d.activate(0, contact, a, b, wolf);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, wolf));
        assertTrue(inDeck(d, 0, "Gusto Egul") && inDeck(d, 0, "Gusto Gulldo"));
    }

    @Test
    void blessingsShufflesTwoAndSummonsTheThird() {
        RealDuel d = turn(2);
        CardInstance bless = d.setCard("Blessings for Gusto", 0);
        CardInstance a = d.grave("Gusto Egul", 0), b = d.grave("Gusto Gulldo", 0), c = d.grave("Gusto Thunbolt", 0);
        d.untilOffered(0, bless);
        d.activate(0, bless, a, b, c);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, c));
        assertTrue(inDeck(d, 0, "Gusto Egul") && inDeck(d, 0, "Gusto Gulldo"));
    }

    // ------------------------------------------------------------------ Steelswarm

    @Test
    void cellComesForFreeAndOnlyFeedsSteelswarms() {
        RealDuel d = turn(1);
        CardInstance cell = d.hand("Steelswarm Cell", 0);
        procedure(d, 0, cell);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, cell));
        CardInstance knight = d.hand("Summoned Skull", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(knight.uid, List.of(cell.uid))).accepted(), "pas Steelswarm");
        normal(d, 0, d.hand("Steelswarm Mantis", 0), cell);
    }

    @Test
    void cellCannotComeWithMonstersNorBeSynchroMaterial() {
        RealDuel d = turn(1);
        d.monster("Beaver Warrior", 0);
        assertFalse(tryProcedure(d, 0, d.hand("Steelswarm Cell", 0)));
        CardInstance cell = d.monster("Steelswarm Cell", 0), tuner = d.monster("Gusto Gulldo", 0);
        CardInstance synchro = extra(d, "Armory Arm", 0);
        assertThrows(AssertionError.class, () -> d.synchro(0, synchro, tuner, cell));
    }

    @Test
    void scoutReturnsFromGraveAtTheStartOfMainPhase() {
        RealDuel d = turn(1);
        CardInstance scout = d.grave("Steelswarm Scout", 0);
        d.activate(0, scout, "grave_scout");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, scout));
        d.grave("Steelswarm Scout", 0);
        assertFalse(tryProcedure(d, 0, d.hand("Cyber Dragon", 0)), "plus d'Invocation Spéciale ce tour");

        RealDuel d2 = turn(1);
        d2.setCard("Mirror Force", 0);
        assertTrue(d2.offer(0, d2.grave("Steelswarm Scout", 0), "grave_scout").isEmpty(), "une Magie/Piège contrôlée");
    }

    @Test
    void gatekeeperGrantsAnExtraNormalSummonAfterASteelswarmTribute() {
        RealDuel d = turn(1);
        d.monster("Steelswarm Gatekeeper", 0);
        CardInstance fodder = d.monster("Steelswarm Caller", 0), mantis = d.hand("Steelswarm Mantis", 0), beaver = d.hand("Beaver Warrior", 0);
        normal(d, 0, mantis, fodder);
        d.settle();
        normal(d, 0, beaver);
    }

    @Test
    void callerRecruitsWhenTributedForASteelswarm() {
        RealDuel d = turn(1);
        CardInstance caller = d.monster("Steelswarm Caller", 0), cell = onDeck(d, "Steelswarm Cell", 0);
        normal(d, 0, d.hand("Steelswarm Mantis", 0), caller);
        fire(d, caller);
        for (int i = 0; i < 10 && !(d.decision() instanceof com.ygocraft.engine.decision.PendingDecision.SelectCards); i++) d.settleOneForTest();
        pick(d, cell);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, cell));
    }

    @Test
    void mantisRevivesForLifePoints() {
        RealDuel d = turn(1);
        CardInstance cell = d.monster("Steelswarm Cell", 0), grave = d.grave("Steelswarm Caller", 0), mantis = d.hand("Steelswarm Mantis", 0);
        int lp = d.lp(0);
        normal(d, 0, mantis, cell);
        fire(d, mantis, grave);
        d.settle();
        assertEquals(lp - 1000, d.lp(0));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, grave));
    }

    @Test
    void mantisWithAForeignTributeDoesNothing() {
        RealDuel d = turn(1);
        CardInstance other = d.monster("Beaver Warrior", 0), mantis = d.hand("Steelswarm Mantis", 0);
        d.grave("Steelswarm Caller", 0);
        normal(d, 0, mantis, other);
        d.settle();
        assertEquals(1, d.e.state().player(0).monsters().size());
    }

    @Test
    void mothReturnsTwoCards() {
        RealDuel d = turn(1);
        CardInstance cell = d.monster("Steelswarm Cell", 0), wolf = d.monster("Gene-Warped Warwolf", 1), set = d.setCard("Mirror Force", 1);
        CardInstance moth = d.hand("Steelswarm Moth", 0);
        normal(d, 0, moth, cell);
        fire(d, moth, wolf, set);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, wolf));
        assertEquals(ZoneType.HAND, zone(d, set));
    }

    @Test
    void girastagNeedsOneSteelswarmTribute() {
        RealDuel d = turn(1);
        CardInstance cell = d.monster("Steelswarm Cell", 0), wolf = d.monster("Gene-Warped Warwolf", 1), girastag = d.hand("Steelswarm Girastag", 0);
        int lp = d.lp(0);
        normal(d, 0, girastag, cell);
        fire(d, girastag, wolf);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, wolf));
        assertEquals(lp + 1000, d.lp(0));
    }

    @Test
    void caucastagDestroysTheChosenKind() {
        for (int choice = 0; choice < 2; choice++) {
            RealDuel d = turn(1);
            CardInstance a = d.monster("Steelswarm Cell", 0), b = d.monster("Steelswarm Caller", 0);
            CardInstance wolf = d.monster("Gene-Warped Warwolf", 1), set = d.setCard("Mirror Force", 1);
            CardInstance beetle = d.hand("Steelswarm Caucastag", 0);
            normal(d, 0, beetle, a, b);
            fire(d, beetle);
            TdgsKit.option(d, choice);
            d.settle();
            assertEquals(ZoneType.MONSTER_ZONE, zone(d, beetle));
            assertEquals(choice == 0 ? ZoneType.GRAVEYARD : ZoneType.MONSTER_ZONE, zone(d, wolf));
            assertEquals(choice == 1 ? ZoneType.GRAVEYARD : ZoneType.SPELL_TRAP_ZONE, zone(d, set));
        }
    }

    @Test
    void firstStepAndInfestationWaveNeedATributeSummonedSteelswarm() {
        RealDuel d = turn(1);
        CardInstance cell = d.monster("Steelswarm Cell", 0), mantis = d.hand("Steelswarm Mantis", 0);
        CardInstance step = d.hand("First Step Towards Infestation", 0);
        assertTrue(d.offer(0, step).isEmpty());
        normal(d, 0, mantis, cell);
        d.settle();
        int hand = d.handSize(0);
        d.activate(0, step);
        d.passThenPick(mantis);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, mantis));
        assertEquals(hand + 1, d.handSize(0));
    }

    @Test
    void infestationWaveDestroys() {
        RealDuel d = turn(1);
        CardInstance cell = d.monster("Steelswarm Cell", 0), mantis = d.hand("Steelswarm Mantis", 0);
        CardInstance wave = d.setCard("Infestation Wave", 0), wolf = d.monster("Gene-Warped Warwolf", 1);
        normal(d, 0, mantis, cell);
        d.settle();
        d.untilOffered(0, wave);
        d.activate(0, wave, wolf);
        d.passThenPick(mantis);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, wolf));
        assertEquals(ZoneType.HAND, zone(d, mantis));
    }
}
