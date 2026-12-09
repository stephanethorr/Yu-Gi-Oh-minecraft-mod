package com.ygocraft.engine;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.engine.LonBatchATest.toBattleStep;
import static com.ygocraft.engine.MrdBatchATest.ok;
import static com.ygocraft.engine.MrdBatchBTest.drain;
import static com.ygocraft.engine.MrdBatchATest.put;
import static com.ygocraft.engine.MrlBatchFTest.advanceTo;
import static com.ygocraft.engine.TestCards.deckOf;
import static com.ygocraft.engine.TestCards.mapRepo;
import static org.junit.jupiter.api.Assertions.*;

/** Règles du moteur ajoutées pour DCR (les cartes elles-mêmes sont testées avec les vraies données dans core). */
class DcrEngineRulesTest {
    static final CardData BURN = CardData.spell(910001L, "Burn", SpellType.NORMAL, "");
    /** Cartes de test face recto : chacune pose une des règles ajoutées. */
    static final CardData NO_BURN = CardData.spell(910002L, "No Burn", SpellType.CONTINUOUS, "");
    static final CardData THOUSAND = CardData.spell(910003L, "Thousand", SpellType.CONTINUOUS, "");
    static final CardData FROZEN = CardData.spell(910004L, "Frozen", SpellType.CONTINUOUS, "");

    static DuelEngine engine() {
        CardScriptRegistry s = new CardScriptRegistry();
        s.register(SimpleScript.of(BURN.id(), EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION)
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 500)).build()));
        s.register(SimpleScript.of(NO_BURN.id(), EffectDefinition.builder("rule", EffectType.CONTINUOUS)
                .restriction(EffectParts.RestrictionKind.CANNOT_BE_ACTIVATED, (ctx, c) -> c.data.id() == BURN.id()).build()));
        s.register(SimpleScript.of(THOUSAND.id(), EffectDefinition.builder("rule", EffectType.CONTINUOUS)
                .restriction(EffectParts.RestrictionKind.BATTLE_DAMAGE_DEALT_IS_1000,
                        (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller()).build()));
        s.register(SimpleScript.of(FROZEN.id(), EffectDefinition.builder("rule", EffectType.CONTINUOUS)
                .restriction(EffectParts.RestrictionKind.CANNOT_CHANGE_POSITION, EffectParts.CardFilter.ANY).build()));
        DuelEngine e = new DuelEngine(mapRepo(BURN, NO_BURN, THOUSAND, FROZEN, TestCards.BEAVER_WARRIOR, TestCards.GAIA), s,
                DuelConfig.STANDARD, 3L);
        e.start(deckOf(TestCards.BEAVER_WARRIOR, 40), deckOf(TestCards.BEAVER_WARRIOR, 40), 0);
        return e;
    }

    static CardInstance faceUp(DuelEngine e, CardData d, int p, int zone) {
        CardInstance c = put(e, d, p, ZoneType.SPELL_TRAP_ZONE, zone);
        c.setFaceUp(true);
        return c;
    }

    /** CARTE NON ACTIVABLE : refusée tant que la règle s'applique, activable ensuite. */
    @Test
    void cannotBeActivatedBlocksOnlyThatCardWhileTheRuleApplies() {
        DuelEngine e = engine();
        advanceTo(e, 1, Phase.MAIN1);
        int tp = e.state().turnPlayer();
        CardInstance rule = faceUp(e, NO_BURN, tp, 0);
        CardInstance burn = put(e, BURN, tp, ZoneType.HAND, -1);
        assertTrue(e.activatable(tp).stream().noneMatch(a -> a.uid() == burn.uid), "non proposée");
        assertFalse(e.submit(tp, new Action.Activate(burn.uid, "activate", java.util.List.of())).accepted());
        e.state().moveCard(rule, ZoneType.GRAVEYARD, tp, -1);
        assertTrue(e.activatable(tp).stream().anyMatch(a -> a.uid() == burn.uid), "règle partie : proposée");
    }

    /** DOMMAGES DE COMBAT = 1000 : seulement ceux que le monstre inflige à l'adversaire. */
    @Test
    void battleDamageDealtIsAThousandOnlyForTheOpponent() {
        DuelEngine e = engine();
        advanceTo(e, 3, Phase.MAIN1);
        int tp = e.state().turnPlayer(), opp = 1 - tp;
        faceUp(e, THOUSAND, tp, 0);
        CardInstance beaver = put(e, TestCards.BEAVER_WARRIOR, tp, ZoneType.MONSTER_ZONE, 0);
        CardInstance beaver2 = put(e, TestCards.BEAVER_WARRIOR, tp, ZoneType.MONSTER_ZONE, 1);
        toBattleStep(e, 3);
        ok(e.submit(tp, new Action.DeclareAttack(beaver.uid, Action.DeclareAttack.DIRECT)));
        drain(e);
        assertEquals(8000 - 1000, e.state().player(opp).lifePoints(), "1200 devient 1000");
        CardInstance gaia = put(e, TestCards.GAIA, opp, ZoneType.MONSTER_ZONE, 0);
        ok(e.submit(tp, new Action.DeclareAttack(beaver2.uid, gaia.uid)));
        drain(e);
        assertEquals(8000 - 1100, e.state().player(tp).lifePoints(), "dommages subis par son contrôleur : inchangés");
    }

    /** POSITIONS FIGÉES : l'Invocation Flip est aussi refusée (référence EDOPro, Gravity Axe - Grarl). */
    @Test
    void frozenPositionsAlsoForbidFlipSummons() {
        DuelEngine e = engine();
        advanceTo(e, 1, Phase.MAIN1);
        int tp = e.state().turnPlayer();
        CardInstance rule = faceUp(e, FROZEN, tp, 0);
        CardInstance hidden = put(e, TestCards.BEAVER_WARRIOR, tp, ZoneType.MONSTER_ZONE, 0);
        hidden.setPosition(BattlePosition.FACE_DOWN_DEFENSE);
        assertFalse(e.submit(tp, new Action.FlipSummon(hidden.uid)).accepted());
        e.state().moveCard(rule, ZoneType.GRAVEYARD, tp, -1);
        ok(e.submit(tp, new Action.FlipSummon(hidden.uid)));
        assertEquals(BattlePosition.FACE_UP_ATTACK, hidden.position());
    }
}
