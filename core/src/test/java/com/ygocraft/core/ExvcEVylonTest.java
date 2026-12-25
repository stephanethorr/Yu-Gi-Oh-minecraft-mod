package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Duel Terminal 5a, lot E : les Vylon. */
class ExvcEVylonTest {
    private static RealDuel main() { return turn(3); }

    private static CardInstance equip(RealDuel d, int p, String spell, CardInstance m) {
        CardInstance e = d.hand(spell, p);
        d.activate(p, e, m);
        d.settle();
        return d.e.state().card(e.uid);
    }

    private static CardInstance onDeckSpell(RealDuel d, String name) { return d.deck(name, 0); }

    @Test
    void cubeSearchesAnEquipWhenUsedForALightSynchro() {
        RealDuel d = main();
        CardInstance axe = onDeckSpell(d, "Axe of Despair");
        CardInstance sigma = extra(d, "Vylon Sigma", 0);
        CardInstance cube = d.monster("Vylon Cube", 0), soldier = d.monster("Vylon Soldier", 0);
        SynchroTest.synchro(d, sigma, cube, soldier);
        fire(d, cube);
        var q = untilQuestion(d);
        d.ok(q.player(), new Action.Select(List.of(axe.uid)));
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, axe));
    }

    @Test
    void vanguardDrawsOnePerEquipWhenDestroyedByAnEffect() {
        RealDuel d = main();
        CardInstance v = d.monster("Vylon Vanguard", 0);
        equip(d, 0, "Axe of Despair", v);
        equip(d, 0, "Vylon Material", v);
        int hand = d.handSize(0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        fire(d, v);
        d.settle();
        assertEquals(hand + 2, d.handSize(0));
    }

    @Test
    void vanguardWithoutEquipDrawsNothing() {
        RealDuel d = main();
        d.monster("Vylon Vanguard", 0);
        int hand = d.handSize(0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(hand, d.handSize(0));
    }

    @Test
    void chargerBoostsEveryLightMonsterPerEquipOnIt() {
        RealDuel d = main();
        CardInstance ch = d.monster("Vylon Charger", 0), elf = d.monster("Mystical Elf", 0), beaver = d.monster("Beaver Warrior", 0);
        CardInstance foe = d.monster("Mystical Elf", 1);
        equip(d, 0, "Axe of Despair", ch);
        equip(d, 0, "Black Pendant", ch);
        assertEquals(1000 + 1000 + 500 + 600, d.atk(ch));
        assertEquals(800 + 600, d.atk(elf));
        assertEquals(1200, d.atk(beaver));
        assertEquals(800, d.atk(foe));
    }

    @Test
    void soldierChangesAsManyPositionsAsItHasEquips() {
        RealDuel d = main();
        CardInstance s = d.monster("Vylon Soldier", 0);
        equip(d, 0, "Axe of Despair", s);
        CardInstance a = d.monster("Beaver Warrior", 1), b = d.monster("Mystical Elf", 1);
        attack(d, s, a);
        d.toTrigger(s);
        var t = (com.ygocraft.engine.decision.PendingDecision.PlaceTrigger) d.decision();
        assertFalse(d.submit(0, new Action.Activate(s.uid, t.trigger().effectKey(), List.of(a.uid, b.uid))).accepted(), "1 Équipement = 1 cible");
        fire(d, s, b);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, b).position());
        assertNotEquals(BattlePosition.FACE_UP_DEFENSE, d.e.state().card(a.uid).position());
    }

    @Test
    void sigmaEquipsFromTheDeckOnlyWhenAlone() {
        for (boolean alone : new boolean[]{true, false}) {
            RealDuel d = main();
            CardInstance axe = onDeckSpell(d, "Axe of Despair");
            CardInstance s = d.monster("Vylon Sigma", 0);
            if (!alone) d.monster("Beaver Warrior", 0);
            attack(d, s, null);
            if (!alone) {
                d.settle();
                assertEquals(ZoneType.DECK, zone(d, axe));
                continue;
            }
            fire(d, s);
            var q = untilQuestion(d);
            d.ok(q.player(), new Action.Select(List.of(axe.uid)));
            d.settle();
            assertEquals(Integer.valueOf(s.uid), now(d, axe).equippedToUid());
            assertEquals(1800 + 1000, d.atk(s));
            assertEquals(8000 - 2800, d.lp(1));
        }
    }

    @Test
    void sigmaDoesNotOfferEquipsItCannotCarry() {
        RealDuel d = main();
        onDeckSpell(d, "Legendary Sword");                 // Guerriers seulement : pas sur une Elfe
        CardInstance s = d.monster("Vylon Sigma", 0);
        attack(d, s, null);
        d.settle();
        assertEquals(8000 - 1800, d.lp(1));
    }

    @Test
    void epsilonEquipsCannotBeTargetedAndItTradesOneForADestruction() {
        RealDuel d = main();
        CardInstance eps = d.monster("Vylon Epsilon", 0);
        CardInstance axe = equip(d, 0, "Axe of Despair", eps);
        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        assertFalse(d.offer(0, mst).map(o -> o.targetCandidates().contains(axe.uid)).orElse(false), "Équipement non ciblable");
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        d.activate(0, eps, foe);
        pick(d, axe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.GRAVEYARD, zone(d, axe));
        equip(d, 0, "Black Pendant", eps);
        d.monster("Mystical Elf", 1);
        assertFalse(d.canUse(0, eps), "une fois par tour");
    }

    @Test
    void epsilonWithoutEquipCannotActivate() {
        RealDuel d = main();
        CardInstance eps = d.monster("Vylon Epsilon", 0);
        d.monster("Mystical Elf", 1);
        assertFalse(d.canUse(0, eps));
    }

    @Test
    void materialOnlyOnVylonAndSearchesAVylonSpellWhenSentFromTheField() {
        RealDuel d = main();
        CardInstance matter = onDeckSpell(d, "Vylon Matter");
        CardInstance elf = d.monster("Mystical Elf", 0);
        CardInstance card = d.hand("Vylon Material", 0);
        assertFalse(d.canUse(0, card), "pas sur une carte qui n'est pas Vylon");
        CardInstance v = d.monster("Vylon Vanguard", 0);
        d.activate(0, card, v);
        d.settle();
        assertEquals(1400 + 600, d.atk(v));
        d.activate(0, d.hand("Mystical Space Typhoon", 0), now(d, card));
        d.passAll();
        fire(d, now(d, card));
        var q = untilQuestion(d);
        d.ok(q.player(), new Action.Select(List.of(matter.uid)));
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, matter));
        assertNotNull(elf);
    }
}
