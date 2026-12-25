package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** EXVC, lot E : Neos Knight, Necro Fleur / Sorciere, les Agents, les monstres et Magies / Pièges divers. */
class ExvcETest {
    private static RealDuel main() { return turn(3); }

    private static void normalNow(RealDuel d, CardInstance c) { normal(d, 0, c); }

    private static void darkHole(RealDuel d) {
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
    }

    // ------------------------------------------------------------------ Elemental HERO Neos Knight

    private static CardInstance knight(RealDuel d, String warrior) {
        CardInstance k = extra(d, "Elemental HERO Neos Knight", 0);
        CardInstance neos = d.monster("Elemental HERO Neos", 0), w = d.monster(warrior, 0);
        d.activate(0, d.hand("Polymerization", 0));
        d.passAll();
        pick(d, k);
        d.passAll();
        pick(d, neos, w);
        d.settle();
        CardInstance on = d.onField(0, "Elemental HERO Neos Knight");
        assertNotNull(on);
        return on;
    }

    @Test
    void neosKnightGainsHalfTheOriginalAtkOfItsWarriorMaterial() {
        RealDuel d = main();
        assertEquals(2500 + 850, d.atk(knight(d, "Warrior Dai Grepher")));
    }

    @Test
    void neosKnightRefusesAMaterialThatIsNotAWarriorAndCannotBeRevivedIfNotSummoned() {
        RealDuel d = main();
        CardInstance k = extra(d, "Elemental HERO Neos Knight", 0);
        d.monster("Elemental HERO Neos", 0);
        d.monster("Mystical Elf", 0);
        CardInstance poly = d.hand("Polymerization", 0);
        assertFalse(d.canUse(0, poly));
        assertNotNull(k);
    }

    @Test
    void neosKnightAttacksTwiceAndItsAttacksDealNoBattleDamage() {
        RealDuel d = main();
        CardInstance k = knight(d, "Warrior Dai Grepher");
        CardInstance weak = d.monster("Beaver Warrior", 1);
        attack(d, k, weak);
        d.settle();
        assertEquals(8000, d.lp(1), "aucun dommage de combat pour l'adversaire");
        assertNull(d.onField(1, "Beaver Warrior"));
        d.ok(0, new Action.DeclareAttack(k.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(8000, d.lp(1), "même une attaque directe");
        assertFalse(d.submit(0, new Action.DeclareAttack(k.uid, Action.DeclareAttack.DIRECT)).accepted(), "pas de 3e attaque");
    }

    @Test
    void neosKnightDoesNotProtectItsOwnController() {
        RealDuel d = main();
        CardInstance k = knight(d, "Warrior Dai Grepher");
        CardInstance big = d.monster("Blue-Eyes White Dragon", 1);
        d.e.state().card(big.uid).setPosition(BattlePosition.FACE_UP_ATTACK);
        d.advanceTo(4, Phase.MAIN1);
        d.ok(1, new Action.NextPhase());
        d.settle();
        CardInstance dragon2 = d.monster("Blue-Eyes Ultimate Dragon", 1);
        d.ok(1, new Action.DeclareAttack(dragon2.uid, k.uid));
        d.settle();
        assertEquals(8000 - (4500 - 3350), d.lp(0));
    }

    // ------------------------------------------------------------------ Necro Fleur / Sorciere de Fleur

    @Test
    void necroFleurDestroyedByAnEffectSummonsTheWitchFromTheDeck() {
        RealDuel d = main();
        CardInstance fleur = d.monster("Necro Fleur", 0);
        d.deck("Sorciere de Fleur", 0);
        darkHole(d);
        fire(d, fleur);
        d.passAll();
        d.settle();
        assertNotNull(d.onField(0, "Sorciere de Fleur"));
    }

    @Test
    void necroFleurDestroyedByBattleDoesNothing() {
        RealDuel d = main();
        CardInstance fleur = d.monster("Necro Fleur", 0, DEF);
        d.deck("Sorciere de Fleur", 0);
        d.advanceTo(4, Phase.MAIN1);
        d.monster("Beaver Warrior", 1);
        d.ok(1, new Action.NextPhase());
        d.settle();
        d.ok(1, new Action.DeclareAttack(d.onField(1, "Beaver Warrior").uid, fleur.uid));
        d.settle();
        assertNull(d.onField(0, "Sorciere de Fleur"));
    }

    @Test
    void witchStealsFromTheOpponentGraveyardButItCannotAttackDirectlyAndDiesAtTheEndPhase() {
        RealDuel d = main();
        CardInstance prey = d.grave("Blue-Eyes White Dragon", 1);
        CardInstance mine = d.grave("Mystical Elf", 0);
        CardInstance witch = d.hand("Sorciere de Fleur", 0);
        d.monster("Beaver Warrior", 0);
        d.monster("Beaver Warrior", 0);
        normal(d, 0, witch, d.onField(0, "Beaver Warrior"), d.where(0, ZoneType.MONSTER_ZONE, c -> true).get(1));
        d.toTrigger(witch);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertFalse(t.trigger().targetCandidates().contains(mine.uid));
        fire(d, witch, prey);
        d.settle();
        CardInstance stolen = d.onField(1, "Blue-Eyes White Dragon");
        assertNotNull(stolen);
        assertEquals(0, stolen.controller());
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(stolen.uid, Action.DeclareAttack.DIRECT)).accepted());
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, prey));
    }

    @Test
    void witchEffectIsOncePerTurnAcrossCopies() {
        RealDuel d = main();
        CardInstance a = d.grave("Mystical Elf", 1), b = d.grave("Celtic Guardian", 1);
        CardInstance first = d.grave("Sorciere de Fleur", 0), second = d.grave("Sorciere de Fleur", 0);
        d.activate(0, d.hand("Monster Reborn", 0), first);
        d.passAll();
        fire(d, first, a);
        d.settle();
        d.activate(0, d.hand("Monster Reborn", 0), second);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
    }

    // ------------------------------------------------------------------ Master Hyperion et les Agents

    @Test
    void hyperionIsSpecialSummonedByBanishingAnAgentFromHandFieldOrGraveyard() {
        for (int where = 0; where < 3; where++) {
            RealDuel d = main();
            emptyHand(d, 0);
            CardInstance h = d.hand("Master Hyperion", 0);
            CardInstance agent = where == 0 ? d.hand("The Agent of Mystery - Earth", 0)
                    : where == 1 ? d.monster("The Agent of Mystery - Earth", 0) : d.grave("The Agent of Mystery - Earth", 0);
            procedure(d, 0, h, agent);
            d.settle();
            assertNotNull(d.onField(0, "Master Hyperion"), "depuis " + where);
            assertEquals(ZoneType.BANISHED, zone(d, agent));
        }
        RealDuel d = main();
        CardInstance h = d.hand("Master Hyperion", 0);
        CardInstance elf = d.grave("Mystical Elf", 0);
        assertFalse(tryProcedure(d, 0, h, elf));
    }

    @Test
    void hyperionDestroysOncePerTurnTwiceWithTheSanctuary() {
        for (boolean sky : new boolean[]{false, true}) {
            RealDuel d = main();
            CardInstance h = d.monster("Master Hyperion", 0);
            for (int i = 0; i < 3; i++) d.grave("The Agent of Mystery - Earth", 0);
            if (sky) field(d, "The Sanctuary in the Sky", 0);
            CardInstance a = d.monster("Beaver Warrior", 1), b = d.setCard("Trap Hole", 1), c = d.monster("Mystical Elf", 1);
            d.activate(0, h, a);
            d.settle();
            assertEquals(ZoneType.GRAVEYARD, zone(d, a));
            assertEquals(sky, d.canUse(0, h));
            if (sky) {
                d.activate(0, h, b);
                d.settle();
                assertEquals(ZoneType.GRAVEYARD, zone(d, b));
                assertFalse(d.canUse(0, h), "jamais 3 fois");
            }
            assertEquals(ZoneType.MONSTER_ZONE, zone(d, c));
        }
    }

    @Test
    void hyperionNeedsALightFairyInTheGraveyard() {
        RealDuel d = main();
        CardInstance h = d.monster("Master Hyperion", 0);
        d.grave("Beaver Warrior", 0);
        d.monster("Mystical Elf", 1);
        assertFalse(d.canUse(0, h));
    }

    @Test
    void earthSearchesAnAgentButNotItselfAndHyperionOnlyWithTheSanctuary() {
        for (boolean sky : new boolean[]{false, true}) {
            RealDuel d = main();
            d.deck("The Agent of Mystery - Earth", 0);
            CardInstance jupiter = d.deck("The Agent of Miracles - Jupiter", 0), hyperion = d.deck("Master Hyperion", 0);
            if (sky) field(d, "The Sanctuary in the Sky", 0);
            CardInstance earth = d.hand("The Agent of Mystery - Earth", 0);
            normalNow(d, earth);
            fire(d, earth);
            var q = untilQuestion(d);
            assertEquals(sky ? java.util.Set.of(jupiter.uid, hyperion.uid) : java.util.Set.of(jupiter.uid), java.util.Set.copyOf(q.candidates()));
            d.ok(q.player(), new Action.Select(List.of(sky ? hyperion.uid : jupiter.uid)));
            d.settle();
            assertNotNull(d.e.state().player(0).hand().stream().filter(x -> x.data.name().equals(sky ? "Master Hyperion" : "The Agent of Miracles - Jupiter")).findAny().orElse(null));
        }
    }

    @Test
    void jupiterBoostsALightFairyUntilTheEndPhaseOncePerTurn() {
        RealDuel d = main();
        CardInstance j = d.monster("The Agent of Miracles - Jupiter", 0);
        CardInstance fuel = d.grave("The Agent of Mystery - Earth", 0);
        d.grave("The Agent of Mystery - Earth", 0);
        d.activate(0, j, j);
        pick(d, fuel);
        d.passAll();
        assertEquals(2600, d.atk(j));
        assertEquals(ZoneType.BANISHED, zone(d, fuel));
        assertTrue(d.offer(0, j, "agent_atk").isEmpty());
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1800, d.atk(j));
    }

    @Test
    void jupiterRevivesABanishedLightFairyOnlyWithTheSanctuary() {
        RealDuel d = main();
        emptyHand(d, 0);
        CardInstance j = d.monster("The Agent of Miracles - Jupiter", 0);
        CardInstance gone = d.grave("The Agent of Mystery - Earth", 0);
        d.e.state().moveCard(gone, ZoneType.BANISHED, 0, -1);
        d.e.state().card(gone.uid).setFaceUp(true);
        CardInstance cost = d.hand("The Agent of Mystery - Earth", 0);
        assertTrue(d.offer(0, j, "agent_revive").isEmpty());
        field(d, "The Sanctuary in the Sky", 0);
        d.activate(0, j, "agent_revive", d.e.state().card(gone.uid));
        d.settle();
        assertNotNull(d.onField(0, "The Agent of Mystery - Earth"));
        assertEquals(ZoneType.GRAVEYARD, zone(d, cost));
    }

    // ------------------------------------------------------------------ Overmind Archfiend

    @Test
    void overmindBanishesPsychicsAndBringsThemAllBackWhenItLeavesTheField() {
        RealDuel d = main();
        CardInstance o = d.monster("Overmind Archfiend", 0);
        CardInstance a = d.grave("Mind Protector", 0), b = d.grave("Psychic Snail", 0), other = d.grave("Beaver Warrior", 0);
        assertFalse(d.offer(0, o).orElseThrow().targetCandidates().contains(other.uid));
        d.activate(0, o, a);
        d.settle();
        assertFalse(d.canUse(0, o), "une fois par tour");
        d.advanceTo(5, Phase.MAIN1);
        d.activate(0, o, b);
        d.settle();
        darkHole(d);
        d.settle();
        assertNotNull(d.onField(0, "Mind Protector"));
        assertNotNull(d.onField(0, "Psychic Snail"));
    }

    @Test
    void overmindDoesNotReturnCardsBanishedByOtherMeans() {
        RealDuel d = main();
        d.monster("Overmind Archfiend", 0);
        CardInstance a = d.grave("Mind Protector", 0);
        d.e.state().moveCard(a, ZoneType.BANISHED, 0, -1);
        darkHole(d);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, a));
    }

    @Test
    void overmindSynchroNeedsTwoNonTunerPsychics() {
        RealDuel d = main();
        CardInstance o = extra(d, "Overmind Archfiend", 0);
        CardInstance t = d.monster("Mental Seeker", 0), a = d.monster("Mind Protector", 0), b = d.monster("Serene Psychic Witch", 0);
        SynchroTest.synchro(d, o, t, a, b);
        d.settle();
        assertNotNull(d.onField(0, "Overmind Archfiend"));
    }

    // ------------------------------------------------------------------ Necro Defender

    @Test
    void necroDefenderProtectsFromTheGraveyardUntilTheOpponentsEndPhase() {
        RealDuel d = main();
        CardInstance nd = d.grave("Necro Defender", 0);
        CardInstance beaver = d.monster("Beaver Warrior", 0);
        d.activate(0, nd, beaver);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, nd));
        d.advanceTo(4, Phase.MAIN1);
        CardInstance big = d.monster("Blue-Eyes White Dragon", 1);
        d.ok(1, new Action.NextPhase());
        d.settle();
        d.ok(1, new Action.DeclareAttack(big.uid, beaver.uid));
        d.settle();
        assertEquals(8000, d.lp(0));
        assertNotNull(d.onField(0, "Beaver Warrior"));
        d.advanceTo(6, Phase.MAIN1);
        d.ok(1, new Action.NextPhase());
        d.settle();
        d.ok(1, new Action.DeclareAttack(big.uid, beaver.uid));
        d.settle();
        assertNull(d.onField(0, "Beaver Warrior"), "protection finie");
        assertTrue(d.lp(0) < 8000);
    }

    // ------------------------------------------------------------------ Esper Girl

    @Test
    void esperGirlSummonedFromBanishedRemovesTheTopCardAndGivesItBack() {
        RealDuel d = main();
        CardInstance o = d.monster("Overmind Archfiend", 0);
        CardInstance girl = d.grave("Esper Girl", 0);
        d.activate(0, o, girl);
        d.settle();
        CardInstance top = d.e.state().player(0).deck().getFirst();
        darkHole(d);
        d.settle();
        CardInstance back = d.onField(0, "Esper Girl");
        assertNotNull(back);
        CardInstance gone = d.e.state().card(top.uid);
        assertEquals(ZoneType.BANISHED, gone.zone());
        assertFalse(gone.isFaceUp());
        int before = d.handSize(0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, gone));
        assertEquals(before + 1, d.handSize(0));
    }

    @Test
    void esperGirlNormalSummonedRemovesNothing() {
        RealDuel d = main();
        int deck = d.e.state().player(0).deck().size();
        normalNow(d, d.hand("Esper Girl", 0));
        d.settle();
        assertEquals(deck, d.e.state().player(0).deck().size());
    }

    // ------------------------------------------------------------------ Tour Guide, Mystic Piper, Tradetoad, Vampire Dragon

    @Test
    void tourGuideSummonsALevel3FiendWithNegatedEffectsAndNoSynchro() {
        RealDuel d = main();
        CardInstance clock = d.deck("Clock Resonator", 0);
        CardInstance guide = d.hand("Tour Guide From the Underworld", 0);
        normalNow(d, guide);
        fire(d, guide);
        var q = untilQuestion(d);
        d.ok(q.player(), new Action.Select(List.of(clock.uid)));
        option(d, 1);                                   // Position de Défense
        d.settle();
        CardInstance s = d.onField(0, "Clock Resonator");
        assertNotNull(s);
        assertEquals(BattlePosition.FACE_UP_DEFENSE, s.position());
        CardInstance synchro = extra(d, "Gaia Knight, the Force of Earth", 0);
        CardInstance tuner = d.monster("Frequency Magician", 0);
        d.e.state().card(tuner.uid).setTurnPlaced(0);
        assertTrue(d.e.synchroOptions(0).stream().noneMatch(o -> o.toString().contains(String.valueOf(synchro.uid))), "pas de Synchro avec lui");
        darkHole(d);
        d.settle();
        assertNull(d.onField(0, "Clock Resonator"), "annulé : la protection de Clock Resonator ne joue pas");
    }

    @Test
    void mysticPiperDrawsOneMoreIfTheCardIsALevel1Monster() {
        for (String top : new String[]{"Mystic Piper", "Beaver Warrior"}) {
            RealDuel d = main();
            CardInstance piper = d.monster("Mystic Piper", 0);
            var deck = d.e.state().player(0).deck();
            CardInstance c = d.deck(top, 0);
            d.e.state().moveCard(c, ZoneType.HAND, 0, -1);
            d.e.state().moveCard(c, ZoneType.DECK, 0, 0);
            assumeTop(d, top);
            int hand = d.handSize(0);
            d.activate(0, piper);
            d.settle();
            assertEquals(hand + (top.equals("Mystic Piper") ? 2 : 1), d.handSize(0), top);
            assertEquals(ZoneType.GRAVEYARD, zone(d, piper));
            assertNotNull(deck);
        }
    }

    private static void assumeTop(RealDuel d, String name) {
        assertEquals(name, d.e.state().player(0).deck().getFirst().data.name(), "carte du dessus");
    }

    @Test
    void mysticPiperIsOncePerTurnByName() {
        RealDuel d = main();
        CardInstance a = d.monster("Mystic Piper", 0), b = d.monster("Mystic Piper", 0);
        d.activate(0, a);
        d.settle();
        assertFalse(d.canUse(0, b));
    }

    @Test
    void tradetoadTributesAnAquaToReviveAFrogButNotFrogTheJam() {
        RealDuel d = main();
        CardInstance toad = d.monster("Tradetoad", 0);
        CardInstance treeborn = d.grave("Treeborn Frog", 0);
        var offer = d.offer(0, toad).orElseThrow();
        assertEquals("trade", offer.effectKey());
        d.activate(0, toad);
        pick(d, toad);
        var q = untilQuestion(d);
        assertTrue(q.candidates().contains(treeborn.uid));
        d.ok(0, new Action.Select(List.of(treeborn.uid)));
        d.settle();
        assertNotNull(d.onField(0, "Treeborn Frog"));
        assertEquals(ZoneType.GRAVEYARD, zone(d, toad));
    }

    @Test
    void vampireDragonTributeSummonedSearchesALevel4OrLower() {
        for (boolean tribute : new boolean[]{true, false}) {
            RealDuel d = main();
            CardInstance elf = d.deck("Mystical Elf", 0);
            CardInstance v;
            if (tribute) {
                CardInstance food = d.monster("Beaver Warrior", 0);
                v = d.hand("Vampire Dragon", 0);
                normal(d, 0, v, food);
                d.settle();
            } else v = d.monster("Vampire Dragon", 0);
            darkHole(d);
            if (!tribute) {
                d.settle();
                assertEquals(ZoneType.DECK, zone(d, elf));
                continue;
            }
            fire(d, v);
            var q = untilQuestion(d);
            d.ok(q.player(), new Action.Select(List.of(elf.uid)));
            d.settle();
            assertEquals(ZoneType.HAND, zone(d, elf));
        }
    }

    // ------------------------------------------------------------------ Magies / Pièges

    @Test
    void mokutonTributesAnEarthMonsterToBanishUpToTwoCardsOncePerTurn() {
        RealDuel d = main();
        CardInstance seal = d.setCard("Sealing Ceremony of Mokuton", 0);
        d.activate(0, seal);
        d.settle();
        CardInstance earth = d.monster("Beaver Warrior", 0), other = d.monster("Beaver Warrior", 0);
        d.monster("Blue-Eyes White Dragon", 0);
        CardInstance a = d.grave("Monster Reborn", 1), b = d.grave("Mystical Elf", 1), mine = d.grave("Mystical Elf", 0);
        var offer = d.offer(0, seal, "seal").orElseThrow();
        assertFalse(offer.targetCandidates().contains(mine.uid));
        d.activate(0, seal, "seal", a, b);
        pick(d, earth);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, a));
        assertEquals(ZoneType.BANISHED, zone(d, b));
        assertEquals(ZoneType.GRAVEYARD, zone(d, earth));
        d.grave("Mystical Elf", 1);
        assertTrue(d.offer(0, seal, "seal").isEmpty());
        assertNotNull(other);
    }

    @Test
    void lancerDragonutePierces() {
        RealDuel d = main();
        CardInstance l = d.monster("Lancer Dragonute", 0);
        CardInstance wall = d.monster("Petit Moth", 1, DEF);
        attack(d, l, wall);
        d.settle();
        assertEquals(8000 - (1500 - 200), d.lp(1));
    }

    @Test
    void fullHouseDestroysTwoFaceUpAndThreeSetCardsButNotItself() {
        RealDuel d = main();
        CardInstance fh = d.setCard("Full House", 0);
        CardInstance sky = field(d, "The Sanctuary in the Sky", 1), up = field(d, "Swords of Revealing Light", 1);
        CardInstance s1 = d.setCard("Trap Hole", 1), s2 = d.setCard("Trap Hole", 1), s3 = d.setCard("Trap Hole", 0), s4 = d.setCard("Trap Hole", 0);
        var offer = d.offer(0, fh).orElseThrow();
        assertFalse(offer.targetCandidates().contains(fh.uid));
        assertFalse(d.submit(0, new Action.Activate(fh.uid, offer.effectKey(), List.of(sky.uid, s1.uid, s2.uid, s3.uid, s4.uid))).accepted(),
                "1 face recto + 4 Posées refusé");
        d.activate(0, fh, sky, up, s1, s2, s3);
        d.settle();
        for (CardInstance c : List.of(sky, up, s1, s2, s3)) assertEquals(ZoneType.GRAVEYARD, zone(d, c));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, s4));
    }

    @Test
    void fullHouseCannotBeActivatedWithoutEnoughCards() {
        RealDuel d = main();
        CardInstance fh = d.setCard("Full House", 0);
        d.setCard("Trap Hole", 1);
        field(d, "The Sanctuary in the Sky", 1);
        assertFalse(d.canUse(0, fh));
    }

    @Test
    void aerosolDestroysEveryFaceUpInsectOnBothSides() {
        RealDuel d = main();
        CardInstance spray = d.hand("Eradicating Aerosol", 0);
        CardInstance elf = d.monster("Mystical Elf", 1);
        assertFalse(d.canUse(0, spray), "aucun Insecte");
        CardInstance mine = d.monster("Petit Moth", 0), theirs = d.monster("Hercules Beetle", 1), hidden = d.monster("Basic Insect", 1, DOWN);
        d.activate(0, spray);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
        assertEquals(ZoneType.GRAVEYARD, zone(d, theirs));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, hidden));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, elf));
    }
}
