package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.PgdBatchBTest.until;
import static org.junit.jupiter.api.Assertions.*;

/** RDS, lot D : Dekoichi, Fruits of Kozaky's Studies, Thestalos, Lighten the Load, Roc from the Valley of Haze, Mind Haxorz. */
class RdsBatchDTest {

    @Test
    void dekoichiDrawsOneMorePerFaceUpBokoichi() {
        RealDuel d = new RealDuel();
        CardInstance deko = d.monster("Dekoichi the Battlechanted Locomotive", 0, BattlePosition.FACE_DOWN_DEFENSE);
        d.monster("Bokoichi the Freightening Car", 0);
        d.advanceTo(3, Phase.MAIN1);
        int hand = d.handSize(0);
        d.ok(0, new Action.FlipSummon(deko.uid));
        d.settle();
        assertEquals(hand + 2, d.handSize(0));
    }

    @Test
    void fruitsOfKozakysStudiesKeepsTheSameTopThreeCards() {
        RealDuel d = new RealDuel();
        CardInstance fruits = d.setCard("Fruits of Kozaky's Studies", 0);
        d.advanceTo(1, Phase.MAIN1);
        var top = d.e.state().player(0).deck().subList(0, 3).stream().map(c -> c.uid).sorted().toList();
        int size = d.e.state().player(0).deck().size();
        d.activate(0, fruits);
        d.settle();
        assertEquals(size, d.e.state().player(0).deck().size());
        assertEquals(top, d.e.state().player(0).deck().subList(0, 3).stream().map(c -> c.uid).sorted().toList());
    }

    @Test
    void thestalosDiscardsAtRandomAndBurnsByLevel() {
        RealDuel d = new RealDuel();
        CardInstance tribute = d.monster("Mystical Elf", 0);
        CardInstance thestalos = d.hand("Thestalos the Firestorm Monarch", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.ok(0, new Action.NormalSummon(thestalos.uid, List.of(tribute.uid)));
        d.settle();
        var discarded = d.events(DuelEvent.CardDiscarded.class).stream().filter(x -> x.player() == 1).toList();
        assertEquals(1, discarded.size());
        CardInstance c = d.e.state().card(discarded.getFirst().uid());
        assertEquals(8000 - (c.data.isMonster() ? c.data.monster().level() * 100 : 0), d.lp(1));
    }

    @Test
    void lightenTheLoadShufflesAHighLevelMonsterAndDraws() {
        RealDuel d = new RealDuel();
        CardInstance load = d.hand("Lighten the Load", 0);
        CardInstance dm = d.hand("Dark Magician", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, load);
        d.settle();
        int hand = d.handSize(0);
        d.activate(0, d.e.state().card(load.uid), "lighten");
        d.settle();
        assertTrue(d.e.state().player(0).deck().stream().anyMatch(c -> c.data.name().equals("Dark Magician")));
        assertEquals(hand, d.handSize(0), "1 rendue, 1 piochée");
        assertTrue(d.offer(0, d.e.state().card(load.uid), "lighten").isEmpty(), "une fois par tour");
    }

    @Test
    void rocGoesBackToTheDeckWhenDiscardedFromTheHand() {
        RealDuel d = new RealDuel();
        CardInstance roc = d.hand("Roc from the Valley of Haze", 0);
        CardInstance md = d.hand("Malice Dispersion", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, md);
        until(d, "ygocraft.select.discard_cost");
        d.ok(0, new Action.Select(List.of(roc.uid)));
        d.settle();
        assertTrue(d.e.state().player(0).deck().stream().anyMatch(c -> c.data.name().equals("Roc from the Valley of Haze")));
    }

    @Test
    void mindHaxorzRevealsTheOpponentsHandAndSetCards() {
        RealDuel d = new RealDuel();
        CardInstance haxorz = d.setCard("Mind Haxorz", 0);
        CardInstance set = d.setCard("Trap Hole", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, haxorz);
        d.settle();
        assertEquals(8000 - 500, d.lp(0));
        var shown = d.events(DuelEvent.CardRevealed.class).stream().map(DuelEvent.CardRevealed::uid).toList();
        assertTrue(shown.contains(set.uid));
        assertTrue(shown.containsAll(d.e.state().player(1).hand().stream().map(c -> c.uid).toList()));
    }
}
