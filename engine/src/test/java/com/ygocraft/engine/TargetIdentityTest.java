package com.ygocraft.engine;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.card.TrapType;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.engine.SummonMechanicsTest.*;
import static com.ygocraft.engine.TestCards.*;
import static org.junit.jupiter.api.Assertions.*;

/** Étape 19 : identité « nouvelle carte » des cibles, choix du joueur pour Fissure en cas d'égalité. */
class TargetIdentityTest {

    /** Magie : « Ciblez 1 monstre ; détruisez-le » (vérifie que la cible est toujours la même carte). */
    static final CardData CHECKED_BREAKER = CardData.spell(74_001L, "Checked Breaker", SpellType.NORMAL, "");
    /** Piège : « Ciblez 1 monstre que vous contrôlez ; bannissez-le, puis Invoquez-le Spécialement » (il revient). */
    static final CardData FLICKER = CardData.trap(74_002L, "Flicker", TrapType.NORMAL, "");
    static final CardData FISSURE = CardData.spell(66788016L, "Fissure", SpellType.NORMAL, "");

    static DuelEngine engine() {
        CardScriptRegistry s = new CardScriptRegistry();
        LobScripts.registerAll(s);
        s.register(SimpleScript.of(CHECKED_BREAKER.id(), EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); })
                .build()));
        s.register(SimpleScript.of(FLICKER.id(), EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    ctx.banish(t);
                    ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_ATTACK);
                })
                .build()));
        DuelEngine e = new DuelEngine(mapRepo(CHECKED_BREAKER, FLICKER, FISSURE, BEAVER_WARRIOR, MYSTIC_HORSEMAN), s, DuelConfig.STANDARD, 4L);
        e.start(new DuelDeck(deck(CHECKED_BREAKER, FISSURE), List.of()), deckOf(BEAVER_WARRIOR, 40), 0);
        return e;
    }

    static CardInstance monster(DuelEngine e, int p, int seq) {
        CardInstance c = e.state().player(p).deck().getFirst();
        e.state().moveCard(c, ZoneType.MONSTER_ZONE, p, seq);
        c.setPosition(BattlePosition.FACE_UP_ATTACK);
        return c;
    }

    static void ok(SubmitResult r) { assertTrue(r.accepted(), () -> "rejected: " + r.errorKey()); }

    @Test
    void aCardThatLeftAndCameBackIsANewCardForPendingEffects() {
        DuelEngine e = engine();
        CardInstance target = monster(e, 1, 0);
        CardInstance flicker = e.state().createCard(FLICKER, 1, ZoneType.HAND);
        e.state().moveCard(flicker, ZoneType.SPELL_TRAP_ZONE, 1, 0);
        flicker.setFaceUp(false);
        flicker.setTurnPlaced(0);                                           // posé avant ce tour : activable
        CardInstance breaker = toHand(e, 0, CHECKED_BREAKER);

        ok(e.submit(0, new Action.Activate(breaker.uid, "activate", List.of(target.uid))));
        ok(e.submit(1, new Action.Activate(flicker.uid, "activate", List.of(target.uid))));   // P1 répond
        ok(e.submit(0, new Action.Pass()));
        ok(e.submit(1, new Action.Pass()));                                 // CL2 (Flicker) puis CL1 (Breaker)
        assertEquals(ZoneType.MONSTER_ZONE, target.zone(), "revenu sur le terrain : c'est une nouvelle carte, Breaker ne la détruit pas");
        assertEquals(ZoneType.GRAVEYARD, breaker.zone(), "la Magie s'est résolue sans effet");
    }

    @Test
    void sameCardStaysValidAndFaceDownMakesANewCard() {
        DuelEngine e = engine();
        CardInstance target = monster(e, 1, 0);
        CardInstance breaker = toHand(e, 0, CHECKED_BREAKER);
        ok(e.submit(0, new Action.Activate(breaker.uid, "activate", List.of(target.uid))));
        ok(e.submit(1, new Action.Pass()));
        ok(e.submit(0, new Action.Pass()));
        assertEquals(ZoneType.GRAVEYARD, target.zone(), "aucune interruption : la cible est détruite");

        CardInstance m = monster(e, 1, 1);
        int before = m.incarnation();
        m.setPosition(BattlePosition.FACE_UP_DEFENSE);
        assertEquals(before, m.incarnation(), "changer de position face recto ne change pas l'identité");
        m.setPosition(BattlePosition.FACE_DOWN_DEFENSE);
        assertNotEquals(before, m.incarnation(), "remise face verso : nouvelle carte");
    }

    @Test
    void fissureAsksWhichMonsterToDestroyOnATie() {
        DuelEngine e = engine();
        CardInstance a = monster(e, 1, 0), b = monster(e, 1, 1);            // deux Beaver Warrior (1200 ATK)
        CardInstance fissure = toHand(e, 0, FISSURE);
        ok(e.submit(0, new Action.Activate(fissure.uid, "activate", List.of())));
        ok(e.submit(1, new Action.Pass()));
        ok(e.submit(0, new Action.Pass()));
        PendingDecision.SelectCards q = assertInstanceOf(PendingDecision.SelectCards.class, e.pendingDecision());
        assertEquals("ygocraft.select.fissure", q.promptKey());
        assertEquals(java.util.Set.of(a.uid, b.uid), new java.util.HashSet<>(q.candidates()));
        ok(e.submit(0, new Action.Select(List.of(b.uid))));
        assertEquals(ZoneType.GRAVEYARD, b.zone(), "le joueur a choisi le second");
        assertEquals(ZoneType.MONSTER_ZONE, a.zone());
    }
}
