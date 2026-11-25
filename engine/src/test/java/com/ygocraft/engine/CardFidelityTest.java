package com.ygocraft.engine;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static com.ygocraft.engine.MrdBatchATest.*;
import static com.ygocraft.engine.MrdBatchBTest.drain;
import static com.ygocraft.engine.TestCards.*;
import static org.junit.jupiter.api.Assertions.*;

/** Interactions exactes (étape 22d) : timing officiel des effets corrigés, un test par correction. */
class CardFidelityTest {
    static CardData eff(long id, String name, MonsterRace race, int atk, int def) {
        return CardData.monster(id, name, new MonsterData(MonsterFrame.EFFECT, Set.of(), Attribute.DARK, race, 4, atk, def), "");
    }

    static final CardData JUGGLER = eff(70138455L, "Blast Juggler", MonsterRace.MACHINE, 800, 900);
    static final CardData DARK_ELF = eff(21417692L, "Dark Elf", MonsterRace.SPELLCASTER, 2000, 800);
    static final CardData WEAK = CardData.monster(31L, "Weak", new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.EARTH,
            MonsterRace.BEAST, 2, 700, 500), "");

    static DuelEngine engine() {
        CardScriptRegistry s = new CardScriptRegistry();
        LobScripts.registerAll(s);
        MrdScripts.registerAll(s);
        DuelEngine e = new DuelEngine(mapRepo(JUGGLER, DARK_ELF, WEAK, BEAVER_WARRIOR), s, DuelConfig.STANDARD, 9L);
        e.start(deckOf(BEAVER_WARRIOR, 40), deckOf(BEAVER_WARRIOR, 40), 0);
        return e;
    }

    static boolean canActivate(DuelEngine e, int player, CardInstance c) {
        return e.activatable(player).stream().anyMatch(a -> a.uid() == c.uid);
    }

    @Test
    void blastJugglerIsAnIgnitionEffectUsableOnlyDuringYourStandbyPhase() {
        DuelEngine e = engine();
        CardInstance juggler = put(e, JUGGLER, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance weak1 = put(e, WEAK, 1, ZoneType.MONSTER_ZONE, 0);
        CardInstance weak2 = put(e, WEAK, 1, ZoneType.MONSTER_ZONE, 1);
        assertFalse(canActivate(e, 0, juggler), "pas en Main Phase");
        // jusqu'à la Standby Phase du tour 3 (P0) : la fenêtre de phase s'ouvre parce que Blast Juggler peut s'activer
        boolean reached = false;
        for (int i = 0; i < 80 && !reached; i++) {
            PendingDecision d = e.pendingDecision();
            if (e.state().turnNumber() == 3 && e.state().phase() == Phase.STANDBY
                    && d instanceof PendingDecision.RespondWindow w && w.player() == 0) { reached = true; break; }
            if (e.state().turnNumber() == 2 && e.state().phase() == Phase.STANDBY && d instanceof PendingDecision.RespondWindow w2)
                assertFalse(canActivate(e, w2.player(), juggler), "pas pendant la Standby Phase adverse");
            if (d instanceof PendingDecision.RespondWindow w) ok(e.submit(w.player(), new Action.Pass()));
            else if (d instanceof PendingDecision.DiscardExcess x) ok(e.submit(x.player(), new Action.Discard(x.handUids().subList(0, x.count()))));
            else ok(e.submit(e.state().turnPlayer(), new Action.NextPhase()));
        }
        assertTrue(reached, "la Standby Phase du tour 3 offre une fenêtre");
        assertTrue(canActivate(e, 0, juggler));
        ok(e.submit(0, new Action.Activate(juggler.uid, "juggle", List.of())));
        assertEquals(ZoneType.GRAVEYARD, juggler.zone(), "se sacrifie comme coût");
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, weak1.zone());
        assertEquals(ZoneType.GRAVEYARD, weak2.zone(), "détruit 2 monstres face recto de 1000 ATK ou moins");
        assertEquals(Phase.MAIN1, e.state().phase(), "le tour continue après la Standby Phase");
    }

    @Test
    void darkElfPaysItsAttackCostAtDeclarationWithoutAChain() {
        DuelEngine e = engine();
        CardInstance elf = put(e, DARK_ELF, 0, ZoneType.MONSTER_ZONE, 0);
        toBattle(e);
        int before = e.state().player(0).lifePoints();
        ok(e.submit(0, new Action.DeclareAttack(elf.uid, Action.DeclareAttack.DIRECT)));
        assertEquals(before - 1000, e.state().player(0).lifePoints(), "coût payé dès la déclaration, avant toute réponse");
        assertTrue(e.state().chain().isEmpty(), "un coût d'attaque n'utilise pas la chaîne");
        drain(e);
        assertEquals(8000 - 2000, e.state().player(1).lifePoints());

        DuelEngine f = engine();
        CardInstance elf2 = put(f, DARK_ELF, 0, ZoneType.MONSTER_ZONE, 0);
        toBattle(f);
        com.ygocraft.engine.state.StateTestAccess.setLifePoints(f.state().player(0), 900);
        assertFalse(f.submit(0, new Action.DeclareAttack(elf2.uid, Action.DeclareAttack.DIRECT)).accepted(),
                "moins de 1000 LP : impossible d'attaquer");
        assertEquals(900, f.state().player(0).lifePoints());
    }
}
