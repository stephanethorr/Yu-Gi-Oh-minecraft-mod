package com.ygocraft.engine;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.cards.mrl.MrlScripts;
import com.ygocraft.cards.psv.PsvScripts;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static com.ygocraft.engine.MrdBatchATest.*;
import static com.ygocraft.engine.MrlBatchFTest.advanceTo;
import static com.ygocraft.engine.TestCards.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Vocabulaire des cartes (demandé le 2026-12-01) : cibler ou non, détruire / envoyer au Cimetière / sacrifier /
 * défausser / bannir, coût ou effet, « Quand… vous pouvez » (peut manquer son moment) ou « Si… ».
 */
class WordingRulesTest {
    static CardData mon(long id, String name, int atk) {
        return CardData.monster(id, name, new MonsterData(MonsterFrame.EFFECT, Set.of(), Attribute.LIGHT, MonsterRace.ROCK, 4, atk, 1000), "");
    }

    static final CardData SAFE = mon(900L, "Intouchable", 1000);
    static final CardData WHEN = mon(901L, "Quand", 1000), IF = mon(902L, "Si", 1000);
    static final CardData TARGET_DESTROY = CardData.spell(910L, "Cible et détruit", SpellType.NORMAL, "");
    static final CardData DESTROY_ALL = CardData.spell(911L, "Détruit tout", SpellType.NORMAL, "");
    static final CardData SEND = CardData.spell(912L, "Envoie tout", SpellType.NORMAL, "");
    static final CardData TRIBUTE = CardData.spell(913L, "Sacrifice en coût", SpellType.NORMAL, "");
    static final CardData QUICK_DESTROY = CardData.spell(914L, "Détruit (rapide)", SpellType.QUICK_PLAY, "");
    static final CardData SEND_HAND = CardData.spell(915L, "Envoie la main", SpellType.NORMAL, "");
    static final CardData THEN_GAIN = CardData.spell(916L, "Détruit puis gagne", SpellType.NORMAL, "");
    static final CardData AND_GAIN = CardData.spell(917L, "Détruit et gagne", SpellType.NORMAL, "");
    static final CardData THEN_NOTHING = CardData.spell(918L, "Détruit puis rien", SpellType.NORMAL, "");
    static final CardData SNAKE = mon(11324436L, "Electric Snake", 800);
    static final CardData CONFISCATION = CardData.spell(17375316L, "Confiscation", SpellType.NORMAL, "");
    static final CardData SWORDS = CardData.spell(72302403L, "Swords of Revealing Light", SpellType.NORMAL, "");

    static SimpleScript spell(long id, Targeting t, Cost cost, EffectParts.Resolution r) {
        var b = EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION).target(t).resolve(r);
        return SimpleScript.of(id, cost == null ? b.build() : b.cost(cost).build());
    }

    static EffectDefinition sent(boolean when) {
        var b = EffectDefinition.builder("sent", EffectType.TRIGGER).optional()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD)
                .resolve(ctx -> ctx.gainLifePoints(ctx.controller(), 100));
        return when ? b.canMissTiming().build() : b.build();
    }

    static DuelEngine engine(RestrictionKind kind) {
        CardScriptRegistry s = new CardScriptRegistry();
        LobScripts.registerAll(s);
        MrdScripts.registerAll(s);
        MrlScripts.registerAll(s);
        PsvScripts.registerAll(s);
        if (kind != null) s.register(SimpleScript.of(SAFE.id(), EffectDefinition.builder("safe", EffectType.CONTINUOUS)
                .restriction(kind, Filters.self()).build()));
        s.register(SimpleScript.of(WHEN.id(), sent(true)));
        s.register(SimpleScript.of(IF.id(), sent(false)));
        s.register(spell(910L, Targeting.exactly(1, Filters.monsterOnField()), null, ctx -> ctx.destroy(ctx.target(0))));
        s.register(spell(914L, Targeting.exactly(1, Filters.monsterOnField()), null, ctx -> ctx.destroy(ctx.target(0))));
        s.register(spell(911L, Targeting.NONE, null, ctx -> ctx.state().monstersOnField().forEach(ctx::destroy)));
        s.register(spell(916L, Targeting.NONE, null, ctx -> { ctx.state().monstersOnField().forEach(ctx::destroy); ctx.then(); ctx.gainLifePoints(ctx.controller(), 100); }));
        s.register(spell(917L, Targeting.NONE, null, ctx -> { ctx.state().monstersOnField().forEach(ctx::destroy); ctx.gainLifePoints(ctx.controller(), 100); }));
        s.register(spell(918L, Targeting.NONE, null, ctx -> { ctx.state().monstersOnField().forEach(ctx::destroy); ctx.then(); }));
        s.register(spell(912L, Targeting.NONE, null, ctx -> ctx.state().monstersOnField().forEach(ctx::sendToGraveyard)));
        s.register(spell(913L, Targeting.NONE, Cost.choose("k", ctx -> ctx.state().player(ctx.controller()).monsters(), 1,
                (ctx, chosen) -> chosen.forEach(ctx::tribute)), ctx -> {}));
        s.register(spell(915L, Targeting.NONE, null, ctx -> List.copyOf(ctx.state().player(ctx.opponent()).hand()).forEach(ctx::sendToGraveyard)));
        DuelEngine e = new DuelEngine(mapRepo(SAFE, WHEN, IF, GAIA6, TARGET_DESTROY, DESTROY_ALL, SEND, TRIBUTE, QUICK_DESTROY, SEND_HAND, SNAKE,
                CONFISCATION, SWORDS, THEN_GAIN, AND_GAIN, THEN_NOTHING, BEAVER_WARRIOR), s, DuelConfig.STANDARD, 31L);
        e.start(deckOf(BEAVER_WARRIOR, 40), deckOf(BEAVER_WARRIOR, 40), 0);
        return e;
    }

    /** Active puis résout tout ; renvoie les événements et note si un déclencheur a été proposé. */
    static List<DuelEvent> play(DuelEngine e, CardData card, List<Integer> targets, List<Integer> triggersSeen) {
        List<DuelEvent> all = new ArrayList<>();
        var r = e.submit(0, new Action.Activate(e.state().createCard(card, 0, ZoneType.HAND).uid, "activate", targets));
        ok(r);
        all.addAll(r.events());
        for (int i = 0; i < 40; i++) {
            PendingDecision d = e.pendingDecision();
            if (d instanceof PendingDecision.PlaceTrigger t) {
                triggersSeen.add(t.trigger().uid());
                r = e.submit(t.player(), t.optional() ? new Action.Pass()                    // obligatoire : pas de refus possible
                        : new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of()));
            }
            else if (d instanceof PendingDecision.SelectCards x) {
                var snake = x.candidates().stream().filter(u -> e.state().card(u) != null && e.state().card(u).data.id() == SNAKE.id()).limit(1).toList();
                r = e.submit(x.player(), new Action.Select(snake.isEmpty() ? x.candidates().subList(0, x.min()) : snake));
            } else if (d instanceof PendingDecision.RespondWindow w) r = e.submit(w.player(), new Action.Pass());
            else break;
            ok(r);
            all.addAll(r.events());
        }
        return all;
    }

    static boolean destroyed(List<DuelEvent> events, CardInstance c) {
        return events.stream().anyMatch(x -> x instanceof DuelEvent.CardDestroyed d && d.uid() == c.uid);
    }

    @Test
    void cannotBeTargetedStopsOnlyEffectsThatTarget() {
        for (RestrictionKind kind : new RestrictionKind[]{RestrictionKind.CANNOT_BE_TARGETED, RestrictionKind.CANNOT_BE_TARGETED_BY_OPPONENT}) {
            DuelEngine e = engine(kind);
            CardInstance safe = put(e, SAFE, 1, ZoneType.MONSTER_ZONE, 0);
            CardInstance spell = e.state().createCard(TARGET_DESTROY, 0, ZoneType.HAND);
            assertFalse(e.submit(0, new Action.Activate(spell.uid, "activate", List.of(safe.uid))).accepted(), "ne peut pas être ciblé : " + kind);
            play(e, DESTROY_ALL, List.of(), new ArrayList<>());
            assertEquals(ZoneType.GRAVEYARD, safe.zone(), "un effet qui ne cible pas le détruit quand même : " + kind);
        }
        DuelEngine own = engine(RestrictionKind.CANNOT_BE_TARGETED_BY_OPPONENT);
        CardInstance mine = put(own, SAFE, 0, ZoneType.MONSTER_ZONE, 0);
        play(own, TARGET_DESTROY, List.of(mine.uid), new ArrayList<>());
        assertEquals(ZoneType.GRAVEYARD, mine.zone(), "son contrôleur peut le cibler");
    }

    @Test
    void cannotBeDestroyedDoesNotStopSendingOrTributing() {
        DuelEngine e = engine(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT);
        CardInstance safe = put(e, SAFE, 0, ZoneType.MONSTER_ZONE, 0);
        play(e, DESTROY_ALL, List.of(), new ArrayList<>());
        assertEquals(ZoneType.MONSTER_ZONE, safe.zone(), "indestructible par les effets");
        var events = play(e, SEND, List.of(), new ArrayList<>());
        assertEquals(ZoneType.GRAVEYARD, safe.zone(), "« envoyer au Cimetière » n'est pas « détruire »");
        assertFalse(destroyed(events, safe));
        for (RestrictionKind kind : new RestrictionKind[]{RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, RestrictionKind.UNAFFECTED_BY_SPELLS}) {
            DuelEngine f = engine(kind);
            CardInstance t = put(f, SAFE, 0, ZoneType.MONSTER_ZONE, 0);
            var ev = play(f, TRIBUTE, List.of(), new ArrayList<>());
            assertEquals(ZoneType.GRAVEYARD, t.zone(), "un Sacrifice en coût n'est pas un effet : " + kind);
            assertFalse(destroyed(ev, t), "un Sacrifice n'est pas une destruction");
        }
    }

    @Test
    void cannotBeDestroyedByBattleStillTakesBattleDamage() {
        DuelEngine e = engine(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE);
        CardInstance attacker = put(e, BEAVER_WARRIOR, 0, ZoneType.MONSTER_ZONE, 0);      // 1200 ATK
        CardInstance safe = put(e, SAFE, 1, ZoneType.MONSTER_ZONE, 0);                    // 1000 ATK
        advanceTo(e, 3, Phase.BATTLE);
        ok(e.submit(0, new Action.DeclareAttack(attacker.uid, safe.uid)));
        MrdBatchBTest.drain(e);
        assertEquals(ZoneType.MONSTER_ZONE, safe.zone());
        assertEquals(7800, e.state().player(1).lifePoints(), "200 de dommages quand même");
        play(e, QUICK_DESTROY, List.of(safe.uid), new ArrayList<>());
        assertEquals(ZoneType.GRAVEYARD, safe.zone(), "mais un effet peut le détruire");
    }

    @Test
    void discardingIsNotSendingFromTheHand() {
        DuelEngine e = engine(null);
        CardInstance snake = e.state().createCard(SNAKE, 1, ZoneType.HAND);
        List<Integer> seen = new ArrayList<>();
        var events = play(e, SEND_HAND, List.of(), seen);
        assertEquals(ZoneType.GRAVEYARD, snake.zone());
        assertFalse(seen.contains(snake.uid), "envoyée (pas défaussée) : Electric Snake ne se déclenche pas");
        assertFalse(events.stream().anyMatch(x -> x instanceof DuelEvent.CardDiscarded));
        DuelEngine f = engine(null);
        CardInstance discarded = f.state().createCard(SNAKE, 1, ZoneType.HAND);
        seen.clear();
        events = play(f, CONFISCATION, List.of(), seen);
        assertEquals(ZoneType.GRAVEYARD, discarded.zone());
        assertTrue(seen.contains(discarded.uid), "défaussée par l'adversaire : elle se déclenche");
        assertTrue(events.stream().anyMatch(x -> x instanceof DuelEvent.CardDiscarded d && d.uid() == discarded.uid));
    }

    @Test
    void optionalWhenEffectsMissTheTimingButIfEffectsDoNot() {
        // sacrifiés comme COÛT : l'activation vient après → « Quand » manque son moment, « Si » non
        for (CardData data : List.of(WHEN, IF)) {
            DuelEngine e = engine(null);
            CardInstance c = put(e, data, 0, ZoneType.MONSTER_ZONE, 0);
            List<Integer> seen = new ArrayList<>();
            play(e, TRIBUTE, List.of(), seen);
            assertEquals(ZoneType.GRAVEYARD, c.zone());
            assertEquals(data == IF, seen.contains(c.uid), data.name() + " sacrifié en coût");
            // détruits par un effet qui se résout en dernier : les deux se déclenchent
            DuelEngine f = engine(null);
            CardInstance d = put(f, data, 0, ZoneType.MONSTER_ZONE, 0);
            seen.clear();
            play(f, DESTROY_ALL, List.of(), seen);
            assertTrue(seen.contains(d.uid), data.name() + " détruit en dernier");
            // sacrifiés pour une Invocation : l'Invocation est la dernière chose qui se passe
            DuelEngine g = engine(null);
            CardInstance t = put(g, data, 0, ZoneType.MONSTER_ZONE, 0);
            CardInstance big = g.state().createCard(GAIA6, 0, ZoneType.HAND);
            ok(g.submit(0, new Action.NormalSummon(big.uid, List.of(t.uid))));
            boolean offered = false;
            for (int i = 0; i < 20; i++) {
                PendingDecision p = g.pendingDecision();
                if (p instanceof PendingDecision.PlaceTrigger x) { offered |= x.trigger().uid() == t.uid; ok(g.submit(x.player(), new Action.Pass())); }
                else if (p instanceof PendingDecision.RespondWindow w) ok(g.submit(w.player(), new Action.Pass()));
                else break;
            }
            assertEquals(data == IF, offered, data.name() + " sacrifié pour une Invocation");
        }
    }

    /** « A, then B » (case 0a) : B fait manquer le « When » de A ; « and », ou un « then » dont B ne fait rien : non ; « If » : jamais. */
    @Test
    void thenStepMakesAWhenTriggerMissItsTiming() {
        for (CardData spell : List.of(THEN_GAIN, AND_GAIN, THEN_NOTHING)) {
            for (CardData data : List.of(WHEN, IF)) {
                DuelEngine e = engine(null);
                CardInstance c = put(e, data, 0, ZoneType.MONSTER_ZONE, 0);
                List<Integer> seen = new ArrayList<>();
                play(e, spell, List.of(), seen);
                assertEquals(ZoneType.GRAVEYARD, c.zone());
                assertEquals(!(spell == THEN_GAIN && data == WHEN), seen.contains(c.uid), data.name() + " détruit par " + spell.name());
            }
        }
    }

    static final CardData GAIA6 = CardData.monster(920L, "Niveau 6", new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.EARTH,
            MonsterRace.WARRIOR, 6, 2300, 2100), "");

    @Test
    void swordsOfRevealingLightIsDestroyedNotJustSent() {
        DuelEngine e = engine(null);
        CardInstance swords = e.state().createCard(SWORDS, 0, ZoneType.HAND);
        ok(e.submit(0, new Action.Activate(swords.uid, "activate", List.of())));
        MrdBatchBTest.drain(e);
        List<DuelEvent> events = new ArrayList<>();
        for (int i = 0; i < 150 && swords.zone().isOnField(); i++) {
            PendingDecision d = e.pendingDecision();
            var r = d instanceof PendingDecision.RespondWindow w ? e.submit(w.player(), new Action.Pass())
                    : d instanceof PendingDecision.DiscardExcess x ? e.submit(x.player(), new Action.Discard(x.handUids().subList(0, x.count())))
                    : e.submit(e.state().turnPlayer(), new Action.NextPhase());
            ok(r);
            events.addAll(r.events());
        }
        assertEquals(ZoneType.GRAVEYARD, swords.zone());
        assertTrue(destroyed(events, swords), "« you must destroy it »");
    }
}
