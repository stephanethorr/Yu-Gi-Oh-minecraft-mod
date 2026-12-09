package com.ygocraft.engine;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.decision.PendingDecision;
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

    // ================================================================== 24g-2-ter

    static final CardData GEAR = CardData.spell(910011L, "Gear", SpellType.EQUIP, "");
    static final CardData SMASH = CardData.spell(910012L, "Smash", SpellType.NORMAL, "");
    static final CardData SPY = CardData.spell(910013L, "Spy", SpellType.CONTINUOUS, "");
    static final CardData SHIELD = CardData.spell(910014L, "Shield", SpellType.CONTINUOUS, "");
    static final CardData LATER = CardData.spell(910015L, "Later", SpellType.NORMAL, "");
    static final CardData AWAY = CardData.spell(910016L, "Away", SpellType.NORMAL, "");
    /** Ce que SPY a vu : contrôleur des cartes parties du Terrain alors qu'elles étaient équipées (-1 sinon). */
    static final java.util.List<Integer> seen = new java.util.ArrayList<>();

    static DuelEngine engine2() {
        CardScriptRegistry s = new CardScriptRegistry();
        s.register(SimpleScript.of(GEAR.id(), EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION).resolve(ctx -> {
            CardInstance m = ctx.state().player(ctx.controller()).monsters().getFirst();
            ctx.equip(ctx.source(), m, 500, 0);
        }).build()));
        s.register(SimpleScript.of(SMASH.id(), EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION).resolve(ctx ->
                ctx.state().allCards().stream().filter(c -> c.data.id() == GEAR.id() && c.zone().isOnField()).toList()
                        .forEach(ctx::destroy)).build()));
        s.register(SimpleScript.of(SPY.id(), EffectDefinition.builder("spy", EffectType.CONTINUOUS).onEvent((ctx, ev) -> {
            if (ev instanceof com.ygocraft.engine.event.DuelEvent.CardMoved m && m.from() == ZoneType.SPELL_TRAP_ZONE)
                seen.add(ctx.equipControllerWhenItLeftTheField(ctx.state().card(m.uid())));
        }).build()));
        s.register(SimpleScript.of(SHIELD.id(), EffectDefinition.builder("rule", EffectType.CONTINUOUS)
                .restriction(EffectParts.RestrictionKind.UNAFFECTED_BY_SPELLS, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE).build()));
        s.register(SimpleScript.of(LATER.id(), EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION).resolve(ctx ->
                ctx.atEndOfTurn(ctx.state().turnNumber() + 1, c2 -> c2.gainLifePoints(c2.controller(), 100))).build()));
        s.register(SimpleScript.of(AWAY.id(), EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION).resolve(ctx -> {
            for (CardInstance m : ctx.state().player(ctx.opponent()).monsters()) {
                ctx.banish(m);
                ctx.returnToField(m, m.data.id() == TestCards.GAIA.id() ? ctx.controller() : ctx.opponent(), BattlePosition.FACE_DOWN_DEFENSE);
            }
        }).build()));
        DuelEngine e = new DuelEngine(mapRepo(GEAR, SMASH, SPY, SHIELD, LATER, AWAY, TestCards.BEAVER_WARRIOR, TestCards.GAIA), s,
                DuelConfig.STANDARD, 3L);
        e.start(deckOf(TestCards.BEAVER_WARRIOR, 40), deckOf(TestCards.BEAVER_WARRIOR, 40), 0);
        return e;
    }

    static java.util.List<com.ygocraft.engine.event.DuelEvent> cast(DuelEngine e, CardData d, int p) {
        CardInstance c = put(e, d, p, ZoneType.HAND, -1);
        SubmitResult r = e.submit(p, new Action.Activate(c.uid, "activate", java.util.List.of()));
        ok(r);
        java.util.List<com.ygocraft.engine.event.DuelEvent> out = new java.util.ArrayList<>(r.events());
        for (int i = 0; i < 40 && e.pendingDecision() instanceof PendingDecision.RespondWindow w; i++) {
            SubmitResult x = e.submit(w.player(), new Action.Pass());
            ok(x);
            out.addAll(x.events());
        }
        return out;
    }

    /** ÉQUIPER : événement Equipped ; en partant, la carte est connue comme « équipée par » son contrôleur (Morale Boost). */
    @Test
    void equippingIsAnEventAndAnEquipLeavingRemembersItsController() {
        seen.clear();
        DuelEngine e = engine2();
        advanceTo(e, 1, Phase.MAIN1);
        int tp = e.state().turnPlayer();
        faceUp(e, SPY, tp, 4);
        CardInstance beaver = put(e, TestCards.BEAVER_WARRIOR, tp, ZoneType.MONSTER_ZONE, 0);
        var events = cast(e, GEAR, tp);
        assertTrue(events.stream().anyMatch(ev -> ev instanceof com.ygocraft.engine.event.DuelEvent.Equipped q && q.monsterUid() == beaver.uid));
        assertEquals(1700, e.effectiveAtk(beaver));
        cast(e, SMASH, tp);
        assertTrue(seen.contains(tp), "l'Équipement parti était équipé, contrôlé par " + tp + " : " + seen);
        assertTrue(seen.contains(-1), "SMASH elle-même n'équipait rien");
    }

    /** INSENSIBLE AUX MAGIES : le bonus d'une Magie d'Équipement ne s'applique plus (Non-Spellcasting Area). */
    @Test
    void aSpellImmuneMonsterIgnoresItsEquipSpellBonus() {
        DuelEngine e = engine2();
        advanceTo(e, 1, Phase.MAIN1);
        int tp = e.state().turnPlayer();
        CardInstance beaver = put(e, TestCards.BEAVER_WARRIOR, tp, ZoneType.MONSTER_ZONE, 0);
        cast(e, GEAR, tp);
        assertEquals(1700, e.effectiveAtk(beaver));
        CardInstance shield = faceUp(e, SHIELD, tp, 4);
        assertEquals(1200, e.effectiveAtk(beaver));
        e.state().moveCard(shield, ZoneType.GRAVEYARD, tp, -1);
        assertEquals(1700, e.effectiveAtk(beaver), "règle partie : le bonus revient");
    }

    /** FIN DU TOUR N : l'effet différé s'applique à la fin de ce tour-là seulement, même si la carte est au Cimetière. */
    @Test
    void endOfTurnHookFiresAfterThatTurnOnly() {
        DuelEngine e = engine2();
        advanceTo(e, 1, Phase.MAIN1);
        int tp = e.state().turnPlayer();
        cast(e, LATER, tp);
        advanceTo(e, 2, Phase.MAIN2);
        assertEquals(8000, e.state().player(tp).lifePoints(), "ni à la fin du tour 1, ni avant la fin du tour 2");
        advanceTo(e, 3, Phase.MAIN1);
        assertEquals(8100, e.state().player(tp).lifePoints(), "fin du tour 2");
        advanceTo(e, 5, Phase.MAIN1);
        assertEquals(8100, e.state().player(tp).lifePoints(), "une seule fois");
    }

    /** RETOUR SUR LE TERRAIN : position gardée, chez le joueur voulu ; sans zone libre, au Cimetière. */
    @Test
    void returnToFieldKeepsThePositionOrGoesToTheGraveyardWithoutAZone() {
        DuelEngine e = engine2();
        advanceTo(e, 1, Phase.MAIN1);
        int tp = e.state().turnPlayer(), opp = 1 - tp;
        for (int z = 0; z < 5; z++) put(e, TestCards.BEAVER_WARRIOR, tp, ZoneType.MONSTER_ZONE, z);
        CardInstance beaver = put(e, TestCards.BEAVER_WARRIOR, opp, ZoneType.MONSTER_ZONE, 0);
        CardInstance gaia = put(e, TestCards.GAIA, opp, ZoneType.MONSTER_ZONE, 1);
        cast(e, AWAY, tp);
        assertEquals(ZoneType.MONSTER_ZONE, beaver.zone());
        assertEquals(opp, beaver.controller());
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, beaver.position());
        assertEquals(ZoneType.GRAVEYARD, gaia.zone(), "aucune zone libre chez " + tp);
    }

    static final CardData ORDERS = CardData.spell(910017L, "Orders", SpellType.CONTINUOUS, "");

    /** ATTAQUE IMPOSÉE : les monstres face recto passent en Attaque et n'en changent plus ; la Défense imposée l'emporte. */
    @Test
    void forcedAttackTurnsFaceUpMonstersToAttackUnlessDefenseIsForced() {
        CardScriptRegistry s = new CardScriptRegistry();
        s.register(SimpleScript.of(ORDERS.id(), EffectDefinition.builder("rule", EffectType.CONTINUOUS)
                .restriction(EffectParts.RestrictionKind.FORCED_ATTACK, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp()).build()));
        s.register(SimpleScript.of(FROZEN.id(), EffectDefinition.builder("rule", EffectType.CONTINUOUS)
                .restriction(EffectParts.RestrictionKind.FORCED_DEFENSE, (ctx, c) -> c.data.id() == TestCards.GAIA.id()).build()));
        DuelEngine e = new DuelEngine(mapRepo(ORDERS, FROZEN, TestCards.BEAVER_WARRIOR, TestCards.GAIA), s, DuelConfig.STANDARD, 3L);
        e.start(deckOf(TestCards.BEAVER_WARRIOR, 40), deckOf(TestCards.BEAVER_WARRIOR, 40), 0);
        advanceTo(e, 3, Phase.MAIN1);
        int tp = e.state().turnPlayer();
        CardInstance beaver = put(e, TestCards.BEAVER_WARRIOR, tp, ZoneType.MONSTER_ZONE, 0);
        beaver.setPosition(BattlePosition.FACE_UP_DEFENSE);
        CardInstance gaia = put(e, TestCards.GAIA, tp, ZoneType.MONSTER_ZONE, 1);
        gaia.setPosition(BattlePosition.FACE_UP_DEFENSE);
        faceUp(e, ORDERS, tp, 0);
        faceUp(e, FROZEN, tp, 1);
        assertFalse(e.submit(tp, new Action.ChangePosition(beaver.uid)).accepted(), "position imposée : pas de changement");
        ok(e.submit(tp, new Action.NextPhase()));
        assertEquals(BattlePosition.FACE_UP_ATTACK, beaver.position());
        assertEquals(BattlePosition.FACE_UP_DEFENSE, gaia.position(), "Défense imposée : l'emporte");
    }
}
