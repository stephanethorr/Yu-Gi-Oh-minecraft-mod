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

/** ORCS, lot D : Xyz, Soupe, Lame Sombre, Dragon Orage, Bus, Kurivolt, Pièges et SDDC. */
class OrcsDCardsTest {
    private static CardInstance solda(RealDuel d, int units) {
        CardInstance s = extra(d, "Evolzar Solda", 0);
        d.e.state().moveCard(s, ZoneType.MONSTER_ZONE, 0, d.e.state().player(0).freeMonsterZone());
        s.setPosition(BattlePosition.FACE_UP_ATTACK);
        for (int i = 0; i < units; i++) d.e.state().moveCard(d.grave("Evolsaur Terias", 0), ZoneType.OVERLAY, 0, s.uid);
        return s;
    }

    @Test
    void soldaNeedsDinosaurMaterialsOfLevel6() {
        assertTrue(com.ygocraft.engine.summon.MaterialRules.xyz(RealDuel.card("Evolzar Solda"),
                List.of(RealDuel.card("Evolsaur Terias"), RealDuel.card("Evolsaur Elias"))));
        assertFalse(com.ygocraft.engine.summon.MaterialRules.xyz(RealDuel.card("Evolzar Solda"),
                List.of(RealDuel.card("Evolsaur Terias"), RealDuel.card("Summoned Skull"))));
    }

    @Test
    void soldaSurvivesEffectsOnlyWithMaterial() {
        RealDuel d = turn(1);
        CardInstance withUnit = solda(d, 1), bare = solda(d, 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, withUnit));
        assertEquals(ZoneType.GRAVEYARD, zone(d, bare));
    }

    @Test
    void soldaDestroysAnOpposingSpecialSummon() {
        RealDuel d = turn(2);
        CardInstance s = solda(d, 2), dead = d.grave("Summoned Skull", 1);
        d.activate(1, d.hand("Monster Reborn", 1), dead);
        fire(d, s);
        OrcsDEvolTest.done(d, s.overlayUnits().get(0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, dead));
        assertEquals(1, now(d, s).overlayUnits().size());
    }

    @Test
    void soldaNegatedAfterDetachingDestroysNothing() {
        RealDuel d = turn(2);
        CardInstance s = solda(d, 2), drain = d.setCard("Skill Drain", 1), dead = d.grave("Summoned Skull", 1);
        d.activate(1, d.hand("Monster Reborn", 1), dead);
        fire(d, s);
        OrcsDEvolTest.done(d, s.overlayUnits().get(0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, dead));
        d = turn(2);
        s = solda(d, 2);
        drain = d.setCard("Skill Drain", 1);
        dead = d.grave("Summoned Skull", 1);
        d.activate(1, d.hand("Monster Reborn", 1), dead);
        fire(d, s);
        d.ok(0, new Action.Select(List.of(s.overlayUnits().get(0).uid)));
        d.windowFor(1);
        d.activate(1, drain);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dead));
    }

    @Test
    void primordialSoupCyclesSaursAndIsUnique() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance soup = field(d, "Primordial Soup", 0);
        CardInstance a = d.hand("Evolsaur Diplo", 0), b = d.hand("Evolsaur Cerato", 0);
        d.hand("Summoned Skull", 0);
        CardInstance second = d.hand("Primordial Soup", 0);
        assertFalse(d.canUse(0, second), "une seule face recto");
        d.activate(0, soup, "stir");
        OrcsDEvolTest.done(d, a, b);
        d.settle();
        assertEquals(4, d.handSize(0), "Skull, Soupe + 2 piochées");
        assertFalse(d.canUse(0, soup), "une fois par tour");
    }

    @Test
    void darkBladeCaptainEquipsALightMonsterAndUsesItAsAShield() {
        RealDuel d = turn(3);
        CardInstance captain = d.monster("Dark Blade the Captain of the Evil World", 0);
        CardInstance elf = d.monster("Mystical Elf", 1), beaver = d.monster("Beaver Warrior", 1);
        CardInstance fuel = d.grave("Summoned Skull", 0);
        d.grave("Kuriboh", 0);
        assertFalse(d.offer(0, captain).orElseThrow().targetCandidates().contains(beaver.uid), "pas LUMIÈRE");
        d.activate(0, captain, elf);
        OrcsDEvolTest.done(d, fuel);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, fuel));
        assertEquals(captain.uid, now(d, elf).equippedToUid());
        assertFalse(d.canUse(0, captain), "une fois par tour / un seul monstre");
        d.activate(0, d.hand("Dark Hole", 0));                       // destruction par effet
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, captain));
        assertEquals(ZoneType.GRAVEYARD, zone(d, elf));
    }

    @Test
    void darkBladeCaptainShieldAlsoWorksInBattleAndNotWithoutOne() {
        RealDuel d = turn(3);
        CardInstance captain = d.monster("Dark Blade the Captain of the Evil World", 0), elf = d.monster("Mystical Elf", 1);
        d.grave("Kuriboh", 0);
        d.activate(0, captain, elf);
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        CardInstance wall = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, wall, now(d, captain));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, captain));
        assertEquals(ZoneType.GRAVEYARD, zone(d, elf));
        d.advanceTo(4, Phase.MAIN2);
        d.activate(1, d.hand("Raigeki", 1));                         // plus de bouclier : détruit
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, captain));
    }

    @Test
    void darkstormIsNormalUntilSummonedAgainThenWipesSpellTraps() {
        RealDuel d = turn(1);
        CardInstance dragon = d.monster("Darkstorm Dragon", 0);
        CardInstance mine = field(d, "Primordial Soup", 0), spare = d.setCard("Mirror Force", 0), foe = d.setCard("Dust Tornado", 1);
        assertFalse(d.canUse(0, dragon), "Monstre Normal");
        normal(d, 0, dragon);
        d.settle();
        d.activate(0, dragon);
        OrcsDEvolTest.done(d, mine);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
        assertEquals(ZoneType.GRAVEYARD, zone(d, spare));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dragon));
        assertFalse(d.canUse(0, dragon));
    }

    @Test
    void darkstormNeedsAFaceUpSpellTrapOfYours() {
        RealDuel d = turn(1);
        CardInstance dragon = d.monster("Darkstorm Dragon", 0);
        d.setCard("Mirror Force", 0);                                // face verso : pas un coût
        field(d, "Primordial Soup", 1);
        normal(d, 0, dragon);
        d.settle();
        assertFalse(d.canUse(0, dragon));
    }

    @Test
    void tourBusShufflesAMonsterFromEitherGraveyardButNotABus() {
        RealDuel d = turn(1);
        CardInstance bus = d.monster("Tour Bus From the Underworld", 0);
        CardInstance other = d.grave("Tour Bus From the Underworld", 0), dead = d.grave("Summoned Skull", 1);
        CardInstance skull = d.hand("Summoned Skull", 0);
        normal(d, 0, skull, bus);
        d.settleOneForTest();
        d.passAll();
        var t = d.decision();
        if (t instanceof PendingDecision.PlaceTrigger p) {
            assertFalse(p.trigger().targetCandidates().contains(other.uid), "Bus exclu");
            d.ok(p.player(), new Action.Activate(bus.uid, p.trigger().effectKey(), List.of(dead.uid)));
        }
        d.settle();
        assertEquals(1, d.where(1, ZoneType.DECK, c -> c.data.name().equals("Summoned Skull")).size());
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
    }

    @Test
    void kurivoltStealsAnXyzMaterialToCallItsTwin() {
        RealDuel d = turn(1);
        CardInstance volt = d.monster("Kurivolt", 0), twin = d.deck("Kurivolt", 0);
        assertFalse(d.canUse(0, volt), "pas de Xyz avec Matériel");
        CardInstance s = solda(d, 1);
        CardInstance unit = s.overlayUnits().get(0);
        d.activate(0, volt, s);
        OrcsDEvolTest.done(d, unit, twin);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, unit));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, twin));
    }

    @Test
    void kurivoltIsNotASynchroMaterial() {
        assertFalse(com.ygocraft.engine.summon.MaterialRules.synchro(RealDuel.card("Scarred Warrior"),
                List.of(RealDuel.card("Junk Synchron"), RealDuel.card("Kurivolt")), List.of(3, 2)));
    }

    @Test
    void overCapacityBanishesEveryLowLevelMonster() {
        RealDuel d = turn(2);
        CardInstance cap = d.setCard("Over Capacity", 0);
        CardInstance small = d.monster("Kuriboh", 0), big = d.monster("Summoned Skull", 0), dead = d.grave("Kuriboh", 1);
        CardInstance hidden = d.monster("Kuriboh", 0, BattlePosition.FACE_DOWN_DEFENSE);
        d.activate(1, d.hand("Monster Reborn", 1), dead);
        d.untilOffered(0, cap);
        d.activate(0, cap);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, small));
        assertEquals(ZoneType.BANISHED, zone(d, dead), "le monstre Invoqué aussi");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, big));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, hidden));
    }

    @Test
    void overCapacityWaitsForAnOpposingSpecialSummon() {
        RealDuel d = turn(1);
        CardInstance cap = d.setCard("Over Capacity", 0);
        d.monster("Kuriboh", 0);
        assertFalse(d.canUse(0, cap));
    }

    @Test
    void xyzBurstNeedsARank6AndDestroysOnlySetCards() {
        RealDuel d = turn(1);
        CardInstance burst = d.hand("Xyz Burst", 0);
        CardInstance setSpell = d.setCard("Dust Tornado", 1), hidden = d.monster("Kuriboh", 1, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance shown = field(d, "Primordial Soup", 1), mine = d.setCard("Mirror Force", 0);
        assertFalse(d.canUse(0, burst), "pas de Xyz");
        solda(d, 1);
        d.activate(0, burst);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, setSpell));
        assertEquals(ZoneType.GRAVEYARD, zone(d, hidden));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, shown));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, mine));
    }

    @Test
    void darkflareSummonsByBanishingAndBanishesFromAGraveyard() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance flare = d.hand("Darkflare Dragon", 0);
        assertFalse(d.canUse(0, flare));
        CardInstance light = d.grave("Mystical Elf", 0), dark = d.grave("Kuriboh", 0);
        procedure(d, 0, flare, light, dark);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, flare));
        assertEquals(ZoneType.BANISHED, zone(d, light));
        CardInstance h = d.hand("Red-Eyes Black Dragon", 0), k = d.deck("Blue-Eyes White Dragon", 0), foe = d.grave("Summoned Skull", 1);
        d.activate(0, flare, "flare");
        OrcsDEvolTest.done(d, h, k, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, h));
        assertEquals(ZoneType.GRAVEYARD, zone(d, k));
        assertEquals(ZoneType.BANISHED, zone(d, foe));
        assertFalse(d.canUse(0, flare), "une fois par tour");
    }

    @Test
    void darkflareNeedsADragonInHandAndInDeck() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance flare = d.monster("Darkflare Dragon", 0);
        d.hand("Red-Eyes Black Dragon", 0);
        d.hand("Blue-Eyes White Dragon", 0);
        d.grave("Summoned Skull", 1);
        assertFalse(d.canUse(0, flare));
    }

    @Test
    void dragonsRebirthTradesADragon() {
        RealDuel d = turn(1);
        CardInstance rebirth = d.setCard("Dragon's Rebirth", 0), mine = d.monster("Red-Eyes Black Dragon", 0);
        assertFalse(d.canUse(0, rebirth), "rien à Invoquer");
        CardInstance other = d.grave("Blue-Eyes White Dragon", 0);
        d.activate(0, rebirth, mine);
        OrcsDEvolTest.done(d, other);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, mine));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, other));
    }

    @Test
    void dragonsRebirthDoesNothingIfTheTargetIsGone() {
        RealDuel d = turn(1);
        CardInstance rebirth = d.setCard("Dragon's Rebirth", 0), mine = d.monster("Red-Eyes Black Dragon", 0);
        CardInstance other = d.hand("Blue-Eyes White Dragon", 0);
        d.activate(0, rebirth, mine);
        d.e.state().moveCard(now(d, mine), ZoneType.GRAVEYARD, 0, -1);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, other));
    }
}
