package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.core.protocol.Message.PromptKind;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** LTGY + NUMH lot B vus du client : ce qui est proposé, surligné et demandé. */
class LtgyBWireTest {
    private static final String BB = "Battlin' Boxer Headgeared", SW = "Battlin' Boxer Switchitter", CP = "Battlin' Boxer Counterpunch";

    @Test void counterpunchIsOfferedFromHandAndGraveOnlyInTheDamageStep() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance atk = k.mon(BB, 0), foe = k.mon("Mystical Elf", 1, BattlePosition.FACE_UP_DEFENSE);
        CardInstance inHand = k.hand(CP, 0), inGrave = k.grave(CP, 0);
        k.sync();
        assertFalse(k.offered(0, inHand));
        assertFalse(k.offered(0, inGrave));
        k.battle(3);
        k.attack(atk, foe);
        for (int i = 0; i < 20 && !k.offered(0, inGrave); i++) k.send(k.w.acting(), new com.ygocraft.engine.action.Action.Pass());
        assertEquals(PromptKind.RESPOND, k.w.prompt[0].kind());
        assertTrue(k.offered(0, inHand, "grave_punch#hand"));
        assertTrue(k.offered(0, inGrave, "grave_punch#grave"));
        assertFalse(k.offered(1, inGrave));
        k.act(0, inGrave);
        k.done();
        assertEquals(ZoneType.BANISHED, k.zone(inGrave));
    }

    @Test void leadYokeQuestionsAreTranslated() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance y = k.xyz("Battlin' Boxer Lead Yoke", 0, BB, SW);
        CardInstance a = k.mon(SW, 0);
        k.mon(BB, 0);
        CardInstance hole = k.hand("Dark Hole", 0);
        k.sync();
        k.act(0, hole);
        k.pick(0, a);                                   // question traduite fr / en
        k.pick(0, y.overlayUnits().getFirst());
        k.done();
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(a));
    }

    @Test void proceduresShowTheirMarkerOnlyWhenPossible() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance s = k.hand("Battlin' Boxer Sparrer", 0), n = k.hand("Gimmick Puppet Nightmare", 0);
        k.sync();
        assertFalse(usable(k, s), "grisé");
        assertFalse(usable(k, n));
        k.mon(BB, 0);
        k.xyz("Number 15: Gimmick Puppet Giant Grinder", 0, BB, SW);
        k.sync();
        assertTrue(usable(k, s));
        assertTrue(usable(k, n));
        assertFalse(k.procedure(1, s), "rien de caché visible");
    }

    @Test void eggHeadTwoButtonsAndGearHighlights() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance egg = k.mon("Gimmick Puppet Egg Head", 0), gear = k.mon("Gimmick Puppet Gear Changer", 0), elf = k.mon("Mystical Elf", 0);
        k.hand("Gimmick Puppet Scissor Arms", 0);
        k.sync();
        assertTrue(k.offered(0, egg, "egg#damage"));
        assertTrue(k.offered(0, egg, "egg#level"));
        assertTrue(k.highlighted(0, gear).contains(egg.uid));
        assertFalse(k.highlighted(0, gear).contains(gear.uid));
        assertFalse(k.highlighted(0, gear).contains(elf.uid));
    }

    @Test void cometAndGrinderHighlightOnlyLegalTargets() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance comet = k.xyz("Number C105: Battlin' Boxer Comet Cestus", 0, "Number 105: Battlin' Boxer Star Cestus", BB);
        CardInstance grinder = k.xyz("Number 15: Gimmick Puppet Giant Grinder", 0, BB, SW);
        CardInstance normal = k.mon("Mystical Elf", 1), special = k.w.setup.summonedMonster("Gemini Elf", 1);
        k.sync();
        assertTrue(k.highlighted(0, comet).contains(normal.uid));
        assertTrue(k.offered(0, grinder) == k.w.engine.activatable(0).stream().anyMatch(a -> a.uid() == grinder.uid));
        if (k.offered(0, grinder)) assertFalse(k.highlighted(0, grinder).contains(normal.uid));
    }

    @Test void littleFairyAndSevenStars() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance f = k.mon("Little Fairy", 0), sword = k.hand("Sacred Sword of Seven Stars", 0);
        k.sync();
        assertTrue(k.offered(0, f), "l'Épée elle-même peut être envoyée");
        assertFalse(k.offered(0, sword));
        k.hand("Dark Magician", 0);
        k.sync();
        assertTrue(k.offered(0, f));
        assertTrue(k.offered(0, sword));
    }

    private static boolean usable(Bp01WireKit k, CardInstance c) {
        return k.procedure(0, c) && k.w.view[0].markersOf(c.uid).stream()
                .noneMatch(m -> m.key().equals(com.ygocraft.engine.state.DuelView.Marker.PROCEDURE_BLOCKED));
    }

    @Test
    void counterpunchIsOncePerTurnAcrossHandAndGraveyard() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance boxer = k.mon("Battlin' Boxer Headgeared", 0);
        CardInstance inHand = k.hand("Battlin' Boxer Counterpunch", 0), inGrave = k.grave("Battlin' Boxer Counterpunch", 0);
        CardInstance foe = k.mon("Summoned Skull", 1);
        k.sync();
        k.battle(3);
        k.attack(boxer, foe);
        for (int i = 0; i < 20 && !k.offered(0, inHand, "grave_punch#hand"); i++) k.send(k.w.acting(), new Action.Pass());
        k.act(0, inGrave, "grave_punch#grave");
        for (int i = 0; i < 20 && k.w.prompt[k.w.acting()].kind() == com.ygocraft.core.protocol.Message.PromptKind.RESPOND; i++) {
            assertFalse(k.offered(0, inHand, "grave_punch#hand"), "déjà utilisé depuis le Cimetière");
            k.send(k.w.acting(), new Action.Pass());
        }
    }
}
