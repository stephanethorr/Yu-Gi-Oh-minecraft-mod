package com.ygocraft.core;

import com.ygocraft.core.protocol.Message.PromptKind;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** SHSP lot B vu du client : ce qui est proposé, surligné et demandé. */
class ShspBWireTest {
    private static final String YAMATO = "Bujin Yamato", DRAGON = "Blue-Eyes White Dragon";

    @Test void graveyardEffectsAreOfferedOnlyWithABujinAndHighlightLegalTargets() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance boar = k.grave("Bujingi Boar", 0), centi = k.grave("Bujingi Centipede", 0);
        CardInstance attacking = k.mon(DRAGON, 1), defending = k.mon("Mystical Elf", 1, BattlePosition.FACE_UP_DEFENSE);
        CardInstance trap = k.set("Trap Hole", 1);
        k.sync();
        assertFalse(k.offered(0, boar));
        assertFalse(k.offered(0, centi));
        k.mon(YAMATO, 0);
        k.sync();
        assertTrue(k.offered(0, boar));
        assertTrue(k.offered(0, centi));
        assertEquals(java.util.List.of(attacking.uid), k.highlighted(0, boar));
        assertEquals(java.util.List.of(trap.uid), k.highlighted(0, centi));
        assertFalse(k.offered(1, boar));
        k.act(0, boar, attacking);
        k.done();
        assertEquals(ZoneType.BANISHED, k.zone(boar));
    }

    @Test void ibisIsOfferedFromHandWithBujinTargetsOnly() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance ibis = k.hand("Bujingi Ibis", 0), y = k.mon(YAMATO, 0), elf = k.mon("Mystical Elf", 0);
        k.sync();
        assertEquals(java.util.List.of(y.uid), k.highlighted(0, ibis));
        k.act(0, ibis, y);
        k.done();
        assertEquals(ZoneType.GRAVEYARD, k.zone(ibis));
    }

    @Test void crowPromptsOnlyTheDefender() {
        Bp01WireKit k = Bp01WireKit.turn(4);
        CardInstance y = k.mon(YAMATO, 0), big = k.mon(DRAGON, 1), crow = k.hand("Bujingi Crow", 0);
        k.sync();
        k.battle(4);
        k.attack(big, y);
        k.trigger(0, crow);
        k.done();
        assertEquals(ZoneType.GRAVEYARD, k.zone(crow));
    }

    @Test void vividKnightAnswersASpellFromHand() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance v = k.hand("Vivid Knight", 1);
        CardInstance theirs = k.hand("Vivid Knight", 0), book = k.hand("Book of Moon", 0), foe = k.mon("Vivid Knight", 1);
        k.sync();
        assertFalse(k.offered(0, theirs));
        k.act(0, book, foe);
        for (int i = 0; i < 10 && !k.offered(1, v); i++) k.send(k.w.acting(), new Action.Pass());
        assertEquals(PromptKind.RESPOND, k.w.prompt[1].kind());
        assertFalse(k.offered(0, theirs));
        k.act(1, v);
        k.done();
        assertEquals(ZoneType.BANISHED, k.zone(foe));
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(v));
    }

    @Test void rasetsuAsksToRevealASpiritThenHighlightsAttackers() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance r = k.hand("Rasetsu", 0), spirit = k.hand("Otohime", 0), dragon = k.mon(DRAGON, 1);
        k.mon("Mystical Elf", 1, BattlePosition.FACE_UP_DEFENSE);
        k.sync();
        k.normal(r);
        for (int i = 0; i < 10 && k.w.prompt[0].kind() != PromptKind.TRIGGER; i++) k.send(k.w.acting(), new Action.Pass());
        assertEquals(java.util.List.of(dragon.uid), k.highlighted(0, r));
        k.act(0, r, dragon);
        k.done();
        assertEquals(ZoneType.HAND, k.zone(dragon));
    }

    @Test void bigWinShowsTwelveButtons() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        k.mon("Mystical Elf", 0);
        CardInstance trap = k.set("BIG Win!?", 0);
        k.sync();
        k.act(0, trap);
        assertEquals(12, k.question(0).activatable().size());
        k.option(0, 11);
        k.done();
        assertEquals(ZoneType.GRAVEYARD, k.zone(trap));
    }

    @Test void felgrandAndStardustHighlightFaceUpCardsOnly() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance f = k.xyz("Divine Dragon Knight Felgrand", 0, "Mystical Elf", "Mystical Elf"), s = k.mon("Stardust Spark Dragon", 0);
        CardInstance hidden = k.mon("Mystical Elf", 1, BattlePosition.FACE_DOWN_DEFENSE), trap = k.set("Trap Hole", 0);
        CardInstance axe = k.face("Axe of Despair", 0);
        k.sync();
        assertFalse(k.highlighted(0, f).contains(hidden.uid));
        assertTrue(k.highlighted(0, f).contains(s.uid));
        assertTrue(k.highlighted(0, s).contains(axe.uid));
        assertFalse(k.highlighted(0, s).contains(trap.uid));
    }

    @Test void mopSpellsAndGagagatagAreUsableOnlyWhenPossible() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance tag = k.hand("Gagagatag", 0), mirror = k.hand("Bujin Regalia - The Mirror", 0);
        k.sync();
        assertFalse(k.offered(0, tag));
        assertFalse(k.offered(0, mirror));
        k.mon("Gagaga Magician", 0);
        k.sync();
        assertTrue(k.offered(0, tag));
    }
}
