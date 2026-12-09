package com.ygocraft.engine;

import com.ygocraft.cards.mfc.MfcScripts;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.card.TrapType;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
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
    /** Cartes de test : les deux règles de Rivalry of Warlords et de Remove Brainwashing, face recto. */
    static final CardData ONE_TYPE = CardData.spell(900002L, "One Type", SpellType.CONTINUOUS, "");
    static final CardData TO_OWNERS = CardData.spell(900003L, "To Owners", SpellType.CONTINUOUS, "");
    /** Carte de test : l'adversaire saute sa prochaine Battle Phase (comme Great Long Nose). */
    static final CardData SKIP = CardData.spell(900001L, "Skip Battle", SpellType.NORMAL, "");

    static DuelEngine engine() {
        CardScriptRegistry s = new CardScriptRegistry();
        MfcScripts.registerAll(s);
        s.register(SimpleScript.of(SKIP.id(), EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION)
                .resolve(ctx -> ctx.skipNextPhase(ctx.opponent(), Phase.BATTLE)).build()));
        s.register(SimpleScript.of(ONE_TYPE.id(), EffectDefinition.builder("rule", EffectType.CONTINUOUS)
                .restriction(EffectParts.RestrictionKind.ONE_TYPE_PER_PLAYER, EffectParts.CardFilter.ANY).build()));
        s.register(SimpleScript.of(TO_OWNERS.id(), EffectDefinition.builder("rule", EffectType.CONTINUOUS)
                .restriction(EffectParts.RestrictionKind.CONTROL_TO_OWNERS, EffectParts.CardFilter.ANY).build()));
        DuelEngine e = new DuelEngine(mapRepo(THUNDER, SKIP, ONE_TYPE, TO_OWNERS, TestCards.BEAVER_WARRIOR, TestCards.GAIA,
                TestCards.MYSTIC_HORSEMAN), s, DuelConfig.STANDARD, 3L);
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

    /** Action quelconque acceptée (les règles sans chaîne sont appliquées après chaque action). */
    static void anyAction(DuelEngine e, CardInstance m) {
        ok(e.submit(m.controller(), new Action.ChangePosition(m.uid)));
    }

    /** UN SEUL TYPE PAR JOUEUR : choix du Type gardé s'il y en a plusieurs, puis ce Type est gardé sans nouvelle question. */
    @Test
    void oneTypePerPlayerAsksOnceThenKeepsTheChosenType() {
        DuelEngine e = engine();
        advanceTo(e, 1, Phase.MAIN1);
        int tp = e.state().turnPlayer();
        CardInstance gaia = put(e, TestCards.GAIA, tp, ZoneType.MONSTER_ZONE, 0);
        CardInstance horse = put(e, TestCards.MYSTIC_HORSEMAN, tp, ZoneType.MONSTER_ZONE, 1);
        put(e, ONE_TYPE, tp, ZoneType.SPELL_TRAP_ZONE, 0).setFaceUp(true);
        anyAction(e, horse);
        PendingDecision.SelectCards q = assertInstanceOf(PendingDecision.SelectCards.class, e.pendingDecision());
        assertEquals("ygocraft.select.rivalry_type", q.promptKey());
        assertEquals(tp, q.player());
        assertFalse(e.submit(tp, new Action.NextPhase()).accepted(), "le choix d'abord");
        ok(e.submit(tp, new Action.Select(java.util.List.of(horse.uid))));
        assertEquals(ZoneType.GRAVEYARD, gaia.zone(), "l'autre Type est envoyé au Cimetière");
        CardInstance gaia2 = put(e, TestCards.GAIA, tp, ZoneType.MONSTER_ZONE, 2);
        CardInstance horse2 = put(e, TestCards.MYSTIC_HORSEMAN, tp, ZoneType.MONSTER_ZONE, 3);
        anyAction(e, horse2);
        assertFalse(e.pendingDecision() instanceof PendingDecision.SelectCards, "Type déjà choisi : pas de question");
        assertEquals(ZoneType.GRAVEYARD, gaia2.zone());
        assertEquals(ZoneType.MONSTER_ZONE, horse.zone());
    }

    /** CONTRÔLE AUX PROPRIÉTAIRES : rendu tant que la règle s'applique, repris ensuite (contrôle permanent). */
    @Test
    void controlReturnsToOwnersWhileTheRuleApplies() {
        DuelEngine e = engine();
        advanceTo(e, 1, Phase.MAIN1);
        int tp = e.state().turnPlayer(), opp = 1 - tp;
        CardInstance gaia = put(e, TestCards.GAIA, opp, ZoneType.MONSTER_ZONE, 0);
        assertTrue(e.state().switchControl(gaia, tp));
        CardInstance rule = put(e, TO_OWNERS, opp, ZoneType.SPELL_TRAP_ZONE, 0);
        rule.setFaceUp(true);
        anyAction(e, put(e, TestCards.BEAVER_WARRIOR, tp, ZoneType.MONSTER_ZONE, 3));
        assertEquals(opp, gaia.controller(), "rendu à son propriétaire");
        e.state().moveCard(rule, ZoneType.GRAVEYARD, opp, -1);
        anyAction(e, put(e, TestCards.BEAVER_WARRIOR, tp, ZoneType.MONSTER_ZONE, 4));
        assertEquals(tp, gaia.controller(), "règle partie : le contrôle repart");
    }
}
