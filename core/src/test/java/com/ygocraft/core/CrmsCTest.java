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

/** Crimson Crisis, lot C. */
class CrmsCTest {
    private static final String BEAVER = "Beaver Warrior";

    private static void refused(RealDuel d, CardInstance a, CardInstance t) {
        assertFalse(d.submit(d.e.state().turnPlayer(), new Action.DeclareAttack(a.uid, t == null ? Action.DeclareAttack.DIRECT : t.uid)).accepted());
    }

    private static void attackNow(RealDuel d, CardInstance a, CardInstance t) {
        d.ok(d.e.state().turnPlayer(), new Action.DeclareAttack(a.uid, t == null ? Action.DeclareAttack.DIRECT : t.uid));
    }

    private static void synchro(RealDuel d, CardInstance s, CardInstance... mats) {
        d.ok(0, SynchroTest.summonOf(s, mats));
        d.ok(0, new Action.Select(List.of(0)));
    }

    // ------------------------------------------------------------------ Morphtronic

    @Test
    void boardenLetsMorphtronicsAttackDirectlyInAttackPosition() {
        RealDuel d = turn(3);
        CardInstance board = d.monster("Morphtronic Boarden", 0), datatron = d.monster("Morphtronic Datatron", 0), beaver = d.monster(BEAVER, 0);
        d.monster("Gaia The Fierce Knight", 1);
        d.toBattle(3);
        refused(d, beaver, null);
        attackNow(d, datatron, null);
        d.settle();
        attackNow(d, board, null);
        d.settle();
        assertEquals(8000 - 1200 - 500, d.lp(1));
    }

    @Test
    void boardenInDefenseProtectsOtherMorphtronicsFromBattle() {
        RealDuel d = turn(2);
        CardInstance board = d.monster("Morphtronic Boarden", 0, DEF), datatron = d.monster("Morphtronic Datatron", 0);
        CardInstance gaia = d.monster("Gaia The Fierce Knight", 1), gaia2 = d.monster("Gaia The Fierce Knight", 1);
        d.toBattle(2);
        attackNow(d, gaia, datatron);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, datatron.zone());
        attackNow(d, gaia2, board);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, now(d, board).zone(), "pas elle-même");
    }

    @Test
    void slingenTributesAnotherMorphtronicToDestroyACard() {
        RealDuel d = turn(3);
        CardInstance sling = d.monster("Morphtronic Slingen", 0), other = d.monster("Morphtronic Slingen", 0), set = d.setCard("Mirror Force", 1);
        assertFalse(d.canUse(0, sling), "pas un autre Slingen");
        CardInstance datatron = d.monster("Morphtronic Datatron", 0);
        d.activate(0, sling);
        d.settle();
        if (d.decision() instanceof PendingDecision.SelectCards s) d.ok(0, new Action.Select(s.candidates().subList(0, 1)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, now(d, datatron).zone());
        assertFalse(d.canUse(0, sling), "une fois par tour");
        assertNotNull(other);
        assertNotNull(set);
        assertEquals(1, d.where(0, ZoneType.GRAVEYARD, c -> true).size() + d.where(1, ZoneType.GRAVEYARD, c -> true).size() - 1);
    }

    @Test
    void slingenInDefenseMayDestroyAnotherMorphtronicInstead() {
        for (boolean accept : new boolean[]{true, false}) {
            RealDuel d = turn(2);
            CardInstance sling = d.monster("Morphtronic Slingen", 0, DEF), datatron = d.monster("Morphtronic Datatron", 0);
            CardInstance gaia = d.monster("Gaia The Fierce Knight", 1);
            d.toBattle(2);
            attackNow(d, gaia, sling);
            d.passAll();
            var q = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
            assertEquals(0, q.min());
            d.ok(0, new Action.Select(accept ? List.of(datatron.uid) : List.of()));
            d.settle();
            assertEquals(accept ? ZoneType.MONSTER_ZONE : ZoneType.GRAVEYARD, now(d, sling).zone());
            assertEquals(accept ? ZoneType.GRAVEYARD : ZoneType.MONSTER_ZONE, now(d, datatron).zone());
        }
    }

    @Test
    void slingenSubstituteAlsoWorksAgainstEffects() {
        RealDuel d = turn(3);
        CardInstance sling = d.monster("Morphtronic Slingen", 1, DEF), datatron = d.monster("Morphtronic Datatron", 1);
        d.activate(0, d.hand("Tribute to the Doomed", 0), sling);
        d.hand(BEAVER, 0);
        for (int i = 0; i < 10 && !(d.decision() instanceof PendingDecision.OpenGameState); i++) {
            if (d.decision() instanceof PendingDecision.RespondWindow w) d.ok(w.player(), new Action.Pass());
            else {
                var s = (PendingDecision.SelectCards) d.decision();
                d.ok(s.player(), new Action.Select(s.candidates().contains(datatron.uid) ? List.of(datatron.uid) : s.candidates().subList(0, s.min())));
            }
        }
        assertEquals(ZoneType.MONSTER_ZONE, now(d, sling).zone());
        assertEquals(ZoneType.GRAVEYARD, now(d, datatron).zone());
    }

    @Test
    void rustyEngineBurnsBothPlayersWithTheOriginalAtk() {
        RealDuel d = turn(3);
        CardInstance datatron = d.monster("Morphtronic Datatron", 0), rusty = d.hand("Morphtronic Rusty Engine", 0);
        d.activate(0, rusty, datatron);
        d.settle();
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(8000 - 1200, d.lp(0));
        assertEquals(8000 - 1200, d.lp(1));
    }

    @Test
    void rustyEngineRemovedFirstDoesNothingAndOnlyFitsMorphtronics() {
        RealDuel d = turn(3);
        CardInstance datatron = d.monster("Morphtronic Datatron", 0), beaver = d.monster(BEAVER, 0), rusty = d.hand("Morphtronic Rusty Engine", 0);
        var a = d.offer(0, rusty).orElseThrow();
        assertEquals(List.of(datatron.uid), a.targetCandidates());
        assertNotNull(beaver);
        d.activate(0, rusty, datatron);
        d.settle();
        d.activate(0, d.hand("Mystical Space Typhoon", 0), now(d, rusty));
        d.settle();
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(8000, d.lp(0));
        assertEquals(8000, d.lp(1));
    }

    @Test
    void morphtronicMapCountsPositionChangesBoostsAndRevives() {
        RealDuel d = turn(3);
        CardInstance datatron = d.monster("Morphtronic Datatron", 0), foe = d.monster(BEAVER, 1), map = d.hand("Morphtronic Map", 0);
        CardInstance buried = d.grave("Morphtronic Magnen", 0);
        d.activate(0, map);
        d.settle();
        d.ok(0, new Action.ChangePosition(datatron.uid));
        d.settle();
        assertEquals(1500, d.atk(datatron));
        assertEquals(d.atk(foe), 1200, "Morphtronic seulement");
        d.activate(0, d.hand("Mystical Space Typhoon", 0), now(d, map));
        d.passAll();
        fire(d, now(d, map), buried);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, now(d, buried).zone());
        assertEquals(1200, d.atk(datatron));
    }

    @Test
    void forcefieldNegatesASpellThatWouldDestroyAMorphtronic() {
        RealDuel d = turn(2);
        CardInstance datatron = d.monster("Morphtronic Datatron", 0), field = d.setCard("Morphtronic Forcefield", 0);
        CardInstance found = d.deck("Morphtronic Magnen", 0), hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.activate(0, field);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, datatron.zone());
        assertEquals(ZoneType.GRAVEYARD, now(d, hole).zone());
        assertEquals(1, d.where(0, ZoneType.HAND, c -> c.data.name().equals("Morphtronic Magnen")).size());
        assertNotNull(found);
    }

    @Test
    void forcefieldIsNotOfferedWhenOnlyOtherMonstersAreThreatened() {
        RealDuel d = turn(2);
        d.monster("Morphtronic Datatron", 0);
        CardInstance beaver = d.monster(BEAVER, 0), field = d.setCard("Morphtronic Forcefield", 0);
        d.activate(1, d.hand("Tribute to the Doomed", 1), beaver);
        d.hand(BEAVER, 1);
        if (d.decision() instanceof PendingDecision.SelectCards s) d.ok(1, new Action.Select(s.candidates().subList(0, 1)));
        assertFalse(d.canUse(0, field));
    }

    @Test
    void mixUpLetsTheOpponentChooseWhichOfTwoCardsDies() {
        RealDuel d = turn(3);
        d.monster("Morphtronic Datatron", 0);
        CardInstance mix = d.setCard("Morphtronic Mix-up", 0), a = d.monster(BEAVER, 1), b = d.setCard("Mirror Force", 1);
        assertFalse(d.canUse(0, mix), "2 Morphtronic requis");
        d.monster("Morphtronic Magnen", 0);
        d.activate(0, mix, a, b);
        d.passAll();
        var q = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        assertEquals(1, q.player());
        d.ok(1, new Action.Select(List.of(b.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, now(d, b).zone());
        assertEquals(ZoneType.MONSTER_ZONE, now(d, a).zone());
    }

    // ------------------------------------------------------------------ Réacteurs

    @Test
    void summonReactorBurnsOnTheFirstSummonOnlyThenMayNegateAnAttack() {
        RealDuel d = turn(2);
        CardInstance sk = d.monster("Summon Reactor SK", 0);
        CardInstance a = d.hand(BEAVER, 1), attacker = d.monster("Gaia The Fierce Knight", 1);
        normal(d, 1, a);
        d.settle();
        assertEquals(7200, d.lp(1));
        CardInstance special = d.grave("Morphtronic Datatron", 1);
        d.activate(1, d.hand("Monster Reborn", 1), special);
        d.settle();
        assertEquals(7200, d.lp(1), "une fois par tour");
        d.toBattle(2);
        attackNow(d, attacker, sk);
        fire(d, sk);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, sk.zone());
    }

    @Test
    void summonReactorSendsTheThreeReactorsToSummonSkyFireFromTheDeck() {
        RealDuel d = turn(3);
        CardInstance sk = d.monster("Summon Reactor SK", 0), trap = d.monster("Trap Reactor Y FI", 0);
        CardInstance sky = d.deck("Flying Fortress SKY FIRE", 0);
        assertFalse(d.canUse(0, sk), "il faut les trois");
        CardInstance spell = d.monster("Spell Reactor RE", 0);
        d.activate(0, sk);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, now(d, trap).zone());
        assertEquals(ZoneType.GRAVEYARD, now(d, spell).zone());
        assertEquals(ZoneType.GRAVEYARD, now(d, sk).zone());
        assertNotNull(d.onField(0, "Flying Fortress SKY FIRE"));
        assertNotNull(sky);
    }

    @Test
    void skyFireCannotBeSummonedAnotherWay() {
        RealDuel d = turn(3);
        CardInstance inHand = d.hand("Flying Fortress SKY FIRE", 0), dead = d.grave("Flying Fortress SKY FIRE", 0);
        d.monster(BEAVER, 0);
        d.monster(BEAVER, 0);
        assertFalse(tryNormal(d, 0, inHand));
        CardInstance reborn = d.hand("Monster Reborn", 0);
        var offer = d.offer(0, reborn);
        assertTrue(offer.isEmpty() || !offer.get().targetCandidates().contains(dead.uid));
    }

    @Test
    void skyFireShootsACardAndInterceptsOneSummonOrSetPerOpponentTurn() {
        RealDuel d = turn(3);
        CardInstance sky = d.monster("Flying Fortress SKY FIRE", 0), foe = d.monster(BEAVER, 1);
        CardInstance fodder = d.hand(BEAVER, 0);
        d.activate(0, sky, foe);
        d.ok(0, new Action.Select(List.of(fodder.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, now(d, foe).zone());
        assertFalse(d.canUse(0, sky));
        d.advanceTo(4, Phase.MAIN1);
        CardInstance summoned = d.hand(BEAVER, 1), set = d.hand("Mirror Force", 1);
        normal(d, 1, summoned);
        fire(d, sky);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, now(d, summoned).zone());
        assertEquals(7200, d.lp(1));
        d.ok(1, new Action.SetSpellTrap(set.uid));
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, now(d, set).zone(), "une fois par tour adverse");
        d.advanceTo(6, Phase.MAIN1);
        CardInstance set2 = d.hand("Mirror Force", 1);
        d.ok(1, new Action.SetSpellTrap(set2.uid));
        fire(d, sky);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, now(d, set2).zone());
        assertEquals(6400, d.lp(1));
    }

    @Test
    void trapReactorDestroysAnActivatedTrapAndBurnsButDoesNotNegateIt() {
        RealDuel d = turn(3);
        CardInstance reactor = d.monster("Trap Reactor Y FI", 0), jar = d.setCard("Jar of Greed", 1);
        int hand = d.handSize(1);
        d.activate(0, d.hand("Dark Hole", 0));
        d.activate(1, jar);
        d.activate(0, reactor);
        d.settle();
        assertEquals(7200, d.lp(1));
        assertEquals(hand + 1, d.handSize(1), "le Piège se résout quand même");
    }

    @Test
    void spellReactorAnswersOnlyOpponentSpells() {
        RealDuel d = turn(2);
        CardInstance reactor = d.monster("Spell Reactor RE", 0);
        CardInstance trap = d.setCard("Jar of Greed", 1);
        CardInstance spell = d.hand("Pot of Greed", 1);
        d.activate(1, spell);
        d.activate(0, reactor);
        d.settle();
        assertEquals(7200, d.lp(1));
        d.activate(1, trap);
        assertFalse(d.canUse(0, reactor));
    }

    // ------------------------------------------------------------------ Machines et autres

    @Test
    void hyperSynchronBoostsADragonSynchroThenBanishesIt() {
        RealDuel d = turn(3);
        CardInstance hyper = d.monster("Hyper Synchron", 0), beaver = d.monster(BEAVER, 0);
        CardInstance dragon = extra(d, "Stardust Dragon", 0);
        synchro(d, dragon, hyper, beaver);
        d.settle();
        assertEquals(3300, d.atk(dragon));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.BANISHED, now(d, dragon).zone());
    }

    @Test
    void hyperSynchronIgnoresNonDragons() {
        RealDuel d = turn(3);
        CardInstance hyper = d.monster("Hyper Synchron", 0), magnen = d.monster("Morphtronic Videon", 0);
        CardInstance synchro = extra(d, "Thought Ruler Archfiend", 0);
        synchro(d, synchro, hyper, magnen);
        d.settle();
        assertEquals(2700, d.atk(synchro));
    }

    @Test
    void bigCoreMk2SummonsWithoutTributeOnlyWithoutMonsters() {
        RealDuel d = turn(3);
        CardInstance core = d.hand("B.E.S. Big Core MK-2", 0);
        CardInstance beaver = d.monster(BEAVER, 0);
        assertFalse(tryNormal(d, 0, core));
        d.e.state().moveCard(beaver, ZoneType.GRAVEYARD, 0, -1);
        normal(d, 0, core);
        d.settle();
        CardInstance gaia = d.monster("Gaia The Fierce Knight", 1);
        d.toBattle(3);
        attackNow(d, core, gaia);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, now(d, core).zone(), "Invoquée Normalement : aucun compteur, détruite");
    }

    @Test
    void bigCoreMk2SpecialSummonedSurvivesThreeFightsThenDies() {
        RealDuel d = turn(3);
        CardInstance dead = d.grave("B.E.S. Big Core MK-2", 0);
        d.activate(0, d.hand("Monster Reborn", 0), dead);
        d.settle();
        CardInstance core = d.onField(0, "B.E.S. Big Core MK-2");
        assertEquals(3, d.e.viewFor(0).markersOf(core.uid).stream().mapToInt(m -> m.value()).sum());
        int fights = 0;
        for (int turn = 3; turn <= 9 && now(d, core).zone() == ZoneType.MONSTER_ZONE; turn += 2) {
            d.toBattle(turn);
            attackNow(d, core, d.monster("Gaia The Fierce Knight", 1));
            d.settle();
            fights++;
        }
        assertEquals(4, fights);
        assertEquals(ZoneType.GRAVEYARD, now(d, core).zone());
    }

    @Test
    void dimensionFortressStopsCardsGoingFromDeckToGraveyard() {
        RealDuel d = turn(3);
        d.monster("Dimension Fortress Weapon", 1);
        int deck = d.e.state().player(0).deck().size();
        CardInstance armageddon = d.hand("Needle Worm", 0);
        d.e.state().moveCard(armageddon, ZoneType.MONSTER_ZONE, 0, 0);
        armageddon.setPosition(DOWN);
        armageddon.setTurnPlaced(0);
        int other = d.e.state().player(1).deck().size();
        d.ok(0, new Action.FlipSummon(armageddon.uid));
        d.settle();
        assertEquals(deck, d.e.state().player(0).deck().size());
        assertEquals(other, d.e.state().player(1).deck().size(), "Needle Worm ne meule pas l'adversaire non plus");
    }

    @Test
    void hydraViperPaysAnAquaForEachOfThreeAttacks() {
        RealDuel d = turn(3);
        CardInstance viper = d.monster("Hydra Viper", 0);
        d.toBattle(3);
        refused(d, viper, null);
        for (int i = 0; i < 4; i++) d.monster("Slime Toad", 0);
        for (int i = 0; i < 3; i++) {
            attackNow(d, viper, null);
            if (d.decision() instanceof PendingDecision.SelectCards s) d.ok(0, new Action.Select(s.candidates().subList(0, 1)));
            d.settle();
        }
        assertEquals(8000 - 3 * 1800, d.lp(1));
        refused(d, viper, null);
        assertEquals(1, d.where(0, ZoneType.MONSTER_ZONE, c -> c.data.name().equals("Slime Toad")).size());
    }

    @Test
    void armoroidBanishesSpellsAndTrapsOnlyWithARoidTribute() {
        for (boolean roid : new boolean[]{true, false}) {
            RealDuel d = turn(3);
            CardInstance a = d.monster(roid ? "Gyroid" : BEAVER, 0), b = d.monster(BEAVER, 0), armor = d.hand("Armoroid", 0);
            CardInstance mine = d.setCard("Mirror Force", 0), foe = d.setCard("Mirror Force", 1);
            normal(d, 0, armor, a, b);
            d.settle();
            assertEquals(roid ? ZoneType.BANISHED : ZoneType.SPELL_TRAP_ZONE, now(d, mine).zone());
            assertEquals(roid ? ZoneType.BANISHED : ZoneType.SPELL_TRAP_ZONE, now(d, foe).zone());
        }
    }

    @Test
    void blackSalvoRevivesADarkLevelFourMachineWithItsEffectsNegated() {
        RealDuel d = turn(3);
        CardInstance reactor = d.grave("Trap Reactor Y FI", 0), wrong = d.grave(BEAVER, 0), salvo = d.hand("Black Salvo", 0);
        normal(d, 0, salvo);
        fire(d, salvo, reactor);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, now(d, reactor).zone());
        assertEquals(DEF, now(d, reactor).position());
        assertNotNull(wrong);
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, d.setCard("Jar of Greed", 1));
        assertFalse(d.canUse(0, now(d, reactor)), "effets annulés");
    }

    @Test
    void inmatoDrawsTwoWhenAnotherPlantIsTargeted() {
        RealDuel d = turn(2);
        CardInstance inmato = d.monster("Inmato", 0), plant = d.monster("Dandylion", 0);
        CardInstance tribute = d.hand("Tribute to the Doomed", 1);
        d.hand(BEAVER, 1);
        int hand = d.handSize(0);
        d.activate(1, tribute, plant);
        if (d.decision() instanceof PendingDecision.SelectCards s) d.ok(1, new Action.Select(s.candidates().subList(0, 1)));
        d.activate(0, inmato);
        d.settle();
        assertEquals(hand + 2, d.handSize(0));
        assertEquals(ZoneType.GRAVEYARD, now(d, inmato).zone());
    }

    @Test
    void inmatoIgnoresTargetsThatAreItselfOrNotPlants() {
        RealDuel d = turn(2);
        CardInstance inmato = d.monster("Inmato", 0);
        d.hand(BEAVER, 1);
        d.activate(1, d.hand("Tribute to the Doomed", 1), inmato);
        if (d.decision() instanceof PendingDecision.SelectCards s) d.ok(1, new Action.Select(s.candidates().subList(0, 1)));
        assertFalse(d.canUse(0, inmato));
    }

    @Test
    void scannerCopiesABanishedMonsterUntilTheEndPhase() {
        RealDuel d = turn(3);
        CardInstance scanner = d.monster("Scanner", 0), gone = d.grave("Gaia The Fierce Knight", 1);
        assertEquals(0, d.atk(scanner));
        assertFalse(d.canUse(0, scanner));
        d.e.state().moveCard(gone, ZoneType.BANISHED, 1, -1);
        gone.setFaceUp(true);
        d.activate(0, scanner, gone);
        d.settle();
        assertEquals(2300, d.atk(scanner));
        assertEquals(2100, d.e.effectiveDef(scanner));
        assertEquals(7, d.e.effectiveLevel(scanner));
        assertEquals(com.ygocraft.engine.card.Attribute.EARTH, d.e.viewFor(0).cards().stream()
                .filter(v -> v.uid() == scanner.uid).findFirst().orElseThrow().attribute());
        assertEquals("Gaia The Fierce Knight", com.ygocraft.engine.effect.Filters.nameOf(scanner));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(0, d.atk(scanner));
        assertEquals("Scanner", com.ygocraft.engine.effect.Filters.nameOf(scanner));
        assertEquals(ZoneType.MONSTER_ZONE, scanner.zone());
    }

    @Test
    void scannerIsBanishedIfItLeavesWhileCopying() {
        RealDuel d = turn(3);
        CardInstance scanner = d.monster("Scanner", 0), gone = d.grave("Gaia The Fierce Knight", 1);
        d.e.state().moveCard(gone, ZoneType.BANISHED, 1, -1);
        gone.setFaceUp(true);
        d.activate(0, scanner, gone);
        d.settle();
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.BANISHED, now(d, scanner).zone());
    }

    @Test
    void randomDuelsWithTheseCardsNeverBreakTheEngine() {
        LotCFuzz.run(120, 810_001, new String[]{"Morphtronic Boarden", "Morphtronic Slingen", "Morphtronic Rusty Engine", "Morphtronic Map",
                "Morphtronic Forcefield", "Morphtronic Mix-up", "Hyper Synchron", "Summon Reactor SK", "Trap Reactor Y FI", "Spell Reactor RE",
                "Flying Fortress SKY FIRE", "B.E.S. Big Core MK-2", "Dimension Fortress Weapon", "Hydra Viper", "Armoroid", "Black Salvo",
                "Inmato", "Scanner", "Morphtronic Datatron", "Slime Toad", "Gyroid", "Dandylion", "Dark Hole", "Mystical Space Typhoon",
                "Monster Reborn", "Jar of Greed", "Trap Hole"});
    }
}
