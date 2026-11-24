package com.ygocraft.engine;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.state.CardView;
import com.ygocraft.engine.state.DuelView;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.engine.TestCards.*;
import static org.junit.jupiter.api.Assertions.*;

/** Une carte POSÉE n'est visible que de son propriétaire : jamais de l'adversaire ni des spectateurs. */
class HiddenInformationTest {

    @Test
    void setCardsAreHiddenFromOpponentAndSpectators() {
        CardScriptRegistry scripts = new CardScriptRegistry();
        LobScripts.registerAll(scripts);
        DuelEngine e = new DuelEngine(mapRepo(BEAVER_WARRIOR, TRAP_HOLE), scripts, DuelConfig.STANDARD, 1L);
        e.start(new DuelDeck(java.util.Collections.nCopies(20, BEAVER_WARRIOR.id()).stream()
                .flatMap(id -> java.util.stream.Stream.of(id, TRAP_HOLE.id())).toList(), List.of()), deckOf(BEAVER_WARRIOR, 40), 0);

        int monster = e.state().player(0).hand().stream().filter(c -> c.data.isMonster()).findFirst().orElseThrow().uid;
        int trap = e.state().player(0).hand().stream().filter(c -> c.data.isTrap()).findFirst().orElseThrow().uid;
        assertTrue(e.submit(0, new Action.SetMonster(monster, List.of())).accepted());
        assertTrue(e.submit(0, new Action.SetSpellTrap(trap)).accepted());

        for (int viewer : new int[]{1, DuelView.SPECTATOR}) {
            DuelView v = e.viewFor(viewer);
            for (int uid : new int[]{monster, trap}) {
                CardView c = v.cards().stream().filter(x -> x.uid() == uid).findFirst().orElseThrow();
                assertTrue(c.hidden(), "carte posée visible par " + viewer);
                assertEquals(0, c.atk());
            }
        }
        DuelView owner = e.viewFor(0);
        assertFalse(owner.cards().stream().filter(x -> x.uid() == trap).findFirst().orElseThrow().hidden(),
                "le propriétaire voit sa propre carte posée");
        assertEquals(ZoneType.SPELL_TRAP_ZONE, e.state().card(trap).zone());
    }
}
