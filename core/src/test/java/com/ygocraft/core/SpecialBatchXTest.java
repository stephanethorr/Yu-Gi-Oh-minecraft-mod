package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** SD9 (Dinosaur's Rage) et SD9S : un test par carte nouvelle. */
class SpecialBatchXTest {
    private static ZoneType zone(RealDuel d, CardInstance c) { return d.e.state().card(c.uid).zone(); }

    private static void pick(RealDuel d, CardInstance... c) {
        var x = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        d.ok(x.player(), new Action.Select(java.util.Arrays.stream(c).map(m -> m.uid).toList()));
    }

    @Test
    void superConductorTyrannoBurnsAndThenCannotAttack() {
        RealDuel d = SpecialBatchATest.main();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance rex = d.monster("Super Conductor Tyranno", 0), food = d.monster("Beaver Warrior", 0);
        int lp = d.lp(1);
        d.activate(0, rex);
        pick(d, food);
        d.settle();
        assertEquals(lp - 1000, d.lp(1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, food));
        assertFalse(d.canUse(0, rex), "une fois par tour");
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(rex.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void bigEvolutionPillSummonsLargeDinosaursForFreeUntilTheThirdOpponentEndPhase() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance pill = d.hand("Big Evolution Pill", 0), food = d.monster("Sabersaurus", 0);
        CardInstance rex = d.hand("Super Conductor Tyranno", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(rex.uid, List.of())).accepted(), "Niveau 8 sans Pilule");
        d.activate(0, pill);
        pick(d, food);
        d.settle();
        d.ok(0, new Action.NormalSummon(rex.uid, List.of()));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, rex));
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, pill), "2 End Phases adverses passées");
        d.advanceTo(7, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, pill));
    }

    @Test
    void tailSwipeBouncesLowerLevelAndFaceDownMonsters() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance swipe = d.hand("Tail Swipe", 0), rex = d.monster("Super Conductor Tyranno", 0);
        CardInstance weak = d.monster("Beaver Warrior", 1);
        CardInstance hidden = d.monster("Blue-Eyes White Dragon", 1, BattlePosition.FACE_DOWN_DEFENSE);
        d.activate(0, swipe, rex);
        d.passAll();
        pick(d, weak, hidden);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, weak));
        assertEquals(ZoneType.HAND, zone(d, hidden));
    }

    @Test
    void jurassicWorldBoostsDinosaursOnly() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance saber = d.monster("Sabersaurus", 1), beaver = d.monster("Beaver Warrior", 0);
        d.activate(0, d.hand("Jurassic World", 0));
        d.settle();
        assertEquals(2200, d.atk(saber));
        assertEquals(1200, d.atk(beaver));
    }

    @Test
    void huntingInstinctAnswersAnOpponentSpecialSummon() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance instinct = d.setCard("Hunting Instinct", 0), saber = d.hand("Sabersaurus", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.monster("Beaver Warrior", 0);
        CardInstance dragon = d.hand("Cyber Dragon", 1);
        d.ok(1, new Action.ProcedureSummon(dragon.uid, List.of(), Action.ANY_ZONE));
        d.untilOffered(0, instinct);
        d.activate(0, instinct);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, saber));
    }

    @Test
    void survivalInstinctGains400PerBanishedDinosaur() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance trap = d.setCard("Survival Instinct", 0);
        CardInstance a = d.grave("Sabersaurus", 0), b = d.grave("Kabazauls", 0);
        int lp = d.lp(0);
        d.activate(0, trap);
        pick(d, a, b);
        d.settle();
        assertEquals(lp + 800, d.lp(0));
        assertEquals(ZoneType.BANISHED, zone(d, a));
    }

    @Test
    void volcanicEruptionNeedsJurassicWorldAndYourEndPhase() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance trap = d.setCard("Volcanic Eruption", 0), mine = d.monster("Beaver Warrior", 0), theirs = d.monster("Beaver Warrior", 1);
        assertFalse(d.canUse(0, trap), "pas en Main Phase");
        CardInstance world = d.hand("Jurassic World", 0);
        d.activate(0, world);
        d.settle();
        d.ok(0, new Action.NextPhase());
        d.untilOffered(0, trap);
        d.activate(0, trap);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
        assertEquals(ZoneType.GRAVEYARD, zone(d, theirs));
        assertEquals(ZoneType.GRAVEYARD, zone(d, world));
    }

    @Test
    void seismicShockwaveBlocksThreeZonesThenReturnsADinosaur() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance wave = d.setCard("Seismic Shockwave", 0), saber = d.monster("Sabersaurus", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.toBattle(2);
        CardInstance big = d.monster("Blue-Eyes White Dragon", 1);
        d.ok(1, new Action.DeclareAttack(big.uid, saber.uid));
        d.untilOffered(0, wave);
        d.activate(0, wave);
        d.passAll();
        for (int i = 0; i < 3; i++) d.ok(0, new Action.Select(List.of(0)));
        d.settle();
        var them = d.e.state().player(1);
        assertTrue(them.spellTrapZoneBlocked(0) && them.spellTrapZoneBlocked(1) && them.spellTrapZoneBlocked(2));
        assertEquals(3, them.freeSpellTrapZone());
        assertFalse(d.e.state().player(0).spellTrapZoneBlocked(0));
        d.advanceTo(5, Phase.MAIN1);
        d.toTrigger(wave);
        PgdBatchDTest.fire(d, wave, "recover", saber);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, saber));
        assertEquals(0, them.freeSpellTrapZone(), "les Zones redeviennent utilisables");
    }

    @Test
    void fiveHeadedDragonIsFusedFromFiveDragonsAndOnlyLightCanBeatItInBattle() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance head = d.e.state().createCard(RealDuel.card("Five-Headed Dragon"), 0, ZoneType.EXTRA_DECK);
        CardInstance poly = d.hand("Polymerization", 0);
        CardInstance[] dragons = new CardInstance[5];
        for (int i = 0; i < 4; i++) dragons[i] = d.hand("Blue-Eyes White Dragon", 0);
        assertFalse(d.canUse(0, poly), "4 Dragons seulement");
        dragons[4] = d.monster("Red-Eyes Black Dragon", 0);
        d.activate(0, poly);
        d.passAll();
        pick(d, head);
        pick(d, dragons);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, head));
        d.advanceTo(2, Phase.MAIN1);
        d.toBattle(2);
        CardInstance dark = d.monster("Dark Magician", 1);
        d.ok(1, new Action.DeclareAttack(dark.uid, head.uid));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, head));
    }

    @Test
    void fuzzTheBatch() {
        String[] cards = {"Super Conductor Tyranno", "Big Evolution Pill", "Tail Swipe", "Jurassic World", "Hunting Instinct",
                "Survival Instinct", "Volcanic Eruption", "Seismic Shockwave", "Sabersaurus", "Kabazauls", "Cyber Dragon",
                "Polymerization", "Blue-Eyes White Dragon", "Mystical Space Typhoon"};
        FocusFuzzTest.run(60, 900_901, rng -> {
            java.util.List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
            return new com.ygocraft.engine.DuelDeck(ids, java.util.List.of(RealDuel.card("Five-Headed Dragon").id()));
        });
    }
}
