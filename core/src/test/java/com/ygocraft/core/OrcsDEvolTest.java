package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** ORCS / GAOV, lot D : les « Evoltile » et « Evolsaur ». */
class OrcsDEvolTest {
    /** Passe tout et répond aux questions : les cartes {@code picks} d'abord, sinon le premier choix (position : Attaque). */
    static void done(RealDuel d, CardInstance... picks) {
        var wanted = new java.util.ArrayList<>(java.util.Arrays.stream(picks).map(x -> x.uid).toList());
        for (int i = 0; i < 40; i++) {
            d.passAll();
            if (!(d.decision() instanceof PendingDecision.SelectCards q)) break;
            var chosen = new java.util.ArrayList<>(wanted.stream().filter(q.candidates()::contains).limit(q.max()).toList());
            if (!q.promptKey().endsWith("position")) wanted.removeAll(chosen);
            else chosen.clear();
            while (chosen.size() < q.min()) chosen.add(q.candidates().stream().filter(u -> !chosen.contains(u)).findFirst().orElseThrow());
            d.ok(q.player(), new Action.Select(chosen));
        }
        assertTrue(wanted.isEmpty(), () -> "jamais demandé : " + wanted);
    }

    /** Activation de Evo-Force : Sacrifie {@code tile} et Invoque {@code saur} du Deck « par l'effet d'un Evoltile ». */
    private static void force(RealDuel d, CardInstance tile, CardInstance saur) {
        CardInstance force = d.hand("Evo-Force", 0);
        d.activate(0, force);
        done(d, tile, saur);
    }

    @Test
    void pleuroCallsASaurWhenDestroyedInBattleAndByEffect() {
        RealDuel d = turn(2);
        CardInstance pleuro = d.monster("Evoltile Pleuro", 0), saur = d.hand("Evolsaur Diplo", 0);
        attack(d, d.monster("Beaver Warrior", 1), pleuro);
        fire(d, pleuro);
        done(d, saur);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, saur));

        d = turn(1);
        pleuro = d.monster("Evoltile Pleuro", 0);
        saur = d.hand("Evolsaur Diplo", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        fire(d, pleuro);
        done(d, saur);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, saur));
    }

    @Test
    void pleuroStaysQuietWhenTributedOrDiscarded() {
        RealDuel d = turn(1);
        CardInstance pleuro = d.monster("Evoltile Pleuro", 0), saur = d.deck("Evolsaur Diplo", 0);
        d.hand("Evolsaur Pelta", 0);
        force(d, pleuro, saur);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, pleuro));
        assertTrue(d.where(0, ZoneType.MONSTER_ZONE, c -> c.data.name().equals("Evolsaur Pelta")).isEmpty());
    }

    @Test
    void casinerioBringsATwinPairThatIsNegatedAndBanished() {
        RealDuel d = turn(2);
        d.advanceTo(3, Phase.MAIN1);
        CardInstance casinerio = d.monster("Evoltile Casinerio", 0), victim = d.monster("Mystical Elf", 1);
        CardInstance a = d.deck("Evolsaur Cerato", 0), b = d.deck("Evolsaur Cerato", 0);
        d.deck("Evolsaur Diplo", 0);                                  // seul de son nom : jamais proposé
        attack(d, casinerio, victim);
        d.passAll();
        d.ok(0, new Action.NextPhase());                              // End Step de la Battle Phase
        fire(d, casinerio);
        done(d, a);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, casinerio), "Sacrifié");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
        assertTrue(d.e.effectiveAtk(now(d, a)) == 1900, "effets annulés : pas de +200");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.BANISHED, zone(d, a));
        assertEquals(ZoneType.BANISHED, zone(d, b));
    }

    @Test
    void casinerioNeedsAKillAndATwin() {
        RealDuel d = turn(3);
        CardInstance casinerio = d.monster("Evoltile Casinerio", 0);
        d.deck("Evolsaur Cerato", 0);
        d.deck("Evolsaur Cerato", 0);
        attack(d, casinerio, null);                                   // attaque directe : rien détruit
        d.passAll();
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, casinerio));
    }

    @Test
    void eliasChainsAnotherDinosaurOnlyWhenEvolved() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance tile = d.monster("Evoltile Gephyro", 0), elias = d.deck("Evolsaur Elias", 0);
        CardInstance extra = d.hand("Evolsaur Diplo", 0);
        force(d, tile, elias);
        fire(d, now(d, elias));
        done(d, extra);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, extra));

        d = turn(1);
        emptyHand(d, 0);
        d.hand("Evolsaur Diplo", 0);
        elias = d.hand("Evolsaur Elias", 0);
        d.e.state().moveCard(elias, ZoneType.GRAVEYARD, 0, -1);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.activate(0, reborn, elias);
        d.settle();
        assertEquals(1, d.where(0, ZoneType.HAND, c -> c.data.name().equals("Evolsaur Diplo")).size(), "pas évolué : rien");
    }

    @Test
    void teriasLosesAtkOnlyWhenEvolved() {
        RealDuel d = turn(1);
        CardInstance tile = d.monster("Evoltile Gephyro", 0), terias = d.deck("Evolsaur Terias", 0);
        force(d, tile, terias);
        d.settle();
        assertEquals(1900, d.atk(terias));
        assertEquals(2400, d.atk(d.monster("Evolsaur Terias", 0)));
    }

    @Test
    void evoForceSummonsFromDeckAsIfByAnEvoltile() {
        RealDuel d = turn(1);
        CardInstance forceCard = d.hand("Evo-Force", 0);
        d.deck("Evolsaur Terias", 0);
        assertFalse(d.canUse(0, forceCard), "pas d'Evoltile à Sacrifier");
        CardInstance tile = d.monster("Evoltile Gephyro", 0), saur = d.where(0, ZoneType.DECK, c -> c.data.name().equals("Evolsaur Terias")).get(0);
        d.activate(0, forceCard);
        done(d, tile, saur);
        d.settle();
        assertEquals(1900, d.atk(saur), "Terias voit l'effet Evoltile");
    }

    @Test
    void evoBranchSwapsAReptileForAFaceDownEvoltile() {
        RealDuel d = turn(1);
        CardInstance tile = d.monster("Evoltile Gephyro", 0), next = d.deck("Evoltile Westlo", 0);
        CardInstance branch = d.setCard("Evo-Branch", 0);
        CardInstance beaver = d.monster("Beaver Warrior", 0);
        assertFalse(d.offer(0, branch).orElseThrow().targetCandidates().contains(beaver.uid), "pas un Reptile");
        d.activate(0, branch, tile);
        done(d, next);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, tile));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, next));
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, now(d, next).position());
    }

    @Test
    void najashoHatchesWhenTributedForATributeSummonOrCost() {
        RealDuel d = turn(1);
        CardInstance najasho = d.monster("Evoltile Najasho", 0), saur = d.deck("Evolsaur Terias", 0);
        CardInstance big = d.hand("Summoned Skull", 0);
        normal(d, 0, big, najasho);
        fire(d, najasho);
        done(d, saur);
        d.settle();
        assertEquals(1900, d.atk(saur), "Invoqué par l'effet d'un Evoltile");
    }

    @Test
    void najashoIgnoresBeingDestroyed() {
        RealDuel d = turn(1);
        d.deck("Evolsaur Terias", 0);
        d.monster("Evoltile Najasho", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(0, d.where(0, ZoneType.MONSTER_ZONE, c -> true).size());
    }

    @Test
    void evoInstantTributesAReptile() {
        RealDuel d = turn(1);
        CardInstance instant = d.setCard("Evo-Instant", 0), saur = d.deck("Evolsaur Diplo", 0);
        d.monster("Beaver Warrior", 0);
        assertFalse(d.canUse(0, instant));
        CardInstance tile = d.monster("Evoltile Gephyro", 0);
        d.activate(0, instant);
        done(d, tile, saur);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, saur));
        assertEquals(ZoneType.GRAVEYARD, zone(d, tile));
    }

    @Test
    void lagosuchoBuriesASaurOnNormalSummonAndHatchesWhenFlipped() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance lago = d.hand("Evoltile Lagosucho", 0), saur = d.deck("Evolsaur Diplo", 0);
        normal(d, 0, lago);
        fire(d, lago);
        done(d, saur);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, saur));

        d = turn(2);
        lago = d.monster("Evoltile Lagosucho", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance tile = d.deck("Evoltile Gephyro", 0);
        attack(d, d.monster("Summoned Skull", 1), lago);
        d.passAll();
        fire(d, lago);
        done(d, tile);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, tile));
    }

    @Test
    void darwinoRaisesALevelByOneOrTwo() {
        for (int option : new int[]{0, 1}) {
            RealDuel d = turn(1);
            CardInstance tile = d.monster("Evoltile Gephyro", 0), darwino = d.deck("Evolsaur Darwino", 0);
            CardInstance beaver = d.monster("Beaver Warrior", 1);
            force(d, tile, darwino);
            fire(d, now(d, darwino), beaver);
            d.passAll();
            option(d, option);
            d.settle();
            assertEquals(5 + option, d.e.effectiveLevel(now(d, beaver)));
            d.endTurn();
            assertEquals(5 + option, d.e.effectiveLevel(now(d, beaver)), "permanent");
        }
    }

    @Test
    void evoDiversitySearchesOncePerTurnByName() {
        RealDuel d = turn(1);
        CardInstance first = d.hand("Evo-Diversity", 0), second = d.hand("Evo-Diversity", 0);
        assertFalse(d.canUse(0, first), "rien à chercher");
        CardInstance tile = d.deck("Evoltile Gephyro", 0), saur = d.deck("Evolsaur Diplo", 0);
        d.activate(0, first);
        done(d, saur);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, saur));
        assertFalse(d.canUse(0, second), "un seul par tour");
        assertEquals(ZoneType.DECK, zone(d, tile));
    }

    @Test
    void evoPriceDestroysACardWhenAnEvoltileSummons() {
        RealDuel d = turn(1);
        CardInstance price = field(d, "Evo-Price", 0), tile = d.monster("Evoltile Gephyro", 0);
        CardInstance saur = d.deck("Evolsaur Diplo", 0), foe = d.monster("Beaver Warrior", 1);
        force(d, tile, saur);
        fire(d, price, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void evoPriceIgnoresOtherSpecialSummons() {
        RealDuel d = turn(1);
        field(d, "Evo-Price", 0);
        CardInstance foe = d.monster("Beaver Warrior", 1), dead = d.grave("Summoned Skull", 0);
        d.activate(0, d.hand("Monster Reborn", 0), dead);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe));
    }

    @Test
    void elgineroDrawsThenSwapsADinosaurForAnEvoltile() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance elginero = d.monster("Evoltile Elginero", 0), dino = d.hand("Evolsaur Diplo", 0);
        CardInstance tile = d.deck("Evoltile Gephyro", 0), big = d.hand("Summoned Skull", 0);
        int deckSize = d.e.state().player(0).deck().size();
        normal(d, 0, big, elginero);
        d.settleOneForTest();
        done(d, dino, tile);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, tile));
        assertEquals(1, d.where(0, ZoneType.DECK, c -> c.data.name().equals("Evolsaur Diplo")).size());
        assertEquals(deckSize - 1, d.e.state().player(0).deck().size(), "pioche 1, rend 1, cherche 1");
    }

    @Test
    void elgineroDrawsEvenWithoutADinosaurAndOnlyWhenTributed() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance elginero = d.monster("Evoltile Elginero", 0), big = d.hand("Summoned Skull", 0);
        normal(d, 0, big, elginero);
        d.settle();
        assertEquals(1, d.handSize(0));

        d = turn(1);
        emptyHand(d, 0);
        d.monster("Evoltile Elginero", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(0, d.handSize(0));
    }
}
