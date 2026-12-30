package com.ygocraft.engine;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.LinkArrow;
import com.ygocraft.engine.card.MonsterAbility;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static com.ygocraft.engine.SummonMechanicsTest.*;
import static com.ygocraft.engine.TestCards.*;
import static org.junit.jupiter.api.Assertions.*;

/** Invocations Synchro, Xyz, Lien et Pendule jouées dans le moteur (étape 9b-4). */
class ProcedureSummonTest {

    static final CardData TUNER3 = tuner(73_001L, 3), L4 = lvl(73_002L, 4), L4B = lvl(73_003L, 4), L7 = lvl(73_004L, 7), L8 = lvl(73_005L, 8);
    static final CardData SYNCHRO7 = mon(73_010L, stats(MonsterFrame.SYNCHRO, Set.of(), 7, 0, 0, Set.of(), 0, List.of(), 0));
    static final CardData XYZ4 = mon(73_011L, stats(MonsterFrame.XYZ, Set.of(), 0, 4, 0, Set.of(), 0, List.of(), 2));
    static final CardData LINK2 = mon(73_012L, stats(MonsterFrame.LINK, Set.of(), 0, 0, 2,
            Set.of(LinkArrow.BOTTOM_LEFT, LinkArrow.BOTTOM_RIGHT), 0, List.of(), 2));
    static final CardData SCALE1 = mon(73_020L, stats(MonsterFrame.PENDULUM, Set.of(), 3, 0, 0, Set.of(), 1, List.of(), 0));
    static final CardData SCALE8 = mon(73_021L, stats(MonsterFrame.PENDULUM, Set.of(), 6, 0, 0, Set.of(), 8, List.of(), 0));
    static final CardData PEND5 = mon(73_022L, stats(MonsterFrame.PENDULUM, Set.of(), 5, 0, 0, Set.of(), 4, List.of(), 0));
    static final CardData DARK_HOLE = CardData.spell(53129443L, "Dark Hole", SpellType.NORMAL, "");
    /** « Détachez 1 matériel de votre monstre Xyz ; piochez 1 carte. » */
    static final CardData DETACH = CardData.spell(73_030L, "Detach", SpellType.NORMAL, "");

    static DuelEngine engine(List<Long> extra, CardData... deckCards) {
        CardScriptRegistry s = new CardScriptRegistry();
        LobScripts.registerAll(s);
        s.register(SimpleScript.of(DETACH.id(), EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION).resolve(ctx -> {
            CardInstance xyz = ctx.state().player(ctx.controller()).monsters().stream()
                    .filter(c -> c.data.monster().isXyz()).findFirst().orElseThrow();
            if (ctx.detachMaterials(xyz, 1)) ctx.draw(ctx.controller(), 1);
        }).build()));
        DuelEngine e = new DuelEngine(mapRepo(TUNER3, L4, L4B, L7, L8, SYNCHRO7, XYZ4, LINK2, SCALE1, SCALE8, PEND5, DARK_HOLE, DETACH,
                BEAVER_WARRIOR), s, DuelConfig.STANDARD, 9L);
        List<Long> deck = new ArrayList<>();
        for (CardData c : deckCards) deck.add(c.id());
        while (deck.size() < 40) deck.add(BEAVER_WARRIOR.id());
        e.start(new DuelDeck(deck, extra), deckOf(BEAVER_WARRIOR, 40), 0);
        return e;
    }

    /** Carte du joueur 0 encore dans le deck ou déjà piochée (préparation de test). */
    static CardInstance pick(DuelEngine e, CardData d) {
        CardInstance c = find(e, 0, ZoneType.DECK, d);
        if (c == null) c = find(e, 0, ZoneType.HAND, d);
        assertNotNull(c, "carte introuvable : " + d.name());
        return c;
    }

    static CardInstance inHand(DuelEngine e, CardData d) {
        CardInstance c = pick(e, d);
        if (c.zone() != ZoneType.HAND) e.state().moveCard(c, ZoneType.HAND, 0, -1);
        return c;
    }

    /** Met une carte du deck face recto en attaque dans la zone Monstre {@code seq} (préparation de test). */
    static CardInstance onField(DuelEngine e, CardData d, int seq) {
        CardInstance c = pick(e, d);
        e.state().moveCard(c, ZoneType.MONSTER_ZONE, 0, seq);
        c.setPosition(BattlePosition.FACE_UP_ATTACK);
        return c;
    }

    static void ok(SubmitResult r) { assertTrue(r.accepted(), () -> "rejected: " + r.errorKey()); }

    static CardInstance extra(DuelEngine e, CardData d) { return find(e, 0, ZoneType.EXTRA_DECK, d); }

    @Test
    void synchroSummonUsesOneTunerAndTheSumOfLevels() {
        DuelEngine e = engine(List.of(SYNCHRO7.id()), TUNER3, L4, L4B);
        CardInstance t = onField(e, TUNER3, 0), a = onField(e, L4, 1), b = onField(e, L4B, 2);
        CardInstance s = extra(e, SYNCHRO7);
        assertEquals(DuelEngine.E_MATERIALS, e.submit(0, new Action.ProcedureSummon(s.uid, List.of(a.uid, b.uid), -1)).errorKey(),
                "pas de Syntoniseur");
        SubmitResult r = e.submit(0, new Action.ProcedureSummon(s.uid, List.of(t.uid, a.uid), -1));
        ok(r);
        PendingDecision.SelectCards pos = assertInstanceOf(PendingDecision.SelectCards.class, e.pendingDecision(), "position au choix");
        assertEquals(List.of("ygocraft.option.attack", "ygocraft.option.defense"), pos.optionKeys());
        ok(e.submit(0, new Action.Select(List.of(1))));
        assertEquals(com.ygocraft.engine.state.BattlePosition.FACE_UP_DEFENSE, s.position(), "Synchro en Défense, comme choisi");
        assertEquals(ZoneType.MONSTER_ZONE, s.zone());
        assertTrue(r.events().stream().anyMatch(ev -> ev instanceof DuelEvent.Summoned su && su.uid() == s.uid && su.type() == SummonType.SYNCHRO));
        assertEquals(ZoneType.GRAVEYARD, t.zone());
        assertEquals(ZoneType.GRAVEYARD, a.zone());
        assertTrue(s.properlySummoned());
        assertTrue(s.sequence() < PlayerState.MONSTER_ZONES, "un Synchro peut aller en zone principale (libérée par les matériels)");
    }

    @Test
    void xyzMaterialsBecomeOverlayUnitsAndFollowTheMonster() {
        DuelEngine e = engine(List.of(XYZ4.id()), L4, L4B, L7, DARK_HOLE, DETACH);
        CardInstance a = onField(e, L4, 0), b = onField(e, L4B, 1), c7 = onField(e, L7, 2);
        CardInstance x = extra(e, XYZ4);
        assertEquals(DuelEngine.E_MATERIALS, e.submit(0, new Action.ProcedureSummon(x.uid, List.of(a.uid, c7.uid), -1)).errorKey(),
                "Niveau 7 ≠ Rang 4");
        ok(e.submit(0, new Action.ProcedureSummon(x.uid, List.of(a.uid, b.uid), -1)));
        ok(e.submit(0, new Action.Select(List.of(0))));                       // position : Attaque
        e.submit(1, new Action.Pass());
        assertEquals(ZoneType.MONSTER_ZONE, x.zone());
        assertEquals(2, x.overlayUnits().size());
        assertEquals(ZoneType.OVERLAY, a.zone());
        assertEquals(x.uid, a.sequence(), "l'unité de matériel connaît son porteur");
        assertTrue(e.viewFor(1).cards().stream().anyMatch(v -> v.uid() == a.uid && v.cardId() == L4.id()), "matériels visibles de tous");

        // coût « détacher 1 matériel »
        CardInstance detach = inHand(e, DETACH);
        ok(e.submit(0, new Action.Activate(detach.uid, "activate", List.of())));
        ok(e.submit(1, new Action.Pass()));
        ok(e.submit(0, new Action.Pass()));
        ok(e.submit(0, new Action.Select(List.of(a.uid))));                   // le joueur choisit le Matériel
        assertEquals(ZoneType.GRAVEYARD, a.zone());
        assertEquals(1, x.overlayUnits().size());
        assertEquals(1, e.state().player(0).graveyard().stream().filter(g -> g.data.id() == L4.id() || g.data.id() == L4B.id()).count());

        // le Xyz détruit : ses matériels restants vont au Cimetière avec lui
        CardInstance hole = inHand(e, DARK_HOLE);
        ok(e.submit(0, new Action.Activate(hole.uid, "activate", List.of())));
        ok(e.submit(1, new Action.Pass()));
        ok(e.submit(0, new Action.Pass()));
        assertEquals(ZoneType.GRAVEYARD, x.zone());
        assertTrue(x.overlayUnits().isEmpty());
        assertEquals(ZoneType.GRAVEYARD, b.zone(), "matériel restant : au Cimetière avec le Xyz");
        assertTrue(e.state().allCards().stream().noneMatch(cc -> cc.zone() == ZoneType.OVERLAY));
    }

    @Test
    void linkSummonGoesToAnExtraMonsterZoneAndStaysInAttack() {
        DuelEngine e = engine(List.of(LINK2.id(), LINK2.id()), L4, L4B, L7, L8);
        CardInstance a = onField(e, L4, 0), b = onField(e, L4B, 1);
        CardInstance link = extra(e, LINK2);
        assertEquals(DuelEngine.E_MATERIALS, e.submit(0, new Action.ProcedureSummon(link.uid, List.of(a.uid), -1)).errorKey(),
                "Lien 2 : 2 matériels");
        ok(e.submit(0, new Action.ProcedureSummon(link.uid, List.of(a.uid, b.uid), -1)));
        e.submit(1, new Action.Pass());
        assertEquals(PlayerState.EMZ_LEFT, link.sequence(), "pas de flèche vers une zone principale : zone Monstre Extra");
        assertEquals(DuelEngine.E_INVALID_CARD, e.submit(0, new Action.ChangePosition(link.uid)).errorKey());

        // 2e Lien : plus de zone Extra pour P0, mais les flèches bas-gauche / bas-droite du 1er pointent nos zones 0 et 2
        CardInstance c = onField(e, L7, 3), d = onField(e, L8, 4);
        CardInstance link2 = e.state().player(0).extraDeck().stream().filter(x -> x.data.id() == LINK2.id()).findFirst().orElseThrow();
        ok(e.submit(0, new Action.ProcedureSummon(link2.uid, List.of(c.uid, d.uid), 2)));
        assertEquals(2, link2.sequence(), "zone principale pointée par le premier Lien");
    }

    @Test
    void pendulumSummonOncePerTurnBetweenTheScales() {
        DuelEngine e = engine(List.of(), SCALE1, SCALE8, PEND5, L4, L7, L8);
        CardInstance sc1 = inHand(e, SCALE1), sc8 = inHand(e, SCALE8);
        CardInstance p5 = inHand(e, PEND5), l4 = inHand(e, L4), l8 = inHand(e, L8);
        assertEquals(DuelEngine.E_PENDULUM_SCALES, e.submit(0, new Action.PendulumSummon(List.of(l4.uid))).errorKey(), "Échelles absentes");
        ok(e.submit(0, new Action.ActivatePendulumScale(sc1.uid, PlayerState.PENDULUM_LEFT))); resolveChain(e);
        ok(e.submit(0, new Action.ActivatePendulumScale(sc8.uid, PlayerState.PENDULUM_RIGHT))); resolveChain(e);
        assertEquals(DuelEngine.E_PENDULUM_SCALES, e.submit(0, new Action.PendulumSummon(List.of(l4.uid, l8.uid))).errorKey(),
                "Niveau 8 : pas strictement entre 1 et 8");
        SubmitResult r = e.submit(0, new Action.PendulumSummon(List.of(p5.uid, l4.uid)));
        ok(r);
        assertEquals(2, r.events().stream().filter(ev -> ev instanceof DuelEvent.Summoned s && s.type() == SummonType.PENDULUM).count());
        ok(e.submit(0, new Action.Select(List.of())));
        e.submit(1, new Action.Pass());
        assertFalse(e.state().player(0).normalSummonUsed(), "l'Invocation Pendule n'utilise pas l'Invocation Normale");
        CardInstance l7 = inHand(e, L7);
        assertEquals(DuelEngine.E_ALREADY_SUMMONED, e.submit(0, new Action.PendulumSummon(List.of(l7.uid))).errorKey(), "une fois par tour");

    }

    private static void resolveChain(DuelEngine e) {
        while (!e.state().chain().isEmpty()) e.submit(e.state().priorityPlayer(), new Action.Pass());
    }
}
