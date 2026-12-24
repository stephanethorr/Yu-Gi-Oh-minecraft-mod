package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static com.ygocraft.engine.effect.EffectContext.A_COUNTER;
import static org.junit.jupiter.api.Assertions.*;

/** Crimson Crisis, lot E. */
class CrmsETest {
    private static boolean tryAttack(RealDuel d, CardInstance a, CardInstance t) {
        return d.submit(d.e.state().turnPlayer(), new Action.DeclareAttack(a.uid, t == null ? Action.DeclareAttack.DIRECT : t.uid)).accepted();
    }

    // ---- Plantes

    @Test
    void twilightRoseKnightHidesPlantsFromAttacksAndCallsAPlant() {
        RealDuel d = turn(3);
        CardInstance knight = d.hand("Twilight Rose Knight", 0), plant = d.hand("Hedge Guard", 0), big = d.hand("Rose Tentacles", 0);
        normal(d, 0, knight);
        fire(d, knight);
        d.passAll();
        pick(d, plant);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, plant));
        assertEquals(ZoneType.HAND, zone(d, big), "Niveau 6 : non");
        d.advanceTo(4, Phase.MAIN1);
        CardInstance foe = d.monster("Jinzo", 1);
        d.toBattle(4);
        assertFalse(tryAttack(d, foe, plant), "Plante protégée");
        assertFalse(tryAttack(d, foe, null), "pas d'attaque directe pour autant");
        assertTrue(tryAttack(d, foe, knight));
    }

    @Test
    void twilightRoseKnightSpecialSummonDoesNotTrigger() {
        RealDuel d = turn(3);
        CardInstance knight = d.grave("Twilight Rose Knight", 0);
        d.hand("Hedge Guard", 0);
        d.activate(0, d.hand("Monster Reborn", 0), knight);
        d.passAll();
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger);
    }

    @Test
    void seedCannonCountsPlantSummonsAndFires() {
        RealDuel d = turn(3);
        CardInstance cannon = d.setCard("Seed Cannon", 0);
        d.activate(0, cannon);
        d.settle();
        CardInstance thorn = d.monster("Evil Thorn", 0);
        CardInstance two = d.deck("Evil Thorn", 0), three = d.deck("Evil Thorn", 0);
        d.activate(0, thorn);
        d.passAll();
        pick(d, two, three);
        d.settle();
        assertEquals(800 * 0 + 8000 - 300, d.lp(1));
        assertEquals(1, d.e.viewFor(0).markersOf(cannon.uid).stream().mapToInt(m -> m.value()).sum(),
                "2 Plantes en même temps : 1 compteur");
        normal(d, 0, d.hand("Hedge Guard", 0));
        d.settle();
        d.activate(0, cannon, "cannon");
        d.settle();
        assertEquals(8000 - 300 - 1000, d.lp(1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, cannon));
    }

    @Test
    void seedCannonCannotFireEmptyAndIgnoresOtherTypes() {
        RealDuel d = turn(3);
        CardInstance cannon = d.setCard("Seed Cannon", 0);
        d.activate(0, cannon);
        d.settle();
        normal(d, 0, d.hand("Beaver Warrior", 0));
        d.settle();
        assertTrue(d.offer(0, cannon, "cannon").isEmpty());
    }

    @Test
    void seedCannonStopsAtFiveCounters() {
        RealDuel d = turn(3);
        CardInstance cannon = d.setCard("Seed Cannon", 0);
        d.activate(0, cannon);
        d.settle();
        for (int i = 0; i < 6; i++) {
            if (i > 0) d.advanceTo(3 + 2 * i, Phase.MAIN1);
            normal(d, 0, d.hand("Evil Thorn", 0));
            d.settle();
            if (i >= 4) assertEquals(5, aCounters(d, cannon));
            d.activate(0, d.onField(0, "Evil Thorn"));
            d.passAll();
            if (d.decision() instanceof PendingDecision.SelectCards) d.ok(0, new Action.Select(List.of()));
            d.settle();
        }
        assertEquals(5, aCounters(d, cannon));
    }

    @Test
    void ancientRuinsMayTakeOneCounterFromTwoCards() {
        RealDuel d = turn(3);
        CardInstance one = d.setCard("Code A Ancient Ruins", 0), two = d.setCard("Code A Ancient Ruins", 0);
        d.activate(0, one);
        d.settle();
        d.activate(0, two);
        d.settle();
        CardInstance dead = d.grave("Alien Warrior", 0);
        d.monster("Alien Dog", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        d.activate(0, now(d, one), "revive_alien", dead);
        pick(d, one, two);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dead));
        assertEquals(0, aCounters(d, one) + aCounters(d, two));
    }

    @Test
    void superSolarNutrientGrowsAPlantAndTheyDieTogether() {
        RealDuel d = turn(3);
        CardInstance seed = d.monster("Phoenixian Seed", 0), nutrient = d.hand("Super Solar Nutrient", 0);
        CardInstance knight = d.deck("Lonefire Blossom", 0), big = d.deck("Rose Tentacles", 0);
        d.activate(0, nutrient);
        pick(d, seed);
        d.passAll();
        var s = (PendingDecision.SelectCards) d.decision();
        assertTrue(s.candidates().contains(knight.uid));
        assertFalse(s.candidates().contains(big.uid), "Niveau 6 > 2+3");
        d.ok(0, new Action.Select(List.of(knight.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, knight));
        d.activate(0, d.hand("Mystical Space Typhoon", 0), now(d, nutrient));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, knight));
    }

    @Test
    void superSolarNutrientLeavesWithItsMonster() {
        RealDuel d = turn(3);
        CardInstance seed = d.monster("Phoenixian Seed", 0), nutrient = d.hand("Super Solar Nutrient", 0);
        CardInstance blossom = d.hand("Lonefire Blossom", 0);
        d.activate(0, nutrient);
        pick(d, seed);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, blossom));
        d.activate(0, d.hand("Tribute to the Doomed", 0), now(d, blossom));
        pick(d, d.e.state().player(0).hand().getFirst());
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, nutrient));
    }

    @Test
    void verdantSanctuaryReplacesADestroyedInsectWithTheSameLevel() {
        RealDuel d = turn(3);
        CardInstance card = d.setCard("Verdant Sanctuary", 0);
        d.activate(0, card);
        d.settle();
        CardInstance foe = d.monster("Basic Insect", 1);
        CardInstance same = d.deck("Gokipon", 1), other = d.deck("Howling Insect", 1);
        d.activate(0, d.hand("Fissure", 0));
        d.toTrigger(card);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertEquals(1, t.player(), "le contrôleur du monstre détruit");
        d.ok(1, new Action.Activate(card.uid, "sanctuary", List.of()));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.HAND, zone(d, same));
        assertEquals(ZoneType.DECK, zone(d, other), "autre Niveau");
    }

    @Test
    void verdantSanctuaryIgnoresOtherTypesAndDiscards() {
        RealDuel d = turn(3);
        CardInstance card = d.setCard("Verdant Sanctuary", 0);
        d.activate(0, card);
        d.settle();
        d.monster("Beaver Warrior", 1);
        d.deck("Gokipon", 1);
        d.activate(0, d.hand("Fissure", 0));
        d.passAll();
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger);
    }

    @Test
    void ivyShacklesMakesPlantsOnYourTurnAndDrawsWhenTheOpponentBreaksIt() {
        RealDuel d = turn(3);
        CardInstance ivy = d.setCard("Ivy Shackles", 0);
        CardInstance foe = d.monster("La Jinn the Mystical Genie of the Lamp", 1), mine = d.monster("Beaver Warrior", 0);
        d.activate(0, ivy);
        d.settle();
        CardInstance wall = d.setCard("Wall of Thorns", 0);
        assertEquals(com.ygocraft.engine.card.MonsterRace.PLANT, raceOnView(d, foe));
        assertNotEquals(com.ygocraft.engine.card.MonsterRace.PLANT, raceOnView(d, mine));
        d.advanceTo(4, Phase.MAIN1);
        assertNotEquals(com.ygocraft.engine.card.MonsterRace.PLANT, raceOnView(d, foe), "seulement pendant votre tour");
        int hand = d.handSize(0);
        d.activate(1, d.hand("Mystical Space Typhoon", 1), now(d, ivy));
        d.settle();
        assertEquals(hand + 1, d.handSize(0));
        assertNotNull(wall);
    }

    /** Type vu par les effets : Thorn of Malice n'équipe qu'une Plante. */
    private static com.ygocraft.engine.card.MonsterRace raceOnView(RealDuel d, CardInstance c) {
        CardInstance probe = d.hand("Thorn of Malice", d.e.state().turnPlayer());
        var offer = d.offer(d.e.state().turnPlayer(), probe);
        boolean plant = offer.isPresent() && offer.get().targetCandidates().contains(c.uid);
        d.e.state().moveCard(probe, ZoneType.GRAVEYARD, probe.owner, -1);
        return plant ? com.ygocraft.engine.card.MonsterRace.PLANT : now(d, c).data.monster().race();
    }

    @Test
    void ivyShacklesDrawsNothingWhenYouBreakItYourself() {
        RealDuel d = turn(3);
        CardInstance ivy = d.setCard("Ivy Shackles", 0);
        d.activate(0, ivy);
        d.settle();
        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        int hand = d.handSize(0);
        d.activate(0, mst, now(d, ivy));
        d.settle();
        assertEquals(hand - 1, d.handSize(0));
    }

    @Test
    void wallOfThornsSweepsAttackPositionMonsters() {
        RealDuel d = turn(2);
        CardInstance wall = d.setCard("Wall of Thorns", 0), plant = d.monster("Lonefire Blossom", 0);
        CardInstance foe = d.monster("La Jinn the Mystical Genie of the Lamp", 1), other = d.monster("Celtic Guardian", 1), hidden = d.monster("Mystical Elf", 1, DEF);
        attack(d, foe, plant);
        d.untilOffered(0, wall);
        d.activate(0, wall);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, hidden));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, plant));
    }

    @Test
    void wallOfThornsNeedsAPlantTarget() {
        RealDuel d = turn(2);
        CardInstance wall = d.setCard("Wall of Thorns", 0), beaver = d.monster("Beaver Warrior", 0);
        d.monster("Lonefire Blossom", 0);
        attack(d, d.monster("La Jinn the Mystical Genie of the Lamp", 1), beaver);
        assertFalse(d.canUse(0, wall));
    }

    // ---- Bêtes Gladiateurs

    @Test
    void samniteSearchesOnlyWhenSummonedByAGladiatorAndSwapsOut() {
        RealDuel d = turn(3);
        CardInstance s = d.monster("Gladiator Beast Samnite", 0), foe = d.monster("Mystical Elf", 1), halberd = d.deck("Gladiator Beast's Battle Halberd", 0);
        CardInstance next = d.deck("Gladiator Beast Laquari", 0), twin = d.deck("Gladiator Beast Samnite", 0);
        attack(d, s, foe);
        d.settle();
        assertEquals(ZoneType.DECK, zone(d, halberd), "pas Invoqué par un Gladiator Beast : pas de recherche");
        d.toTrigger(s);
        d.ok(0, new Action.Activate(s.uid, "swap", List.of()));
        d.passAll();
        var sel = (PendingDecision.SelectCards) d.decision();
        assertTrue(sel.candidates().contains(next.uid));
        assertFalse(sel.candidates().contains(twin.uid), "sauf Samnite");
        d.ok(0, new Action.Select(List.of(next.uid)));
        d.settle();
        assertNotNull(d.onField(0, "Gladiator Beast Laquari"));
    }

    @Test
    void samniteSummonedByAGladiatorSearchesAGladiatorCard() {
        RealDuel d = turn(3);
        CardInstance first = d.monster("Gladiator Beast Andal", 0);
        CardInstance retiari = d.monster("Gladiator Beast Laquari", 0), s = d.deck("Gladiator Beast Samnite", 0);
        CardInstance foe = d.monster("Mystical Elf", 1), halberd = d.deck("Gladiator Beast's Battle Halberd", 0);
        CardInstance wall = d.monster("Kuriboh", 1);
        attack(d, retiari, wall);
        d.toTrigger(retiari);
        d.ok(0, new Action.Activate(retiari.uid, "swap", List.of()));
        d.passAll();
        pick(d, s);
        d.settle();
        d.advanceTo(5, Phase.MAIN1);
        CardInstance summoned = d.onField(0, "Gladiator Beast Samnite");
        attack(d, summoned, foe);
        d.toTrigger(summoned);
        d.ok(0, new Action.Activate(summoned.uid, "spoils", List.of()));
        d.passAll();
        pick(d, halberd);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, halberd));
        assertNotNull(first);
    }

    @Test
    void indomitableGladiatorBeastBoostsThenComesBackFromTheGraveyard() {
        RealDuel d = turn(3);
        CardInstance card = d.hand("Indomitable Gladiator Beast", 0), andal = d.monster("Gladiator Beast Andal", 0);
        CardInstance beaver = d.monster("Beaver Warrior", 0);
        assertFalse(d.offer(0, card).orElseThrow().targetCandidates().contains(beaver.uid));
        d.activate(0, card, andal);
        d.settle();
        assertEquals(2400, d.atk(andal));
        assertTrue(d.offer(0, now(d, card), "grave_recover").isEmpty(), "pas de cartes à rendre");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1900, d.atk(andal));
        d.advanceTo(5, Phase.MAIN1);
        CardInstance a = d.grave("Gladiator Beast Laquari", 0), b = d.grave("Gladiator Beast Darius", 0);
        d.activate(0, now(d, card), "grave_recover");
        pick(d, a, b);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, card));
        assertTrue(d.e.state().player(0).deck().stream().anyMatch(c -> c.data.name().equals("Gladiator Beast Laquari")));
    }

    @Test
    void trojanGladiatorBeastGivesAGladiatorToTheOpponentAndDraws() {
        RealDuel d = turn(3);
        CardInstance trojan = d.setCard("Trojan Gladiator Beast", 0), andal = d.hand("Gladiator Beast Andal", 0);
        int deck = d.e.state().player(0).deck().size();
        d.activate(0, trojan);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, andal));
        assertEquals(1, now(d, andal).controller());
        assertEquals(deck - 1, d.e.state().player(0).deck().size());
    }

    @Test
    void trojanGladiatorBeastNeedsAGladiatorInHandAndAFreeZone() {
        RealDuel d = turn(3);
        CardInstance trojan = d.setCard("Trojan Gladiator Beast", 0);
        assertFalse(d.canUse(0, trojan));
        d.hand("Gladiator Beast Andal", 0);
        for (int i = 0; i < 5; i++) d.monster("Beaver Warrior", 1);
        assertFalse(d.canUse(0, trojan));
    }

    // ---- Grenouilles

    @Test
    void dupeFrogIsDesFrogDrawsTheAttacksAndFetchesAFrog() {
        RealDuel d = turn(2);
        CardInstance dupe = d.monster("Dupe Frog", 0, DEF), other = d.monster("Beaver Warrior", 0);
        CardInstance foe = d.monster("Jinzo", 1), flip = d.deck("Flip Flop Frog", 0), dupe2 = d.deck("Dupe Frog", 0);
        assertEquals("Des Frog", com.ygocraft.engine.effect.Filters.nameOf(dupe));
        d.toBattle(2);
        assertFalse(tryAttack(d, foe, other));
        assertFalse(tryAttack(d, foe, null));
        assertTrue(tryAttack(d, foe, dupe));
        d.toTrigger(dupe);
        d.ok(0, new Action.Activate(dupe.uid, "call", List.of()));
        d.passAll();
        var s = (PendingDecision.SelectCards) d.decision();
        assertFalse(s.candidates().contains(dupe2.uid) || s.candidates().contains(dupe.uid));
        d.ok(0, new Action.Select(List.of(flip.uid)));
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, flip));
    }

    @Test
    void twoDupeFrogsCannotBeAttacked() {
        RealDuel d = turn(2);
        CardInstance a = d.monster("Dupe Frog", 0), b = d.monster("Dupe Frog", 0), foe = d.monster("Jinzo", 1);
        d.toBattle(2);
        assertFalse(tryAttack(d, foe, a) || tryAttack(d, foe, b) || tryAttack(d, foe, null));
    }

    @Test
    void flipFlopFrogHidesOncePerTurnThenBouncesOneMonsterPerFrog() {
        RealDuel d = turn(3);
        CardInstance flip = d.monster("Flip Flop Frog", 0), submarine = d.monster("Submarine Frog", 0);
        CardInstance a = d.monster("Jinzo", 1), b = d.monster("Celtic Guardian", 1), c = d.monster("Mystical Elf", 1);
        d.activate(0, flip);
        d.settle();
        assertEquals(DOWN, now(d, flip).position());
        assertTrue(d.offer(0, flip).isEmpty(), "une fois par tour");
        d.advanceTo(5, Phase.MAIN1);
        d.ok(0, new Action.FlipSummon(flip.uid));
        d.toTrigger(flip);
        d.ok(0, new Action.Activate(flip.uid, "splash", List.of()));
        d.passAll();
        assertEquals(2, ((PendingDecision.SelectCards) d.decision()).max(), "2 Grenouilles face recto");
        pick(d, a, b);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, a));
        assertEquals(ZoneType.HAND, zone(d, b));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, c));
        assertNotNull(submarine);
    }

    @Test
    void submarineFrogPierces() {
        RealDuel d = turn(3);
        CardInstance frog = d.monster("Submarine Frog", 0), wall = d.monster("Petit Moth", 1, DEF);
        attack(d, frog, wall);
        d.settle();
        assertEquals(8000 - (1200 - 200), d.lp(1));
    }

    // ---- Aliens

    private static int aCounters(RealDuel d, CardInstance c) {
        return d.e.viewFor(0).markersOf(c.uid).stream().mapToInt(m -> m.value()).sum();
    }

    @Test
    void ancientRuinsCollectsCountersAndRevivesAnAlien() {
        RealDuel d = turn(3);
        CardInstance ruins = d.setCard("Code A Ancient Ruins", 0);
        d.activate(0, ruins);
        d.settle();
        CardInstance dead = d.grave("Alien Warrior", 0);
        assertTrue(d.offer(0, now(d, ruins), "revive_alien").isEmpty());
        d.monster("Alien Dog", 0);
        d.monster("Alien Kid", 1);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(1, aCounters(d, ruins), "détruits en même temps : 1 compteur");
        d.monster("Alien Dog", 1);
        d.activate(0, d.hand("Fissure", 0));
        d.settle();
        assertEquals(2, aCounters(d, ruins));
        d.activate(0, now(d, ruins), "revive_alien", dead);
        pick(d, ruins);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dead));
        assertEquals(0, aCounters(d, ruins));
    }

    @Test
    void mysteriousTriangleTradesAMarkedMonsterForAFleetingAlien() {
        RealDuel d = turn(3);
        CardInstance tri = d.hand("Mysterious Triangle", 0), foe = d.monster("Jinzo", 1), clean = d.monster("Celtic Guardian", 1);
        CardInstance alien = d.deck("Alien Warrior", 0), small = d.deck("Alien Dog", 0);
        assertFalse(d.canUse(0, tri), "aucun Compteur A");
        CardInstance ruins = d.setCard("Code A Ancient Ruins", 0);
        d.activate(0, ruins);
        d.settle();
        CardInstance grey = d.monster("Alien Grey", 0, DOWN);
        d.ok(0, new Action.FlipSummon(grey.uid));
        d.toTrigger(grey);
        d.ok(0, new Action.Activate(grey.uid, ((PendingDecision.PlaceTrigger) d.decision()).trigger().effectKey(), List.of()));
        pick(d, foe);
        d.settle();
        assertFalse(d.offer(0, tri).orElseThrow().targetCandidates().contains(clean.uid));
        d.activate(0, tri, foe);
        d.passAll();
        var s = (PendingDecision.SelectCards) d.decision();
        assertFalse(s.candidates().contains(small.uid), "Niveau 4 seulement");
        d.ok(0, new Action.Select(List.of(alien.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, alien));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, alien), "détruit à la End Phase");
    }
}
