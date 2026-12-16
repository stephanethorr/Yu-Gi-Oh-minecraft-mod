package com.ygocraft.engine;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static com.ygocraft.engine.MrdBatchATest.put;
import static com.ygocraft.engine.TestCards.*;
import static org.junit.jupiter.api.Assertions.*;

/** « It becomes the End Phase » (Neko Mane King) : les déclencheurs nés de la chaîne sont placés AVANT l'End Phase (EDOPro). */
class FidTriggerOrderTest {
    private static CardData monster(long id, String name) {
        return CardData.monster(id, name, new MonsterData(MonsterFrame.EFFECT, Set.of(), Attribute.LIGHT, MonsterRace.ROCK, 4, 1000, 1000), "");
    }

    static final CardData NEKO = monster(940L, "Neko-like"), SPITE = monster(941L, "Spite"), WATCHER = monster(942L, "Watcher");
    static final CardData STRIKE = CardData.spell(943L, "Strike", SpellType.NORMAL, "");

    private static boolean sentBy(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.SentByEffect s && s.uid() == ctx.source().uid;
    }

    @Test
    void triggersBornInTheChainArePlacedBeforeTheEndPhase() { run(false); }

    @Test
    void aDeclinedOptionalTriggerStillLetsTheEndPhaseBegin() { run(true); }

    private void run(boolean watcherOptional) {
        CardScriptRegistry s = new CardScriptRegistry();
        s.register(SimpleScript.of(NEKO.id(), EffectDefinition.builder("neko", EffectType.TRIGGER)
                .when((ctx, e) -> sentBy(ctx, e) && ctx.state().turnPlayer() != ctx.source().owner).resolve(EffectContext::endPhaseNow).build()));
        s.register(SimpleScript.of(SPITE.id(), EffectDefinition.builder("spite", EffectType.TRIGGER)
                .when(FidTriggerOrderTest::sentBy).resolve(ctx -> ctx.inflictDamage(0, 100)).build()));
        EffectDefinition.Builder watch = EffectDefinition.builder("watch", EffectType.TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.EffectDamage d && d.amount() == 100).resolve(ctx -> ctx.inflictDamage(0, 7));
        s.register(SimpleScript.of(WATCHER.id(), (watcherOptional ? watch.optional() : watch).build()));
        s.register(SimpleScript.of(STRIKE.id(), EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION)
                .resolve(ctx -> List.copyOf(ctx.state().player(ctx.opponent()).monsters()).forEach(ctx::destroy)).build()));
        DuelEngine e = new DuelEngine(mapRepo(NEKO, SPITE, WATCHER, STRIKE, BEAVER_WARRIOR), s, DuelConfig.STANDARD, 5L);
        e.start(deckOf(BEAVER_WARRIOR, 40), deckOf(BEAVER_WARRIOR, 40), 0);
        put(e, NEKO, 1, ZoneType.MONSTER_ZONE, 0);
        put(e, SPITE, 1, ZoneType.MONSTER_ZONE, 1);
        put(e, WATCHER, 1, ZoneType.MONSTER_ZONE, 2);
        CardInstance strike = put(e, STRIKE, 0, ZoneType.HAND, 0);
        List<DuelEvent> log = new ArrayList<>();
        log.addAll(e.submit(0, new Action.Activate(strike.uid, "activate", List.of())).events());
        for (int i = 0; i < 40 && !(e.pendingDecision() instanceof PendingDecision.OpenGameState); i++) {
            SubmitResult r = switch (e.pendingDecision()) {
                case PendingDecision.RespondWindow w -> e.submit(w.player(), new Action.Pass());
                case PendingDecision.PlaceTrigger t -> t.optional() ? e.submit(t.player(), new Action.Pass())
                        : e.submit(t.player(), new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of()));
                default -> throw new AssertionError("inattendu : " + e.pendingDecision());
            };
            assertTrue(r.accepted(), r.errorKey());
            log.addAll(r.events());
        }
        int endPhase = -1, watcherDamage = -1;
        for (int i = 0; i < log.size(); i++) {
            if (log.get(i) instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && endPhase < 0) endPhase = i;
            if (log.get(i) instanceof DuelEvent.EffectDamage d && d.amount() == 7) watcherDamage = i;
        }
        if (watcherOptional) assertEquals(-1, watcherDamage, "refusé");
        else {
            assertTrue(watcherDamage >= 0, "le déclencheur du Watcher est résolu");
            assertTrue(endPhase < 0 || watcherDamage < endPhase, "résolu avant l'End Phase");
        }
        assertTrue(endPhase >= 0, "puis l'End Phase");
    }
}
