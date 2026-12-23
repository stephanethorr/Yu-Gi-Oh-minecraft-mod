package com.ygocraft.cards.ptdn;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/** Scripts de PTDN : registre et aides communes. */
public final class PtdnScripts {
    private PtdnScripts() {}

    public static final java.util.Set<Long> SCRIPTED = new java.util.LinkedHashSet<>();

    public static void registerAll(CardScriptRegistry r) {
        PtdnScriptsA.register(r);
        PtdnScriptsB.register(r);
        PtdnScriptsC.register(r);
        PtdnScriptsD.register(r);
        PtdnScriptsE.register(r);
    }

    static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    static PlayerState foe(EffectContext ctx) { return ctx.state().player(ctx.opponent()); }

    static boolean up(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    static boolean dark(EffectContext ctx, CardInstance c) { return c.data.isMonster() && ctx.hasAttribute(c, Attribute.DARK); }

    static boolean race(EffectContext ctx, CardInstance c, MonsterRace race) { return c.data.isMonster() && ctx.race(c) == race; }

    static List<CardInstance> deck(EffectContext ctx, java.util.function.Predicate<CardInstance> f) {
        return me(ctx).deck().stream().filter(f).toList();
    }

    static List<CardInstance> grave(EffectContext ctx, java.util.function.Predicate<CardInstance> f) {
        return me(ctx).graveyard().stream().filter(f).toList();
    }

    static long darkInGrave(EffectContext ctx) { return me(ctx).graveyard().stream().filter(c -> dark(ctx, c)).count(); }

    static EffectDefinition.Builder act() { return EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION); }

    static EffectDefinition rule(String key, RestrictionKind kind, EffectParts.CardFilter filter) {
        return EffectDefinition.builder(key, EffectType.CONTINUOUS).restriction(kind, filter).build();
    }

    static EffectDefinition self(String key, RestrictionKind kind) { return rule(key, kind, Filters.self()); }

    static boolean standbyOf(EffectContext ctx, DuelEvent e, int player) {
        return e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY && ctx.state().turnPlayer() == player;
    }

    static boolean endPhaseOf(EffectContext ctx, DuelEvent e, int player) {
        return e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && ctx.state().turnPlayer() == player;
    }

    static boolean summoned(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid;
    }

    static boolean inflictsBattleDamage(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid && b.player() == ctx.opponent();
    }

    static boolean destroyedByBattleAndSent(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                && ctx.source().zone() == ZoneType.GRAVEYARD;
    }

    static boolean sentFromField(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField() && m.to() == ZoneType.GRAVEYARD;
    }

    static void search(EffectContext ctx, List<CardInstance> found) {
        if (found.isEmpty()) return;
        CardInstance c = ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst();
        boolean fromDeck = c.zone() == ZoneType.DECK;
        ctx.returnToHand(c);
        if (fromDeck) ctx.shuffleDeck(ctx.controller());
    }

    static CardData token(long id, String name, Attribute a, MonsterRace race, int level, int atk, int def) {
        return CardData.monster(id, name, new MonsterData(MonsterFrame.NORMAL, Set.of(), a, race, level, atk, def), name);
    }

    static Stream<CardInstance> bothMonsters(EffectContext ctx) {
        return Stream.concat(me(ctx).monsters().stream(), foe(ctx).monsters().stream());
    }

    static void add(CardScriptRegistry r, SimpleScript s) {
        r.register(s);
        SCRIPTED.add(s.cardId());
    }
}
