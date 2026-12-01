package com.ygocraft.engine;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.DuelView;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static com.ygocraft.engine.MrdBatchATest.*;
import static com.ygocraft.engine.MrlBatchFTest.advanceTo;
import static com.ygocraft.engine.TestCards.*;
import static org.junit.jupiter.api.Assertions.*;

/** Bugs signalés le 2026-12-01 : cartes face verso au Cimetière, cibles dans les Cimetières, attaques directes. */
class GraveyardAndDirectAttackTest {
    static final CardData REBORN = CardData.spell(83764718L, "Monster Reborn", SpellType.NORMAL, "");
    static final CardData DIRECT = CardData.monster(58861941L, "Ooguchi", new MonsterData(MonsterFrame.EFFECT, Set.of(),
            Attribute.WATER, MonsterRace.AQUA, 3, 300, 250), "");

    static DuelEngine engine() {
        CardScriptRegistry s = new CardScriptRegistry();
        LobScripts.registerAll(s);
        MrdScripts.registerAll(s);
        DuelEngine e = new DuelEngine(mapRepo(REBORN, DIRECT, BEAVER_WARRIOR), s, DuelConfig.STANDARD, 21L);
        e.start(deckOf(BEAVER_WARRIOR, 40), deckOf(BEAVER_WARRIOR, 40), 0);
        return e;
    }

    @Test
    void cardsSentFromTheHandOrTheDeckAreFaceUpForBothPlayers() {
        DuelEngine e = engine();
        for (ZoneType from : new ZoneType[]{ZoneType.HAND, ZoneType.DECK})
            for (ZoneType to : new ZoneType[]{ZoneType.GRAVEYARD, ZoneType.BANISHED}) {
                var ps = e.state().player(0);
                CardInstance c = (from == ZoneType.HAND ? ps.hand() : ps.deck()).getFirst();
                e.state().moveCard(c, to, 0, -1);
                for (int viewer : new int[]{0, 1, DuelView.SPECTATOR}) {
                    var seen = e.viewFor(viewer).cards().stream().filter(v -> v.uid() == c.uid).findFirst().orElseThrow();
                    assertFalse(seen.hidden(), from + " → " + to + " : visible pour " + viewer);
                    assertTrue(seen.faceUp(), from + " → " + to + " : face recto");
                }
            }
    }

    @Test
    void monsterRebornOffersEveryMonsterOfBothGraveyardsNotOnlyTheTopOne() {
        DuelEngine e = engine();
        java.util.Set<Integer> expected = new java.util.HashSet<>();
        for (int p = 0; p < 2; p++)
            for (int i = 0; i < 2; i++) expected.add(e.state().moveCard(e.state().player(p).hand().getFirst(), ZoneType.GRAVEYARD, p, -1).uid);
        e.state().moveCard(e.state().createCard(REBORN, 0, ZoneType.HAND), ZoneType.GRAVEYARD, 0, -1);   // dessus : pas un monstre
        CardInstance reborn = e.state().createCard(REBORN, 0, ZoneType.HAND);
        ok(e.submit(0, new Action.SetSpellTrap(e.state().createCard(REBORN, 0, ZoneType.HAND).uid)));    // recalcule la décision
        var open = assertInstanceOf(PendingDecision.OpenGameState.class, e.pendingDecision());
        var act = open.activatable().stream().filter(a -> a.uid() == reborn.uid).findFirst().orElseThrow();
        assertEquals(expected, java.util.Set.copyOf(act.targetCandidates()));
    }

    @Test
    void onlyMonstersAllowedToAttackDirectlyAreMarkedAndTheAttackWorks() {
        DuelEngine e = engine();
        CardInstance direct = put(e, DIRECT, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance normal = put(e, BEAVER_WARRIOR, 0, ZoneType.MONSTER_ZONE, 1);
        put(e, BEAVER_WARRIOR, 1, ZoneType.MONSTER_ZONE, 0);
        assertTrue(e.viewFor(0).markersOf(direct.uid).isEmpty(), "pas de marqueur hors de la Battle Phase");
        advanceTo(e, 3, Phase.BATTLE);
        assertEquals(1, marks(e, direct), "Ooguchi peut attaquer directement malgré le monstre adverse");
        assertEquals(0, marks(e, normal), "un monstre ordinaire ne le peut pas");
        ok(e.submit(0, new Action.DeclareAttack(direct.uid, Action.DeclareAttack.DIRECT)));
        MrdBatchBTest.drain(e);
        assertEquals(7700, e.state().player(1).lifePoints());
        assertEquals(0, marks(e, direct), "déjà attaqué ce tour-ci");
    }

    static int marks(DuelEngine e, CardInstance c) {
        return (int) e.viewFor(0).markersOf(c.uid).stream().filter(m -> m.key().equals(DuelView.Marker.DIRECT_ATTACK)).count();
    }
}
