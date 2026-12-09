package com.ygocraft.engine;

import com.ygocraft.cards.mfc.MfcScripts;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.card.TrapType;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.engine.LonBatchATest.play;
import static com.ygocraft.engine.MrdBatchATest.ok;
import static com.ygocraft.engine.MrdBatchATest.put;
import static com.ygocraft.engine.MrlBatchFTest.advanceTo;
import static com.ygocraft.engine.TestCards.deckOf;
import static com.ygocraft.engine.TestCards.mapRepo;
import static org.junit.jupiter.api.Assertions.*;

/** Règles du moteur ajoutées pour MFC (les cartes elles-mêmes sont testées avec les vraies données dans core). */
class MfcEngineRulesTest {
    static final CardData THUNDER = CardData.trap(91781589L, "Thunder of Ruler", TrapType.NORMAL, "");
    /** Carte de test : l'adversaire saute sa prochaine Battle Phase (comme Great Long Nose). */
    static final CardData SKIP = CardData.spell(900001L, "Skip Battle", SpellType.NORMAL, "");

    static DuelEngine engine() {
        CardScriptRegistry s = new CardScriptRegistry();
        MfcScripts.registerAll(s);
        s.register(SimpleScript.of(SKIP.id(), EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION)
                .resolve(ctx -> ctx.skipNextPhase(ctx.opponent(), Phase.BATTLE)).build()));
        DuelEngine e = new DuelEngine(mapRepo(THUNDER, SKIP, TestCards.BEAVER_WARRIOR), s, DuelConfig.STANDARD, 3L);
        e.start(deckOf(TestCards.BEAVER_WARRIOR, 40), deckOf(TestCards.BEAVER_WARRIOR, 40), 0);
        return e;
    }

    /** Depuis la Main Phase 1 du joueur du tour : y a-t-il une Battle Phase ? */
    static boolean hasBattlePhase(DuelEngine e) {
        ok(e.submit(e.state().turnPlayer(), new Action.NextPhase()));
        return e.state().phase() == Phase.BATTLE;
    }

    /** NO BATTLE PHASE THIS TURN : seulement ce tour-ci, et une Battle Phase à sauter reste à sauter ensuite. */
    @Test
    void noBattlePhaseThisTurnKeepsASkippedBattlePhaseForLater() {
        DuelEngine e = engine();
        CardInstance thunder = put(e, THUNDER, 1, ZoneType.SPELL_TRAP_ZONE, 0);
        thunder.setFaceUp(false);
        advanceTo(e, 2, Phase.MAIN1);
        play(e, 1, put(e, SKIP, 1, ZoneType.HAND, -1));                     // le joueur 0 saute sa prochaine Battle Phase
        advanceTo(e, 3, Phase.STANDBY);
        for (int i = 0; i < 5 && !(e.pendingDecision() instanceof PendingDecision.RespondWindow w && w.player() == 1); i++)
            ok(e.submit(((PendingDecision.RespondWindow) e.pendingDecision()).player(), new Action.Pass()));
        play(e, 1, thunder);
        advanceTo(e, 3, Phase.MAIN1);
        assertFalse(hasBattlePhase(e), "tour 3 : pas de Battle Phase (Thunder of Ruler)");
        advanceTo(e, 5, Phase.MAIN1);
        assertFalse(hasBattlePhase(e), "tour 5 : la Battle Phase sautée l'est maintenant");
        advanceTo(e, 7, Phase.MAIN1);
        assertTrue(hasBattlePhase(e), "tour 7 : Battle Phase normale");
    }
}
