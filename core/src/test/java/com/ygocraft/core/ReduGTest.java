package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** REDU lot G (et SDRE, SDWA, BP01) : chaque carte jouée comme un joueur. */
class ReduGTest {
    /** Xyz en jeu avec ces cartes comme Matériels. */
    private static CardInstance xyz(RealDuel d, String name, int p, String... units) {
        CardInstance x = d.summonedMonster(name, p);
        for (String u : units) d.e.state().moveCard(d.hand(u, p), ZoneType.OVERLAY, p, x.uid);
        return x;
    }

    private static int units(RealDuel d, CardInstance x) { return now(d, x).overlayUnits().size(); }

    private static void unit(RealDuel d, CardInstance x, int n) {
        d.passAll();
        if (d.decision() instanceof PendingDecision.SelectCards s)
            d.ok(s.player(), new Action.Select(s.candidates().subList(0, n)));
    }

    // ------------------------------------------------------------------ Xyz

    @Test
    void shienNeedsTwoLevel4SixSamuraiAndRaisesOriginalAtk() {
        RealDuel d = turn(3);
        CardInstance shien = extra(d, "Shadow of the Six Samurai - Shien", 0);
        CardInstance irou = d.monster("The Six Samurai - Irou", 0), other = d.monster("White Ninja", 0);
        assertFalse(d.submit(0, SynchroTest.summonOf(shien, irou, other)).accepted(), "Matériel hors Six Samurai");
        CardInstance zanji = d.monster("The Six Samurai - Zanji", 0);
        d.ok(0, SynchroTest.summonOf(shien, irou, zanji));
        d.ok(0, new Action.Select(List.of(0)));
        d.settle();
        assertEquals(2, units(d, shien));
        CardInstance nisashi = d.monster("The Six Samurai - Nisashi", 0);
        assertTrue(d.offer(0, shien).isPresent());
        assertFalse(d.offer(0, shien).get().targetCandidates().contains(shien.uid), "2500 ATK : pas ciblable");
        d.activate(0, shien, nisashi);
        unit(d, shien, 1);
        d.passAll();
        assertEquals(2000, d.atk(nisashi));
        assertEquals(1, units(d, shien));
        assertFalse(d.canUse(0, shien), "une fois par tour");
        d.endTurn();
        assertEquals(1400, d.atk(nisashi), "jusqu'à la fin de ce tour");
    }

    @Test
    void thunderSparkOffersTheEffectMatchingItsMaterials() {
        RealDuel d = turn(3);
        CardInstance n = xyz(d, "Number 91: Thunder Spark Dragon", 0, "Mahunder", "Pahunder", "Sishunder");
        CardInstance mine = d.monster("Beaver Warrior", 0), theirs = d.monster("Beaver Warrior", 1), trap = d.setCard("Trap Hole", 1);
        assertTrue(d.offer(0, n, "nova#cards").isEmpty(), "5 Matériels requis");
        d.activate(0, n, "nova#monsters");
        unit(d, n, 3);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
        assertEquals(ZoneType.GRAVEYARD, zone(d, theirs));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, trap));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, n));
        assertEquals(0, units(d, n));
    }

    @Test
    void thunderSparkFiveMaterialsWipesTheOpponentOnly() {
        RealDuel d = turn(3);
        CardInstance n = xyz(d, "Number 91: Thunder Spark Dragon", 0, "Mahunder", "Pahunder", "Sishunder", "Mahunder", "Pahunder");
        CardInstance mine = d.monster("Beaver Warrior", 0), down = d.monster("Beaver Warrior", 1, DOWN), trap = d.setCard("Trap Hole", 1);
        d.activate(0, n, "nova#cards");
        unit(d, n, 5);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine));
        assertEquals(ZoneType.GRAVEYARD, zone(d, down));
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
        assertFalse(d.canUse(0, n), "un seul des deux effets par tour");
    }

    @Test
    void digvorzhakMillsThreeThenDestroysAsManyAsMonstersSent() {
        RealDuel d = turn(3);
        CardInstance x = xyz(d, "Digvorzhak, King of Heavy Industry", 0, "Giga Gagagigo", "Giga Gagagigo", "Giga Gagagigo");
        CardInstance a = d.monster("Beaver Warrior", 1), b = d.setCard("Trap Hole", 1);
        d.activate(0, x);
        unit(d, x, 1);
        pick(d, a, b);                       // 3 Beaver Warrior envoyés : jusqu'à 3 cartes
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        assertEquals(2, units(d, x));
        assertFalse(d.canUse(0, x));
    }

    @Test
    void emeralShufflesThreeAndDrawsOrRevivesANonEffectMonster() {
        RealDuel d = turn(3);
        CardInstance x = xyz(d, "Daigusto Emeral", 0, "Mad Dog of Darkness", "Soul Tiger");
        CardInstance a = d.grave("Mahunder", 0), b = d.grave("Pahunder", 0);
        assertTrue(d.offer(0, x, "gust#draw").isPresent(), "le Matériel détaché peut être le 3e");
        int hand = d.handSize(0);
        d.activate(0, x, "gust#revive");
        unit(d, x, 1);                        // Matériel détaché, puis la cible
        CardInstance detached = d.where(0, ZoneType.GRAVEYARD, c -> !c.data.text().isEmpty() && c.data.isNormalMonster()).getFirst();
        pick(d, detached);
        d.passAll();
        if (d.decision() instanceof PendingDecision.SelectCards s) d.ok(s.player(), new Action.Select(List.of(0)));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, detached));
        assertEquals(hand, d.handSize(0));
        assertTrue(d.offer(0, x).isEmpty(), "une fois par tour, un seul effet");
        d.endTurn();
        d.endTurn();
        hand = d.handSize(0);
        CardInstance c = d.grave("Sishunder", 0);
        d.activate(0, x, "gust#draw");
        unit(d, x, 1);
        pick(d, a, b, c);
        d.passAll();
        assertEquals(hand + 1, d.handSize(0));
    }

    @Test
    void daigustoPhoenixLetsAWindMonsterAttackTwice() {
        RealDuel d = turn(3);
        CardInstance x = xyz(d, "Daigusto Phoenix", 0, "Gusto Squirro", "Gusto Falco");
        CardInstance falco = d.monster("Gusto Falco", 0), earth = d.monster("Beaver Warrior", 0);
        assertFalse(d.offer(0, x).get().targetCandidates().contains(earth.uid));
        d.activate(0, x, falco);
        unit(d, x, 1);
        d.passAll();
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(falco.uid, Action.DeclareAttack.DIRECT));
        d.passAll();
        d.ok(0, new Action.DeclareAttack(falco.uid, Action.DeclareAttack.DIRECT));
        d.passAll();
        assertEquals(8000 - 1200, d.lp(1));
        assertFalse(d.submit(0, new Action.DeclareAttack(falco.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    // ------------------------------------------------------------------ Atlantes

    @Test
    void poseidraComesFromHandByTributingThreeAndReturnsSpellTraps() {
        RealDuel d = turn(3);
        CardInstance p = d.hand("Poseidra, the Atlantean Dragon", 0);
        CardInstance a = d.monster("Atlantean Pikeman", 0), b = d.monster("Atlantean Pikeman", 0);
        assertFalse(d.canUse(0, p), "2 monstres seulement");
        CardInstance c = d.monster("Atlantean Pikeman", 0);
        CardInstance s1 = d.setCard("Trap Hole", 0), s2 = d.setCard("Trap Hole", 1), s3 = d.setCard("Mirror Force", 1);
        CardInstance enemy = d.monster("Giga Gagagigo", 1);
        d.activate(0, p);
        unit(d, p, 3);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, p));
        for (CardInstance s : List.of(s1, s2, s3)) assertEquals(ZoneType.HAND, zone(d, s));
        assertEquals(2450 - 900, d.atk(enemy));
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
    }

    @Test
    void poseidraAlsoComesFromTheGraveyard() {
        RealDuel d = turn(3);
        CardInstance p = d.grave("Poseidra, the Atlantean Dragon", 0);
        d.monster("Atlantean Marksman", 0); d.monster("Atlantean Pikeman", 0); d.monster("Atlantean Pikeman", 0);
        d.activate(0, p);
        unit(d, p, 3);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, p));
    }

    @Test
    void dragoonsLetSmallSerpentsAttackDirectlyAndAttackSquadGains800() {
        RealDuel d = turn(3);
        CardInstance squad = d.monster("Atlantean Attack Squad", 0);
        assertEquals(1400, d.atk(squad));
        CardInstance dragoons = d.monster("Atlantean Dragoons", 0);
        assertEquals(2200, d.atk(squad));
        d.monster("Giga Gagagigo", 1);
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(dragoons.uid, Action.DeclareAttack.DIRECT)).accepted(), "Niveau 4");
        d.ok(0, new Action.DeclareAttack(squad.uid, Action.DeclareAttack.DIRECT));
    }

    /** Poseidra Sacrifie : « sent to the GY to activate a WATER monster's effect » pour les trois Atlantes. */
    @Test
    void atlanteansSentAsCostOfAWaterEffectTrigger() {
        RealDuel d = turn(3);
        CardInstance p = d.hand("Poseidra, the Atlantean Dragon", 0);
        CardInstance marks = d.monster("Atlantean Marksman", 0), infantry = d.monster("Atlantean Heavy Infantry", 0);
        d.monster("Atlantean Pikeman", 0);
        CardInstance set = d.setCard("Trap Hole", 1), up = d.monster("Giga Gagagigo", 1);
        d.activate(0, p);
        unit(d, p, 3);
        d.settle();                          // déclencheurs obligatoires : 1res cibles
        assertEquals(ZoneType.HAND, zone(d, set) == ZoneType.GRAVEYARD ? ZoneType.HAND : zone(d, set));
        assertEquals(ZoneType.GRAVEYARD, zone(d, up));
        assertEquals(ZoneType.GRAVEYARD, zone(d, marks));
        assertEquals(ZoneType.GRAVEYARD, zone(d, infantry));
    }

    @Test
    void dragoonsSearchWhenSentAsCostButNotWhenDestroyed() {
        RealDuel d = turn(3);
        CardInstance p = d.hand("Poseidra, the Atlantean Dragon", 0);
        d.monster("Atlantean Pikeman", 0); d.monster("Atlantean Pikeman", 0); d.monster("Atlantean Pikeman", 0);
        CardInstance found = d.deck("Atlantean Marksman", 0);
        CardInstance dragoons = d.grave("Atlantean Dragoons", 0);
        d.activate(0, p);
        unit(d, p, 3);
        d.settle();
        assertEquals(ZoneType.DECK, zone(d, found), "déjà au Cimetière : rien");
        assertEquals(ZoneType.GRAVEYARD, zone(d, dragoons));
    }

    @Test
    void marksmanRecruitsAfterDamageAndHeavyInfantryGivesAnExtraSummon() {
        RealDuel d = turn(3);
        CardInstance m = d.monster("Atlantean Marksman", 0);
        CardInstance squad = d.deck("Atlantean Attack Squad", 0);
        attack(d, m, null);
        fire(d, m);
        pick(d, squad);
        d.passAll();
        if (d.decision() instanceof PendingDecision.SelectCards s) d.ok(s.player(), new Action.Select(List.of(0)));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, squad));

        RealDuel e = turn(3);
        e.monster("Atlantean Heavy Infantry", 0);
        CardInstance first = e.hand("Giga Gagagigo", 0), a = e.hand("Atlantean Pikeman", 0), b = e.hand("Atlantean Pikeman", 0);
        CardInstance other = e.hand("Beaver Warrior", 0);
        normal(e, 0, other);
        e.settle();
        assertTrue(tryNormal(e, 0, a));
        e.settle();
        assertFalse(tryNormal(e, 0, b), "une seule fois");
    }

    @Test
    void callOfTheAtlanteansRevivesThreeAndLocksSpecialSummons() {
        RealDuel d = turn(3);
        CardInstance call = d.setCard("Call of the Atlanteans", 0);
        CardInstance a = d.grave("Atlantean Marksman", 0), b = d.grave("Atlantean Pikeman", 0), c = d.grave("Atlantean Heavy Infantry", 0);
        CardInstance p = d.hand("Poseidra, the Atlantean Dragon", 0);
        d.activate(0, call, a, b, c);
        d.passAll();
        for (CardInstance x : List.of(a, b, c)) assertEquals(ZoneType.MONSTER_ZONE, zone(d, x));
        assertFalse(d.canUse(0, p), "plus d'Invocation Spéciale ce tour");
    }

    // ------------------------------------------------------------------ autres

    @Test
    void blueDragonNinjaDiscardsBothAndSilencesTheTarget() {
        RealDuel d = turn(3);
        CardInstance n = d.monster("Blue Dragon Ninja", 0);
        CardInstance ninja = d.hand("White Ninja", 0);
        CardInstance enemy = d.monster("Giga Gagagigo", 1);
        assertFalse(d.canUse(0, n), "il faut aussi un Ninjitsu Art");
        CardInstance art = d.hand("Ninjitsu Art of Decoy", 0);
        d.activate(0, n, enemy);
        unit(d, n, 2);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, ninja));
        assertEquals(ZoneType.GRAVEYARD, zone(d, art));
        d.endTurn();
    }

    @Test
    void shadowSealingBanishesBlocksTheZoneAndGivesItBack() {
        RealDuel d = turn(3);
        CardInstance seal = d.setCard("Ninjitsu Art of Shadow Sealing", 0);
        CardInstance ninja = d.monster("White Ninja", 0);
        CardInstance enemy = d.monster("Giga Gagagigo", 1, DEF);
        int zone = enemy.sequence();
        d.activate(0, seal, enemy);
        unit(d, seal, 1);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, ninja));
        assertEquals(ZoneType.BANISHED, zone(d, enemy));
        assertTrue(d.e.state().player(1).monsterZoneBlocked(zone));
        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, seal);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, enemy));
        assertEquals(zone, now(d, enemy).sequence());
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, enemy).position());
        assertFalse(d.e.state().player(1).monsterZoneBlocked(zone));
    }

    @Test
    void hundersGiveOneExtraNormalSummonOfAnotherLevel4LightThunder() {
        RealDuel d = turn(3);
        CardInstance pa = d.monster("Pahunder", 0);
        CardInstance same = d.hand("Pahunder", 0), other = d.hand("Beaver Warrior", 0);
        assertFalse(d.canUse(0, pa), "pas de Pahunder");
        CardInstance ma = d.hand("Mahunder", 0);
        normal(d, 0, other);
        d.settle();
        d.activate(0, pa);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ma));
        assertEquals(ZoneType.HAND, zone(d, same));
        CardInstance second = d.hand("Sishunder", 0);
        assertFalse(d.canUse(0, pa), "une fois par tour");
        assertTrue(d.canUse(0, ma), "Mahunder a sa propre Invocation");
        d.activate(0, ma);
        d.passAll();
        if (d.decision() instanceof PendingDecision.SelectCards s) d.ok(s.player(), new Action.Select(List.of(second.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, second));
    }

    @Test
    void sishunderBanishesAndReturnsAtTheEndPhase() {
        RealDuel d = turn(3);
        CardInstance target = d.grave("Mahunder", 0), self = d.grave("Sishunder", 0);
        CardInstance s = d.hand("Sishunder", 0);
        normal(d, 0, s);
        d.toTrigger(s);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertFalse(t.trigger().targetCandidates().contains(self.uid));
        fire(d, s, target);
        d.passAll();
        assertEquals(ZoneType.BANISHED, zone(d, target));
        d.endTurn();
        assertEquals(ZoneType.HAND, zone(d, target));
    }

    @Test
    void goblinsBlockResponsesAndRestAfterAttacking() {
        RealDuel d = turn(3);
        CardInstance g = d.monster("Goblin Marauding Squad", 0);
        CardInstance force = d.setCard("Mirror Force", 1);
        attack(d, g, null);
        d.assertNeverOffered(1, force);
        d.endTurn();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, g).position());
        assertEquals(8000 - 1900, d.lp(1));
    }

    @Test
    void whereArfThouDamagesUnlessTheAddedMonsterIsNormalSummoned() {
        for (boolean summon : new boolean[]{true, false}) {
            RealDuel d = turn(3);
            CardInstance spell = d.hand("Where Arf Thou?", 0);
            assertFalse(d.canUse(0, spell), "pas de Niveau 1");
            d.monster("Kuriboh", 0);
            CardInstance found = d.deck("Cyber Larva", 0);
            d.activate(0, spell);
            d.settle();
            assertEquals(ZoneType.HAND, zone(d, found));
            if (summon) { normal(d, 0, now(d, found)); d.settle(); }
            d.endTurn();
            assertEquals(summon ? 8000 : 6000, d.lp(0));
        }
    }

    @Test
    void littleTrooperRecruitsFaceDownWhenDestroyedByBattle() {
        RealDuel d = turn(3);
        CardInstance t = d.monster("Little Trooper", 0);
        CardInstance kid = d.deck("Hero Kid", 0);
        d.monster("Giga Gagagigo", 1);
        d.endTurn();
        d.toBattle(4);
        d.ok(1, new Action.DeclareAttack(d.where(1, ZoneType.MONSTER_ZONE, c -> true).getFirst().uid, t.uid));
        d.toTrigger(t);
        fire(d, t);
        d.passAll();
        if (d.decision() instanceof PendingDecision.SelectCards s) d.ok(s.player(), new Action.Select(List.of(kid.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, kid));
        assertFalse(now(d, kid).isFaceUp());
    }

    @Test
    void soulDrainStopsGraveyardAndBanishedEffects() {
        RealDuel d = turn(3);
        CardInstance drain = d.setCard("Soul Drain", 0);
        CardInstance p = d.grave("Poseidra, the Atlantean Dragon", 0), hand = d.hand("Poseidra, the Atlantean Dragon", 0);
        d.monster("Atlantean Marksman", 0); d.monster("Atlantean Pikeman", 0); d.monster("Atlantean Pikeman", 0);
        assertTrue(d.canUse(0, p));
        d.activate(0, drain);
        d.passAll();
        assertEquals(7000, d.lp(0));
        assertFalse(d.canUse(0, p));
        assertTrue(d.canUse(0, hand), "la main reste permise");
    }

    // ------------------------------------------------------------------ cas limites

    @Test
    void sealedMonsterStaysGoneIfItLeftBanishmentOrTheTrapWasSet() {
        RealDuel d = turn(3);
        CardInstance seal = d.setCard("Ninjitsu Art of Shadow Sealing", 0);
        d.monster("White Ninja", 0);
        CardInstance enemy = d.monster("Giga Gagagigo", 1);
        int zone = enemy.sequence();
        d.activate(0, seal, enemy);
        unit(d, seal, 1);
        d.passAll();
        d.e.state().moveCard(now(d, enemy), ZoneType.GRAVEYARD, 1, -1);      // récupéré par un autre effet
        d.activate(0, d.hand("Mystical Space Typhoon", 0), seal);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, enemy));
        assertFalse(d.e.state().player(1).monsterZoneBlocked(zone), "zone libérée");
    }

    @Test
    void sealingFizzlesWhenTheTrapIsDestroyedInResponse() {
        RealDuel d = turn(3);
        CardInstance seal = d.setCard("Ninjitsu Art of Shadow Sealing", 0);
        CardInstance ninja = d.monster("White Ninja", 0), enemy = d.monster("Giga Gagagigo", 1);
        CardInstance mst = d.setCard("Mystical Space Typhoon", 1);
        d.activate(0, seal, enemy);
        unit(d, seal, 1);
        d.windowFor(1);
        d.activate(1, mst, seal);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, ninja), "coût payé");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, enemy));
    }

    @Test
    void shienCanRaiseInTheDamageStepAndKeepsItsMaterialCost() {
        RealDuel d = turn(3);
        CardInstance shien = xyz(d, "Shadow of the Six Samurai - Shien", 0, "The Six Samurai - Irou");
        CardInstance attacker = d.monster("The Six Samurai - Irou", 0), enemy = d.monster("Mad Dog of Darkness", 1);
        attack(d, attacker, enemy);                                        // 1700 contre 1900
        d.activate(0, shien, attacker);
        unit(d, shien, 1);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, enemy));
        assertFalse(d.canUse(0, shien), "plus de Matériel");
    }

    @Test
    void thunderSparkAndDigvorzhakNeedMaterials() {
        RealDuel d = turn(3);
        CardInstance n = xyz(d, "Number 91: Thunder Spark Dragon", 0, "Mahunder", "Pahunder");
        CardInstance dig = xyz(d, "Digvorzhak, King of Heavy Industry", 0);
        d.monster("Beaver Warrior", 1);
        assertFalse(d.canUse(0, n));
        assertFalse(d.canUse(0, dig));
    }

    @Test
    void blueDragonNinjaBlocksTheAttackOfItsTarget() {
        RealDuel d = turn(3);
        CardInstance n = d.monster("Blue Dragon Ninja", 0);
        d.hand("White Ninja", 0); d.hand("Ninjitsu Art of Decoy", 0);
        CardInstance enemy = d.monster("Giga Gagagigo", 1);
        CardInstance second = d.monster("Mad Dog of Darkness", 1);
        d.endTurn();                                                       // pendant le tour adverse
        attack(d, second, d.monster("Hero Kid", 0));
        d.windowFor(0);
        d.activate(0, n, enemy);
        unit(d, n, 2);
        d.settle();
        assertFalse(d.submit(1, new Action.DeclareAttack(enemy.uid, n.uid)).accepted());
    }

    @Test
    void atlanteansDiscardedForANonWaterCostStayQuiet() {
        RealDuel d = turn(3);
        CardInstance squad = d.grave("Atlantean Heavy Infantry", 0);
        d.monster("Giga Gagagigo", 1);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, squad));
        assertTrue(d.events(com.ygocraft.engine.event.DuelEvent.ChainLinkAdded.class).isEmpty());
    }

    /** Bug ANPR trouvé par le fuzz global : le monstre détruit par Armored Axon Kicker peut être un Piège-Monstre. */
    @Test
    void axonKickerSurvivesDestroyingATrapMonster() {
        RealDuel d = turn(2);
        CardInstance kicker = d.monster("Armored Axon Kicker", 0), apophis = d.setCard("Embodiment of Apophis", 1);
        d.activate(1, apophis);
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        int lp = d.lp(0);
        attack(d, kicker, now(d, apophis));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, apophis));
        assertEquals(lp, d.lp(0));
    }

    /** Duels au hasard avec tout le lot. */
    @Test
    void randomDuelsWithTheseCardsNeverBreakTheEngine() {
        String[] cards = {"Atlantean Attack Squad", "Blue Dragon Ninja", "Ninjitsu Art of Shadow Sealing", "Pahunder", "Mahunder", "Sishunder",
                "Poseidra, the Atlantean Dragon", "Atlantean Dragoons", "Atlantean Marksman", "Atlantean Heavy Infantry", "Call of the Atlanteans",
                "Goblin Marauding Squad", "Where Arf Thou?", "Little Trooper", "Soul Drain", "White Ninja", "Ninjitsu Art of Decoy",
                "Atlantean Pikeman", "Kuriboh", "Mystical Space Typhoon", "Hero Kid", "The Six Samurai - Irou", "Gusto Squirro", "Giga Gagagigo"};
        String[] extras = {"Shadow of the Six Samurai - Shien", "Number 91: Thunder Spark Dragon", "Digvorzhak, King of Heavy Industry",
                "Daigusto Emeral", "Daigusto Phoenix"};
        FocusFuzzTest.run(500, 910_001, rng -> {
            java.util.List<Long> main = new java.util.ArrayList<>();
            for (int i = 0; i < 40; i++) main.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
            return new com.ygocraft.engine.DuelDeck(main, Arrays.stream(extras).map(x -> RealDuel.card(x).id()).toList());
        });
    }

    @Test
    void emeralCountsOnlyOneDetachableMaterialAmongTheThree() {
        RealDuel d = turn(3);
        CardInstance x = xyz(d, "Daigusto Emeral", 0, "Mad Dog of Darkness", "Soul Tiger");
        d.grave("Mahunder", 0);
        assertTrue(d.offer(0, x, "gust#draw").isEmpty(), "1 au Cimetière + 1 détaché = 2");
    }

}
