package com.ygocraft.core;

import com.ygocraft.core.protocol.Message.PromptKind;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** DUEA lot C de bout en bout (codec réseau) : effets à information cachée et ce que chaque client voit. */
class DueaCWireTest {

    /** L'adversaire n'a l'identité d'aucune de ces cartes. */
    private static void hidden(Bp01WireKit k, CardInstance... cards) {
        for (CardInstance c : cards)
            assertTrue(k.w.view[1].cards().stream().noneMatch(v -> v.uid() == c.uid && v.cardId() != 0), () -> "visible à l'adversaire : " + c);
    }

    @Test
    void popUpChoosesFromTheDeckWithoutShowingTheOtherCards() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        k.face("Sogen", 1);
        k.w.engine.state().moveCard(k.w.engine.state().player(1).spellTraps().getFirst(), ZoneType.FIELD_ZONE, 1, 0);
        CardInstance yami = k.deck("Yami", 0), umi = k.deck("Umiiruka", 0), pop = k.hand("Pop-Up", 0);
        k.sync();
        assertTrue(k.offered(0, pop));
        k.act(0, pop);
        k.pass();
        assertEquals(PromptKind.WAIT, k.w.prompt[1].kind());
        assertTrue(k.w.prompt[1].activatable().isEmpty(), "rien du Deck dans l'invite adverse");
        k.pick(0, yami);
        k.done();
        assertEquals(ZoneType.FIELD_ZONE, k.zone(yami));
        hidden(k, umi);
    }

    @Test
    void yangZingHeirSearchesTheDeckPrivately() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance suanni = k.mon(DueaCTest.SUANNI, 0), bian = k.deck(DueaCTest.BIAN, 0), bixi = k.deck(DueaCTest.BIXI, 0);
        CardInstance hole = k.hand("Dark Hole", 0);
        k.sync();
        k.act(0, hole);
        k.trigger(0, suanni);
        k.pick(0, bian);
        k.done();
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(bian));
        hidden(k, bixi);
    }

    @Test
    void pathDrawsStayHidden() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance a = k.grave(DueaCTest.SUANNI, 0), b = k.grave(DueaCTest.BIAN, 0), c = k.grave(DueaCTest.BIXI, 0);
        CardInstance path = k.hand("Yang Zing Path", 0);
        k.sync();
        k.act(0, path, a, b, c);
        k.pass();
        k.done();
        assertEquals(2, k.w.engine.state().player(0).hand().size());
        hidden(k, k.w.engine.state().player(0).hand().toArray(CardInstance[]::new));
    }

    @Test
    void pranaOffersNoMonsterSetToTheOpponent() {
        Bp01WireKit k = Bp01WireKit.turn(4);
        k.face("Yang Zing Prana", 0);
        for (String n : new String[]{DueaCTest.BIAN, DueaCTest.BIXI, DueaCTest.PULAO, DueaCTest.SUANNI}) k.grave(n, 0);
        CardInstance card = k.hand("Beaver Warrior", 1);
        k.sync();
        assertEquals(PromptKind.OPEN, k.w.prompt[1].kind());
        assertFalse(k.w.engine.submit(1, new Action.SetMonster(card.uid, List.of(), Action.ANY_ZONE)).accepted());
        k.normal(card);
        assertEquals(BattlePosition.FACE_UP_ATTACK, k.now(card).position());
    }
}
