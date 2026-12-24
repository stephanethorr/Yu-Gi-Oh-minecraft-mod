package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Raging Battle, lot E. */
class RgbtETest {
    private static boolean tryAttack(RealDuel d, CardInstance a, CardInstance t) {
        return d.submit(d.e.state().turnPlayer(), new Action.DeclareAttack(a.uid, t == null ? Action.DeclareAttack.DIRECT : t.uid)).accepted();
    }

    @Test
    void phoenixianSeedBloomsIntoTheAmaryllis() {
        RealDuel d = turn(3);
        CardInstance seed = d.monster("Phoenixian Seed", 0), flower = d.hand("Phoenixian Cluster Amaryllis", 0);
        d.activate(0, seed);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, seed));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, flower));
    }

    @Test
    void phoenixianSeedNeedsTheAmaryllisInHandAndRebornCannotBringItBack() {
        RealDuel d = turn(3);
        CardInstance seed = d.monster("Phoenixian Seed", 0), flower = d.grave("Phoenixian Cluster Amaryllis", 0);
        assertFalse(d.canUse(0, seed));
        CardInstance reborn = d.hand("Monster Reborn", 0);
        var offer = d.offer(0, reborn);
        assertFalse(offer.isPresent() && offer.get().targetCandidates().contains(flower.uid));
    }

    @Test
    void amaryllisDiesAfterAttackingBurnsAndRisesAtTheEndPhase() {
        RealDuel d = turn(3);
        CardInstance flower = d.monster("Phoenixian Cluster Amaryllis", 0), seed = d.grave("Phoenixian Seed", 0);
        attack(d, flower, null);
        d.settle();
        assertEquals(8000 - 2200 - 800, d.lp(1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, flower));
        d.toTrigger(flower);
        d.ok(0, new Action.Activate(flower.uid, "rebirth", List.of()));
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, seed));
        assertEquals(DEF, now(d, flower).position());
    }

    @Test
    void amaryllisDoesNotRiseWithoutAnotherPlantAndSurvivesBeingAttacked() {
        RealDuel d = turn(2);
        CardInstance flower = d.monster("Phoenixian Cluster Amaryllis", 0);
        attack(d, d.monster("Mystical Elf", 1), flower);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, flower), "seulement quand elle attaque");
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, d.hand("Tribute to the Doomed", 0), flower);
        pick(d, d.e.state().player(0).hand().getFirst());
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, flower));
        assertEquals(8000 - 1400 - 800, d.lp(1), "combat perdu par l'Elfe, puis détruite : 800");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, flower));
    }

    @Test
    void roseTentaclesAttacksOncePlusOncePerOpposingPlantAndBurns() {
        RealDuel d = turn(3);
        CardInstance rose = d.monster("Rose Tentacles", 0);
        CardInstance a = d.monster("Lonefire Blossom", 1), b = d.monster("Evil Thorn", 1), c = d.monster("Celtic Guardian", 1);
        d.toBattle(3);
        d.settle();
        for (CardInstance t : new CardInstance[]{a, b, c}) {
            assertTrue(tryAttack(d, rose, t), "attaque sur " + t);
            d.settle();
        }
        assertFalse(tryAttack(d, rose, null), "3 attaques");
        assertEquals(8000 - (2200 - 500) - (2200 - 100) - (2200 - 1400) - 600, d.lp(1));
    }

    @Test
    void roseTentaclesCannotBeSpecialSummonedAndAttacksOnceWithoutPlants() {
        RealDuel d = turn(3);
        CardInstance dead = d.grave("Rose Tentacles", 0), reborn = d.hand("Monster Reborn", 0);
        var offer = d.offer(0, reborn);
        assertFalse(offer.isPresent() && offer.get().targetCandidates().contains(dead.uid));
        CardInstance rose = d.monster("Rose Tentacles", 0), foe = d.monster("Mystical Elf", 1);
        d.toBattle(3);
        assertTrue(tryAttack(d, rose, foe));
        d.settle();
        assertFalse(tryAttack(d, rose, null));
    }

    @Test
    void hedgeGuardHalvesTheDefenderAndSavesIt() {
        RealDuel d = turn(2);
        CardInstance hedge = d.hand("Hedge Guard", 0), mine = d.monster("Celtic Guardian", 0), foe = d.monster("Jinzo", 1);
        assertFalse(d.canUse(0, hedge), "seulement au calcul des dommages");
        attack(d, foe, mine);
        d.untilOffered(0, hedge);
        d.activate(0, hedge);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine));
        assertEquals(700, d.atk(mine));
        assertEquals(8000 - (2400 - 700), d.lp(0));
        assertEquals(ZoneType.GRAVEYARD, zone(d, hedge));
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(1400, d.atk(mine));
    }

    @Test
    void hedgeGuardAlsoWorksWhileAttacking() {
        RealDuel d = turn(3);
        CardInstance hedge = d.hand("Hedge Guard", 0), mine = d.monster("Celtic Guardian", 0), foe = d.monster("Jinzo", 1);
        attack(d, mine, foe);
        d.untilOffered(0, hedge);
        d.activate(0, hedge);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine));
        assertEquals(8000 - 1700, d.lp(0));
    }

    @Test
    void evilThornBurnsAndCallsTwoSilentThorns() {
        RealDuel d = turn(3);
        CardInstance thorn = d.monster("Evil Thorn", 0), a = d.deck("Evil Thorn", 0), b = d.deck("Evil Thorn", 0);
        d.activate(0, thorn);
        d.passAll();
        pick(d, a, b);
        d.settle();
        assertEquals(7700, d.lp(1));
        assertEquals(ATK, now(d, a).position());
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
        assertFalse(d.canUse(0, now(d, a)), "leurs effets ne peuvent pas être activés");
    }

    @Test
    void evilThornMayCallNone() {
        RealDuel d = turn(3);
        CardInstance thorn = d.monster("Evil Thorn", 0), a = d.deck("Evil Thorn", 0);
        d.activate(0, thorn);
        d.passAll();
        d.ok(0, new Action.Select(List.of()));
        d.settle();
        assertEquals(ZoneType.DECK, zone(d, a));
        assertEquals(7700, d.lp(1));
    }

    @Test
    void thornOfMalicePiercesSparesAndWilts() {
        RealDuel d = turn(3);
        CardInstance blossom = d.monster("Lonefire Blossom", 0), thorn = d.hand("Thorn of Malice", 0), beaver = d.monster("Beaver Warrior", 0);
        CardInstance wall = d.monster("Petit Moth", 1, DEF);
        assertFalse(d.offer(0, thorn).orElseThrow().targetCandidates().contains(beaver.uid));
        d.activate(0, thorn, blossom);
        d.settle();
        assertEquals(1100, d.atk(blossom));
        attack(d, blossom, wall);
        d.settle();
        assertEquals(8000 - (1100 - 200), d.lp(1), "perçant");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wall), "pas détruit par ce combat");
        assertEquals(0, d.atk(wall));
        assertEquals(0, d.e.effectiveDef(now(d, wall)));
    }

    @Test
    void thornOfMaliceDoesNotWiltWhenTheEquippedMonsterIsAttacked() {
        RealDuel d = turn(2);
        CardInstance rose = d.monster("Black Rose Dragon", 0), thorn = d.hand("Thorn of Malice", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, thorn, rose);
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        CardInstance foe = d.monster("Jinzo", 1);
        attack(d, foe, rose);
        d.settle();
        assertEquals(2400, d.atk(foe));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe), "pas détruit (2400+600 contre Jinzo)");
    }

    @Test
    void supremacyBerryHealsTheLoserAndHurtsTheLeader() {
        RealDuel d = turn(2);
        d.activate(1, d.hand("Ookazi", 1));
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(7200, d.lp(0));
        d.activate(0, d.hand("Supremacy Berry", 0));
        d.settle();
        assertEquals(9200, d.lp(0));
        d.activate(0, d.hand("Supremacy Berry", 0));
        d.settle();
        assertEquals(8200, d.lp(0));
    }

    @Test
    void supremacyBerryNeedsUnequalLifePoints() {
        RealDuel d = turn(3);
        assertFalse(d.canUse(0, d.hand("Supremacy Berry", 0)));
    }

    @Test
    void darkVergerSproutsWhenAPlantTunerIsNormalSummoned() {
        RealDuel d = turn(3);
        CardInstance verger = d.grave("Dark Verger", 0), tuner = d.hand("Copy Plant", 0);
        normal(d, 0, tuner);
        fire(d, verger);
        d.settle();
        assertEquals(ATK, now(d, verger).position());
    }

    @Test
    void darkVergerIgnoresOtherNormalSummons() {
        RealDuel d = turn(3);
        d.grave("Dark Verger", 0);
        normal(d, 0, d.hand("Lonefire Blossom", 0));
        d.passAll();
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger);
    }

    @Test
    void snowmanEaterDevoursWhenFlipped() {
        RealDuel d = turn(3);
        CardInstance snow = d.monster("Snowman Eater", 0, DOWN), foe = d.monster("Jinzo", 1);
        d.ok(0, new Action.FlipSummon(snow.uid));
        fire(d, snow, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void treeOtterNeedsAnotherBeastOnActivationAndResolution() {
        RealDuel d = turn(3);
        CardInstance otter = d.monster("Tree Otter", 0), mine = d.monster("Celtic Guardian", 0);
        assertFalse(d.canUse(0, otter), "pas d'autre Bête");
        CardInstance beast = d.monster("Gladiator Beast Samnite", 0);
        d.activate(0, otter, mine);
        d.settle();
        assertEquals(2400, d.atk(mine));
        assertTrue(d.offer(0, otter).isEmpty(), "une fois par tour");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1400, d.atk(mine));
        d.advanceTo(5, Phase.MAIN1);
        d.activate(0, otter, mine);
        d.activate(1, d.setCard("Ring of Destruction", 1), now(d, beast));
        d.settle();
        assertEquals(1400, d.atk(mine), "plus de Bête à la résolution");
    }

    @Test
    void spinedGillmanStrengthensTheSeaFolk() {
        RealDuel d = turn(3);
        CardInstance gill = d.monster("Spined Gillman", 0), diva = d.monster("Deep Sea Diva", 0), beaver = d.monster("Beaver Warrior", 0);
        CardInstance theirs = d.monster("Deep Sea Diva", 1);
        assertEquals(1700, d.atk(gill));
        assertEquals(600, d.atk(diva));
        assertEquals(1200, d.atk(beaver));
        assertEquals(200, d.atk(theirs));
    }

    @Test
    void deepSeaDivaCallsASmallSeaSerpent() {
        RealDuel d = turn(3);
        CardInstance diva = d.hand("Deep Sea Diva", 0), gill = d.deck("Spined Gillman", 0);
        normal(d, 0, diva);
        fire(d, diva);
        d.passAll();
        pick(d, gill);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gill));
    }

    @Test
    void mermaidArcherEquipsOneMonsterAndSacrificesItInstead() {
        RealDuel d = turn(3);
        CardInstance archer = d.monster("Mermaid Archer", 0), diva = d.monster("Deep Sea Diva", 0), elf = d.monster("Mystical Elf", 0);
        CardInstance big = d.monster("Jinzo", 0);
        var offer = d.offer(0, archer).orElseThrow();
        assertFalse(offer.targetCandidates().contains(big.uid) || offer.targetCandidates().contains(archer.uid));
        d.activate(0, archer, diva);
        d.settle();
        assertEquals(2000, d.atk(archer));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, diva));
        d.advanceTo(5, Phase.MAIN1);
        assertTrue(d.offer(0, archer).isEmpty(), "1 seul monstre à la fois");
        assertNotNull(elf);
        d.activate(0, d.hand("Tribute to the Doomed", 0), now(d, archer));
        pick(d, d.e.state().player(0).hand().getFirst());
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, archer), "détruit à la place");
        assertEquals(ZoneType.GRAVEYARD, zone(d, diva));
        assertEquals(1200, d.atk(archer));
    }

    @Test
    void mermaidArcherSavesItselfInBattle() {
        RealDuel d = turn(3);
        CardInstance archer = d.monster("Mermaid Archer", 0), diva = d.monster("Deep Sea Diva", 0);
        d.activate(0, archer, diva);
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        attack(d, d.monster("Jinzo", 1), archer);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, archer));
        assertEquals(ZoneType.GRAVEYARD, zone(d, diva));
        assertEquals(8000 - 400, d.lp(0));
    }

    @Test
    void againstTheWindHurtsAndReturnsABlackwing() {
        RealDuel d = turn(3);
        CardInstance wind = d.hand("Against the Wind", 0), gale = d.grave("Blackwing - Gale the Whirlwind", 0);
        CardInstance elf = d.grave("Mystical Elf", 0);
        assertFalse(d.offer(0, wind).orElseThrow().targetCandidates().contains(elf.uid));
        d.activate(0, wind, gale);
        d.settle();
        assertEquals(8000 - 1300, d.lp(0));
        assertEquals(ZoneType.HAND, zone(d, gale));
    }

    /** Duels au hasard avec toutes les cartes du lot (CRMS et RGBT) et ce qui les déclenche. */
    @Test
    void randomDuelsWithTheLotECardsNeverBreakTheEngine() {
        String[] cards = {"Twilight Rose Knight", "Seed Cannon", "Super Solar Nutrient", "Verdant Sanctuary", "Ivy Shackles", "Wall of Thorns",
                "Phoenixian Seed", "Phoenixian Cluster Amaryllis", "Rose Tentacles", "Hedge Guard", "Evil Thorn", "Thorn of Malice", "Supremacy Berry",
                "Dark Verger", "Snowman Eater", "Tree Otter", "Gladiator Beast Samnite", "Indomitable Gladiator Beast", "Trojan Gladiator Beast",
                "Dupe Frog", "Flip Flop Frog", "Submarine Frog", "Spined Gillman", "Deep Sea Diva", "Mermaid Archer", "Code A Ancient Ruins",
                "Mysterious Triangle", "Against the Wind"};
        String[] others = {"Gladiator Beast Andal", "Gladiator Beast Laquari", "Lonefire Blossom", "Copy Plant", "Alien Warrior", "Alien Grey", "Alien Hunter",
                "Basic Insect", "Gokipon", "Blackwing - Gale the Whirlwind", "Des Frog", "Monster Reborn", "Fissure", "Dark Hole",
                "Mystical Space Typhoon", "Mirror Force", "Kuriboh"};
        FocusFuzzTest.run(250, 905_001, rng -> {
            java.util.List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 40) {
                String[] from = rng.nextInt(3) == 0 ? others : cards;
                ids.add(RealDuel.card(from[rng.nextInt(from.length)]).id());
            }
            return new com.ygocraft.engine.DuelDeck(ids, java.util.List.of());
        });
    }
}
