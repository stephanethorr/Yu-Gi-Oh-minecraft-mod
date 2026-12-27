package com.ygocraft.engine;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.engine.SummonMechanicsTest.*;
import static com.ygocraft.engine.TestCards.*;
import static org.junit.jupiter.api.Assertions.*;

/** Choix pendant la résolution (étape 9b-2) : décision SelectCards, rejeu de l'effet, information cachée. */
class ResolutionChoiceTest {

    /** Fusion « à la Polymerization » : choisir le monstre Fusion, puis ses matériels dans la main / sur le terrain. */
    static final CardData CHOICE_FUSION = CardData.spell(71_000L, "Choice Fusion", SpellType.NORMAL, "");
    /** Magie qui modifie le duel PUIS demande un choix : interdit (bug de script). */
    static final CardData BAD_SCRIPT = CardData.spell(71_001L, "Bad Script", SpellType.NORMAL, "");
    /** « Regardez 1 carte de la main de votre adversaire » : les cartes cachées restent cachées pendant le choix. */
    static final CardData PEEK = CardData.spell(71_002L, "Peek", SpellType.NORMAL, "");

    static DuelEngine duel() {
        CardScriptRegistry s = new CardScriptRegistry();
        LobScripts.registerAll(s);
        s.register(SimpleScript.of(CHOICE_FUSION.id(), EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION).resolve(ctx -> {
            var me = ctx.state().player(ctx.controller());
            List<CardInstance> fusions = me.extraDeck();
            CardInstance fusion = ctx.select("ygocraft.select.fusion_monster", fusions, 1, 1).getFirst();
            List<CardInstance> pool = new java.util.ArrayList<>(me.hand());
            pool.remove(ctx.source());
            pool.addAll(me.monsters());
            List<CardInstance> mats = ctx.select("ygocraft.select.fusion_materials",
                    pool.stream().filter(c -> c.data.isMonster()).toList(), 2, 2);
            ctx.fusionSummon(fusion, mats);
        }).build()));
        s.register(SimpleScript.of(BAD_SCRIPT.id(), EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION).resolve(ctx -> {
            ctx.inflictDamage(ctx.opponent(), 100);
            ctx.select("x", ctx.state().player(ctx.controller()).hand(), 1, 1);
        }).build()));
        s.register(SimpleScript.of(PEEK.id(), EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION).resolve(ctx ->
                ctx.select("ygocraft.select.any", ctx.state().player(ctx.opponent()).hand(), 1, 1)).build()));
        DuelEngine e = new DuelEngine(mapRepo(MAT_A, MAT_B, FUSION, CHOICE_FUSION, BAD_SCRIPT, PEEK, BEAVER_WARRIOR),
                s, DuelConfig.STANDARD, 5L);
        e.start(new DuelDeck(deck(MAT_A, MAT_B, CHOICE_FUSION, BAD_SCRIPT, PEEK), List.of(FUSION.id())), deckOf(BEAVER_WARRIOR, 40), 0);
        return e;
    }

    static void ok(SubmitResult r) { assertTrue(r.accepted(), () -> "rejected: " + r.errorKey()); }

    static void activateAndResolve(DuelEngine e, CardInstance spell) {
        ok(e.submit(0, new Action.Activate(spell.uid, "activate", List.of())));
        ok(e.submit(1, new Action.Pass()));
        ok(e.submit(0, new Action.Pass()));
    }

    @Test
    void fusionWithTwoSuccessiveChoices() {
        DuelEngine e = duel();
        CardInstance a = toHand(e, 0, MAT_A), b = toHand(e, 0, MAT_B), spell = toHand(e, 0, CHOICE_FUSION);
        CardInstance fusion = find(e, 0, ZoneType.EXTRA_DECK, FUSION);
        activateAndResolve(e, spell);

        // 1er choix : le monstre Fusion (Extra Deck, visible par son propriétaire)
        PendingDecision.SelectCards q1 = assertInstanceOf(PendingDecision.SelectCards.class, e.pendingDecision());
        assertEquals(0, q1.player());
        assertEquals("ygocraft.select.fusion_monster", q1.promptKey());
        assertEquals(List.of(fusion.uid), q1.candidates());
        assertEquals(List.of(FUSION.id()), q1.shownIds());
        assertEquals(DuelEngine.E_CHAIN_OPEN, e.submit(0, new Action.NextPhase()).errorKey(), "rien d'autre pendant un choix");
        assertEquals(DuelEngine.E_NO_PRIORITY, e.submit(1, new Action.Select(List.of(fusion.uid))).errorKey());
        assertEquals(DuelEngine.E_BAD_SELECTION, e.submit(0, new Action.Select(List.of(a.uid))).errorKey(), "hors des candidats");
        ok(e.submit(0, new Action.Select(List.of(fusion.uid))));

        // 2e choix : les matériels (l'effet a été rejoué jusqu'ici avec la 1re réponse)
        PendingDecision.SelectCards q2 = assertInstanceOf(PendingDecision.SelectCards.class, e.pendingDecision());
        assertEquals("ygocraft.select.fusion_materials", q2.promptKey());
        assertEquals(2, q2.min());
        assertTrue(q2.candidates().containsAll(List.of(a.uid, b.uid)));
        assertEquals(DuelEngine.E_BAD_SELECTION, e.submit(0, new Action.Select(List.of(a.uid))).errorKey(), "il en faut 2");
        SubmitResult r = e.submit(0, new Action.Select(List.of(a.uid, b.uid)));
        ok(r);

        assertEquals(ZoneType.MONSTER_ZONE, fusion.zone(), "Invocation Fusion effectuée après les deux choix");
        assertEquals(ZoneType.GRAVEYARD, a.zone());
        assertEquals(ZoneType.GRAVEYARD, spell.zone(), "la Magie termine sa résolution normalement");
        assertInstanceOf(PendingDecision.OpenGameState.class, e.pendingDecision(), "la chaîne est terminée");
    }

    @Test
    void hiddenCardsStayHiddenAndAChoiceMayComeAfterAChange() {
        DuelEngine e = duel();
        CardInstance peek = toHand(e, 0, PEEK);
        activateAndResolve(e, peek);
        PendingDecision.SelectCards q = assertInstanceOf(PendingDecision.SelectCards.class, e.pendingDecision());
        assertEquals(5, q.candidates().size());
        assertTrue(q.shownIds().stream().allMatch(id -> id == 0L), "la main adverse reste cachée : dos de carte");
        ok(e.submit(0, new Action.Select(List.of(q.candidates().getFirst()))));

        DuelEngine e2 = duel();
        CardInstance bad = toHand(e2, 0, BAD_SCRIPT);
        ok(e2.submit(0, new Action.Activate(bad.uid, "activate", List.of())));
        ok(e2.submit(1, new Action.Pass()));
        SubmitResult asked = e2.submit(0, new Action.Pass());
        ok(asked);
        PendingDecision.SelectCards late = assertInstanceOf(PendingDecision.SelectCards.class, asked.next());
        assertEquals(DuelEngine.E_CHAIN_OPEN, e2.submit(0, new Action.Pass()).errorKey());
        ok(e2.submit(late.player(), new Action.Select(late.candidates().subList(0, late.min()))));
        assertEquals(ZoneType.GRAVEYARD, bad.zone(), "la résolution reprend là où elle s'était arrêtée, puis se termine");
        assertInstanceOf(PendingDecision.OpenGameState.class, e2.pendingDecision());
    }
}
