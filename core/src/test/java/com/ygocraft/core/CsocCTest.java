package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Crossroads of Chaos, lot C : les Plantes. */
class CsocCTest {
    private static final String BEAVER = "Beaver Warrior";   // Guerrier-Bête 1200/1500

    private static List<CardInstance> named(RealDuel d, int p, String name) {
        return d.where(p, ZoneType.MONSTER_ZONE, c -> c.data.name().equals(name));
    }

    @Test
    void roseWarriorBurns300OnBattleDamage() {
        RealDuel d = turn(3);
        CardInstance rose = d.monster("Rose, Warrior of Revenge", 0);
        attack(d, rose, null);
        d.settle();
        assertEquals(8000 - 1600 - 300, d.lp(1));
    }

    @Test
    void nettlesAreSavedByAnotherPlant() {
        RealDuel d = turn(3);
        CardInstance nettles = d.monster("Nettles", 1);
        CardInstance fig = d.monster("Cursed Fig", 1, DEF);
        attack(d, d.monster("Summoned Skull", 0), nettles);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, nettles));
        assertEquals(ZoneType.GRAVEYARD, zone(d, fig));
    }

    @Test
    void cephalotusGrowsWhenAPlantGoesToTheGraveyard() {
        RealDuel d = turn(3);
        CardInstance giant = d.monster("Gigantic Cephalotus", 0);
        CardInstance fig = d.monster("Cursed Fig", 1);
        attack(d, giant, fig);
        d.settle();
        assertEquals(1850 + 200, d.atk(giant));
    }

    @Test
    void horseytailGivesATokenThatCostsACardWhenAPlantKillsIt() {
        RealDuel d = turn(3);
        CardInstance tail = d.monster("Horseytail", 0, DEF);
        d.hand(BEAVER, 0);
        attack(d, d.monster("Nettles", 0), null);                       // (joueur 0 attaque d'abord pour ouvrir la Battle Phase)
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        CardInstance skull = d.monster("Summoned Skull", 1);
        attack(d, skull, tail);
        d.settle();
        CardInstance token = named(d, 1, "Horseytail Token").getFirst();
        assertEquals(DEF, token.position());
        d.advanceTo(5, Phase.MAIN1);
        int hand = d.handSize(1);
        attack(d, d.monster("Gigantic Cephalotus", 0), token);
        d.settle();
        assertEquals(hand - 1, d.handSize(1));
    }

    @Test
    void botanicalGirlSearchesAWeakPlant() {
        RealDuel d = turn(3);
        CardInstance girl = d.monster("Botanical Girl", 1);
        CardInstance nettles = onDeck(d, "Nettles", 1);
        attack(d, d.monster("Summoned Skull", 0), girl);
        fire(d, girl);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.HAND, d.e.state().player(1).hand().stream().filter(c -> c.data == nettles.data).findFirst().orElseThrow().zone());
    }

    @Test
    void cursedFigLocksTwoSetCards() {
        RealDuel d = turn(3);
        CardInstance fig = d.monster("Cursed Fig", 1);
        CardInstance a = d.setCard("Bamboo Scrap", 0), b = d.setCard("Pollinosis", 0);
        d.monster("Nettles", 0);
        attack(d, d.monster("Summoned Skull", 0), fig);
        d.settle();
        assertFalse(d.canUse(0, a));
        assertFalse(d.canUse(0, b));
    }

    @Test
    void tytannialNegatesACardThatTargetsTheField() {
        RealDuel d = turn(3);
        CardInstance tytannial = d.monster("Tytannial, Princess of Camellias", 1);
        CardInstance fodder = d.monster("Nettles", 1);
        CardInstance storm = d.hand("Fragrance Storm", 0);
        d.activate(0, storm, fodder);
        if (d.decision() instanceof PendingDecision.RespondWindow w && w.player() == 0) d.ok(0, new Action.Pass());
        d.activate(1, tytannial);
        pick(d, fodder);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, storm));
        assertEquals(ZoneType.GRAVEYARD, zone(d, fodder));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, tytannial));
    }

    @Test
    void queenOfThornsTaxesNonPlantSummonsFromTheHand() {
        RealDuel d = turn(3);
        d.monster("Queen of Thorns", 1);
        CardInstance beaver = d.hand(BEAVER, 0);
        normal(d, 0, beaver);
        d.settle();
        assertEquals(7000, d.lp(0));
        d.advanceTo(5, Phase.MAIN1);
        normal(d, 0, d.hand("Nettles", 0));
        d.settle();
        assertEquals(7000, d.lp(0));
        d.advanceTo(7, Phase.MAIN1);
        d.e.state().setLifePoints(0, 1000);
        assertFalse(tryNormal(d, 0, d.hand(BEAVER, 0)), "pas assez de LP");
    }

    @Test
    void queenOfThornsNeedsPlantNonTuners() {
        RealDuel d = turn(3);
        CardInstance queen = extra(d, "Queen of Thorns", 0);
        CardInstance tuner = d.monster("Nettles", 0);                             // Syntoniseur Niveau 2
        d.monster(BEAVER, 0);                                                      // Niveau 4 non Plante : refusé
        assertTrue(d.e.synchroOptions(0).stream().noneMatch(o -> o.extraUid() == queen.uid));
        CardInstance plant = d.monster("Gigantic Cephalotus", 0);                  // Plante Niveau 4
        assertTrue(d.e.synchroOptions(0).stream().anyMatch(o -> o.extraUid() == queen.uid
                && o.materialUids().contains(tuner.uid) && o.materialUids().contains(plant.uid)));
    }

    @Test
    void seedOfDeceptionSummonsASmallPlant() {
        RealDuel d = turn(3);
        CardInstance seed = d.hand("Seed of Deception", 0), nettles = d.hand("Nettles", 0);
        d.activate(0, seed);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, nettles));
    }

    @Test
    void markOfTheRoseStealsExceptBetweenEndAndStandby() {
        RealDuel d = turn(3);
        CardInstance mark = d.hand("Mark of the Rose", 0), food = d.grave("Nettles", 0), beaver = d.monster(BEAVER, 1);
        d.activate(0, mark, beaver);
        if (d.decision() instanceof PendingDecision.SelectCards) pick(d, food);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, food));
        assertEquals(0, now(d, beaver).controller());
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1, now(d, beaver).controller());
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(0, now(d, beaver).controller());
    }

    @Test
    void blackGardenHalvesAtkAndGivesARoseToken() {
        RealDuel d = turn(3);
        CardInstance garden = d.hand("Black Garden", 0);
        d.activate(0, garden);
        d.settle();
        CardInstance beaver = d.hand(BEAVER, 0);
        normal(d, 0, beaver);
        d.settle();
        assertEquals(600, d.atk(beaver));
        assertEquals(800, d.atk(named(d, 1, "Rose Token").getFirst()));
        // récolte : le Jeton (800 ATK) est la seule Plante, on ranime un monstre de 800 ATK
        CardInstance elf = d.grave("Mystical Elf", 0);
        d.activate(0, garden, "bg_harvest", elf);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, garden));
        assertTrue(named(d, 1, "Rose Token").isEmpty());
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, elf));
    }

    @Test
    void miracleFertilizerRevivesAndDiesWithItsPlant() {
        RealDuel d = turn(3);
        CardInstance fertilizer = d.hand("Miracle Fertilizer", 0), nettles = d.grave("Nettles", 0);
        d.activate(0, fertilizer);
        d.settle();
        d.activate(0, fertilizer, "fert_revive", nettles);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, nettles));
        assertFalse(tryNormal(d, 0, d.hand(BEAVER, 0)));
        d.advanceTo(4, Phase.MAIN1);
        attack(d, d.monster("Summoned Skull", 1), now(d, nettles));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, fertilizer));
    }

    @Test
    void fragranceStormDrawsAgainOnAPlant() {
        RealDuel d = turn(3);
        CardInstance storm = d.hand("Fragrance Storm", 0), target = d.monster("Nettles", 0);
        onDeck(d, "Cursed Fig", 0);
        var player = d.e.state().player(0);                                       // vide le Deck jusqu'à la Figue (deck() est une copie)
        while (!player.deck().getFirst().data.name().equals("Cursed Fig"))
            d.e.state().moveCard(player.deck().getFirst(), ZoneType.BANISHED, 0, -1);
        onDeck(d, BEAVER, 0);
        int hand = d.handSize(0) - 1;                                              // sans la Magie
        d.activate(0, storm, target);
        d.settle();                                                                // répond « Oui » (1er choix)
        assertEquals(hand + 2, d.handSize(0));
        assertEquals(ZoneType.GRAVEYARD, zone(d, target));
    }

    @Test
    void worldTreeCountsDestroyedPlantsAndSpendsThem() {
        RealDuel d = turn(3);
        CardInstance tree = d.hand("The World Tree", 0);
        d.activate(0, tree);
        d.settle();
        CardInstance fig = d.monster("Cursed Fig", 0);
        CardInstance mine = d.monster("Nettles", 0);
        attack(d, mine, d.monster("Summoned Skull", 1));                          // Nettles : la Figue meurt à sa place
        d.settle();
        assertEquals(1, d.e.viewFor(0).markersOf(tree.uid).getFirst().value());
        assertNotNull(fig);
        d.ok(0, new Action.NextPhase());
        d.settle();
        d.activate(0, tree, "tree_boost", mine);
        d.settle();
        assertEquals(1200 + 400, d.atk(mine));
    }

    @Test
    void worldTreeCountsADestroyedPlantToken() {
        RealDuel d = turn(3);
        CardInstance tree = d.hand("The World Tree", 0);
        d.activate(0, tree);
        d.settle();
        CardInstance trap = d.setCard("Bamboo Scrap", 0), food = d.monster("Nettles", 0);
        d.activate(0, trap);
        pickIfAsked(d, food);
        d.settle();
        assertTrue(d.e.viewFor(0).markersOf(tree.uid).isEmpty(), "Sacrifier n'est pas détruire");
        attack(d, d.monster("Summoned Skull", 0), named(d, 1, "Plant Token").getFirst());
        d.settle();
        assertEquals(1, d.e.viewFor(0).markersOf(tree.uid).getFirst().value());
    }

    @Test
    void pollinosisNegatesASummon() {
        RealDuel d = turn(4);
        CardInstance trap = d.setCard("Pollinosis", 0), food = d.monster("Nettles", 0);
        CardInstance beaver = d.hand(BEAVER, 1);
        normal(d, 1, beaver);
        d.untilOffered(0, trap);
        d.activate(0, trap);
        pickIfAsked(d, food);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, beaver));
        assertEquals(ZoneType.GRAVEYARD, zone(d, food));
    }

    private static void pickIfAsked(RealDuel d, CardInstance c) {
        if (d.decision() instanceof PendingDecision.SelectCards) pick(d, c);
    }

    @Test
    void bambooScrapGivesTwoTokensToTheOpponent() {
        RealDuel d = turn(3);
        CardInstance trap = d.setCard("Bamboo Scrap", 0), food = d.monster("Nettles", 0);
        d.activate(0, trap);
        pickIfAsked(d, food);
        d.settle();
        assertEquals(2, named(d, 1, "Plant Token").size());
    }

    @Test
    void plantFoodChainEquipsAndRevivesWhenDestroyed() {
        RealDuel d = turn(3);
        CardInstance trap = d.setCard("Plant Food Chain", 0), target = d.monster("Nettles", 0), grave = d.grave("Cursed Fig", 0);
        d.activate(0, trap, target);
        d.settle();
        assertEquals(1700, d.atk(target));
        // détruite par un effet : un Typhon
        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, trap);
        d.passAll();
        fire(d, trap, grave);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, grave));
    }

    @Test
    void botanicalLionGrowsAndCannotBeStolen() {
        RealDuel d = turn(3);
        CardInstance lion = d.monster("Botanical Lion", 0);
        d.monster("Nettles", 0);
        assertEquals(1600 + 600, d.atk(lion));
        CardInstance theirs = d.monster("Botanical Lion", 1);
        CardInstance mark = d.hand("Mark of the Rose", 0);
        d.grave("Nettles", 0);
        d.activate(0, mark, theirs);
        d.settle();
        assertEquals(1, now(d, theirs).controller());
    }

    @Test
    void copyPlantTakesTheLevel() {
        RealDuel d = turn(3);
        CardInstance queen = extra(d, "Queen of Thorns", 0);
        CardInstance copy = d.monster("Copy Plant", 0), girl = d.monster("Botanical Girl", 0);   // Niveaux 1 et 3
        assertTrue(d.e.synchroOptions(0).stream().noneMatch(o -> o.extraUid() == queen.uid));
        d.activate(0, copy, girl);
        d.settle();
        assertTrue(d.e.synchroOptions(0).stream().anyMatch(o -> o.extraUid() == queen.uid));          // 3 + 3 = 6
    }

    @Test
    void randomPlayersUseThePlants() {
        String[] names = {"Rose, Warrior of Revenge", "Nettles", "Gigantic Cephalotus", "Horseytail", "Botanical Girl", "Cursed Fig",
                "Tytannial, Princess of Camellias", "Seed of Deception", "Mark of the Rose", "Black Garden", "Miracle Fertilizer",
                "Fragrance Storm", "The World Tree", "Pollinosis", "Plant Food Chain", "Bamboo Scrap", "Botanical Lion", "Copy Plant",
                "Mystical Space Typhoon"};
        List<Long> extra = new ArrayList<>(java.util.Collections.nCopies(3, RealDuel.card("Queen of Thorns").id()));
        FocusFuzzTest.run(Integer.getInteger("ygocraft.fuzz.csocc", 40), 930_001, rng -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(names[rng.nextInt(names.length)]).id());
            return new DuelDeck(ids, extra);
        });
    }
}
