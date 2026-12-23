package com.ygocraft.cards.tdgs;

import com.ygocraft.engine.card.MonsterAbility;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

/** The Duelist Genesis et les petits produits de la même période (CP07, CT05, promos). */
public final class TdgsScripts {
    private TdgsScripts() {}

    /** IDs des cartes à effet scriptées (suivi, tests). */
    public static final java.util.Set<Long> SCRIPTED = new java.util.LinkedHashSet<>();

    public static void registerAll(CardScriptRegistry r) {
        TdgsScriptsA.register(r);
        TdgsScriptsB.register(r);
        TdgsScriptsC.register(r);
        TdgsScriptsD.register(r);
        TdgsScriptsE.register(r);
    }

    static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        add(r, id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList());
    }

    static void add(CardScriptRegistry r, long id, List<EffectDefinition> effects) { add(r, new SimpleScript(id, effects)); }

    static void add(CardScriptRegistry r, SimpleScript s) {
        r.register(s);
        SCRIPTED.add(s.cardId());
    }

    static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    static EffectDefinition.Builder rule(String key, EffectParts.RestrictionKind kind, EffectParts.CardFilter f) {
        return EffectDefinition.builder(key, EffectType.CONTINUOUS).restriction(kind, f);
    }

    static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    static PlayerState foe(EffectContext ctx) { return ctx.state().player(ctx.opponent()); }

    static boolean up(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    static boolean synchro(CardInstance c) { return c.data.isMonster() && c.data.monster().frame() == MonsterFrame.SYNCHRO; }

    static boolean spirit(CardInstance c) { return c.data.isMonster() && c.data.monster().has(MonsterAbility.SPIRIT); }

    static boolean is(CardInstance c, String archetype) { return c.data.isMonster() && Filters.isArchetype(c, archetype); }

    static boolean oppMonster(EffectContext ctx, CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent(); }

    static boolean ownMonster(EffectContext ctx, CardInstance c) { return monsterUp(c) && c.controller() == ctx.controller(); }

    static boolean summonedSelf(EffectContext ctx, DuelEvent e) { return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid; }

    static boolean normalSummonedSelf(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE);
    }

    static boolean normalOrFlipped(EffectContext ctx, DuelEvent e) {
        return normalSummonedSelf(ctx, e) || e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.FLIP
                || e instanceof DuelEvent.PositionChanged p && p.uid() == ctx.source().uid && p.from() != null && !p.from().isFaceUp()
                && p.position().isFaceUp();
    }

    static boolean phase(EffectContext ctx, DuelEvent e, Phase phase) { return e instanceof DuelEvent.PhaseChanged p && p.phase() == phase; }

    static boolean myPhase(EffectContext ctx, DuelEvent e, Phase phase) {
        return phase(ctx, e, phase) && ctx.state().turnPlayer() == ctx.controller();
    }

    /** « When this card is destroyed by battle and sent to the Graveyard ». */
    static boolean diedInBattle(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid && ctx.source().zone() == ZoneType.GRAVEYARD;
    }

    /** Monstre que {@code by} vient de détruire au combat (null = l'événement n'en est pas un). */
    static CardInstance killed(EffectContext ctx, DuelEvent e, CardInstance by) {
        if (by == null || !(e instanceof DuelEvent.CardDestroyed d) || !d.byBattle() || d.uid() == by.uid) return null;
        return ctx.destroyedByBattleThisTurn(by).stream().filter(c -> c.uid == d.uid()).findFirst().orElse(null);
    }

    /** Dernier monstre détruit au combat par {@code by} et encore au Cimetière. */
    static CardInstance lastVictim(EffectContext ctx, CardInstance by) {
        List<CardInstance> all = ctx.destroyedByBattleThisTurn(by);
        return all.isEmpty() || all.getLast().zone() != ZoneType.GRAVEYARD ? null : all.getLast();
    }

    /** « If this card is sent to the GY for a Synchro Summon » : renvoie le Synchro, sinon null. */
    static CardInstance usedForSynchro(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.Summoned s) || s.type() != SummonType.SYNCHRO || ctx.source().zone() != ZoneType.GRAVEYARD) return null;
        CardInstance m = ctx.state().card(s.uid());
        return m != null && ctx.synchroMaterialsInGraveyard(m).contains(ctx.source()) ? m : null;
    }

    static List<CardInstance> mine(EffectContext ctx, java.util.function.Predicate<CardInstance> f) {
        return me(ctx).monsters().stream().filter(c -> c.isFaceUp() && f.test(c)).toList();
    }

    static List<CardInstance> fieldMonsters(EffectContext ctx) { return ctx.state().monstersOnField(); }
}
