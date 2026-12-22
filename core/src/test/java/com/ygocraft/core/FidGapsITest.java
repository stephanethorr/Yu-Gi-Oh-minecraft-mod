package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Écarts de fidélité, lot I : AST, FET et Fusions (référence EDOPro). */
class FidGapsITest {

    private static ZoneType zone(RealDuel d, CardInstance c) { return d.e.state().card(c.uid).zone(); }

    private static CardInstance extra(RealDuel d, String name) { return d.e.state().createCard(RealDuel.card(name), 0, ZoneType.EXTRA_DECK); }

    private static void untilOption(RealDuel d, String option) {
        for (int i = 0; i < 30 && !(d.decision() instanceof PendingDecision.SelectCards); i++) d.settleOneForTest();
        PgdBatchATest.option(d, option);
    }

    // ================================================================== AST

    @Test
    void humanWaveCountsAMonsterShuffledIntoTheDeck() {
        RealDuel d = new RealDuel();
        CardInstance wave = d.setCard("Human-Wave Tactics", 0);
        wave.setFaceUp(true);
        d.monster("Grave Protector", 1);                                    // détruit au combat → mélangé dans le Deck
        CardInstance servant = d.monster("Skull Servant", 0), skull = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(skull.uid, servant.uid));
        d.settle();
        assertTrue(d.e.state().player(0).graveyard().isEmpty(), "Skull Servant est dans le Deck");
        d.advanceTo(3, Phase.MAIN1);
        assertNotNull(d.onField(0, "Skull Servant"), "seul petit monstre Normal du Deck");
    }

    @Test
    void doraOfFateDoesNotStayOnTheField() {
        RealDuel d = new RealDuel();
        CardInstance dora = d.setCard("Dora of Fate", 0), imp = d.monster("Feral Imp", 1), angel = d.hand("Petit Angel", 0);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(imp.uid, Action.DeclareAttack.DIRECT));
        d.activate(0, dora, imp);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, dora));
        d.advanceTo(3, Phase.MAIN1);
        d.ok(0, new Action.NormalSummon(angel.uid, List.of()));
        assertEquals(8000 - 4 * 500, d.lp(1), "sans chaîne, dès l'Invocation");
    }

    @Test
    void kingOfTheSwampIsASubstituteFromTheGraveyard() {
        RealDuel d = new RealDuel();
        CardInstance fusion = extra(d, "Elemental HERO Flame Wingman");
        CardInstance king = d.grave("King of the Swamp", 0), avian = d.grave("Elemental HERO Avian", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, d.hand("Miracle Fusion", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fusion));
        assertEquals(ZoneType.BANISHED, zone(d, king));
        assertEquals(ZoneType.BANISHED, zone(d, avian));
    }

    // ================================================================== FET

    @Test
    void centrifugalFieldLetsTheOwnerTargetAndChooseThePosition() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, d.hand("Centrifugal Field", 0));
        d.settle();
        CardInstance swordsman = d.monster("Flame Swordsman", 1), other = d.monster("Flame Swordsman", 1);
        CardInstance manip = d.grave("Flame Manipulator", 1), masaki = d.grave("Masaki the Legendary Swordsman", 1);
        d.activate(0, d.hand("Raigeki", 0));
        for (CardInstance back : List.of(masaki, manip)) {                  // un déclencheur par Fusion
            for (int i = 0; i < 30 && !(d.decision() instanceof PendingDecision.PlaceTrigger); i++) d.settleOneForTest();
            PendingDecision.PlaceTrigger t = (PendingDecision.PlaceTrigger) d.decision();
            assertEquals(1, t.player(), "le propriétaire de la Fusion");
            assertTrue(t.trigger().targetCandidates().contains(back.uid));
            d.ok(1, new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of(back.uid)));
        }
        untilOption(d, "ygocraft.option.defense");
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, d.e.state().card(manip.uid).position(), "dernier maillon résolu d'abord");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, masaki));
        assertEquals(ZoneType.GRAVEYARD, zone(d, swordsman));
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
    }

    @Test
    void hexSealedFusionTributesTheChosenMaterialsAsACost() {
        for (String[] x : new String[][]{{"The Dark - Hex-Sealed Fusion", "Darkfire Dragon", "Firegrass"},
                {"The Earth - Hex-Sealed Fusion", "Flower Wolf", "Silver Fang"},
                {"The Light - Hex-Sealed Fusion", "St. Joan", "The Forgiving Maiden"}}) {
            RealDuel d = new RealDuel();
            CardInstance hex = d.monster(x[0], 0), a = d.monster(x[2], 0), b = d.monster(x[2], 0), elf = d.monster("Mystical Elf", 0);
            CardInstance fusion = extra(d, x[1]);
            d.advanceTo(1, Phase.MAIN1);
            d.activate(0, hex);
            assertFalse(d.submit(0, new Action.Select(List.of(hex.uid, elf.uid))).accepted(), "pas un matériel");
            d.activate(0, hex);
            d.ok(0, new Action.Select(List.of(hex.uid, b.uid)));
            assertEquals(ZoneType.GRAVEYARD, zone(d, b), "coût payé à l'activation");
            assertEquals(ZoneType.GRAVEYARD, zone(d, hex));
            assertEquals(ZoneType.EXTRA_DECK, zone(d, fusion));
            d.settle();
            assertEquals(ZoneType.MONSTER_ZONE, zone(d, fusion));
            assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        }
    }

    @Test
    void spiralSpearStrikeReadsThePositionDuringTheBattle() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, d.hand("Spiral Spear Strike", 0));
        d.settle();
        CardInstance gaia = d.monster("Gaia the Dragon Champion", 0), beaver = d.monster("Beaver Warrior", 1);   // DEF 1500
        CardInstance moon = d.setCard("Book of Moon", 1);
        d.toBattle(3);
        int hand = d.handSize(0);
        d.ok(0, new Action.DeclareAttack(gaia.uid, beaver.uid));
        d.untilOffered(1, moon);
        d.activate(1, moon, beaver);
        d.settle();
        assertEquals(8000 - 1100, d.lp(1));
        assertEquals(hand + 2 - 1, d.handSize(0), "pioche 2, défausse 1");
    }

    // ================================================================== Fusions

    @Test
    void ojamaKingMayBlockOnlyOneZone() {
        RealDuel d = new RealDuel();
        CardInstance king = extra(d, "Ojama King");
        for (String n : List.of("Ojama Green", "Ojama Yellow", "Ojama Black")) d.hand(n, 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, d.hand("Polymerization", 0));
        d.toTrigger(king);
        PgdBatchDTest.fire(d, king, "crown");
        untilOption(d, "ygocraft.option.zone.theirs.2");
        PgdBatchATest.option(d, "ygocraft.option.no");
        d.settle();
        assertEquals(4, java.util.stream.IntStream.range(0, 5).filter(d.e.state().player(1)::monsterZoneUsable).count());
        assertFalse(d.e.state().player(1).monsterZoneUsable(1));
    }
}
