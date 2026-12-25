package com.ygocraft.cards.abpf;

import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

import static com.ygocraft.cards.special.SpecialScripts10C.*;
import static com.ygocraft.engine.effect.EffectType.*;

/** Absolute Powerforce, lot C. */
final class AbpfScriptsC {
    private AbpfScriptsC() {}

    private static boolean saber(CardInstance c) {
        return c.data.isMonster() && Filters.isArchetype(c, "X-Saber");
    }

    /** Vos Psychiques que le monstre {@code foe} a détruits au combat ce tour, au Cimetière. */
    private static List<CardInstance> victims(EffectContext ctx, CardInstance foe) {
        return ctx.destroyedByBattleThisTurn(foe).stream().filter(c -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                && ctx.race(c) == MonsterRace.PSYCHIC).toList();
    }

    static void register(CardScriptRegistry r) {
        // XX-Saber Garsem
        CardFilter xSaber = (ctx, c) -> saber(c);
        add(r, 77330185L,
                on("might", CONTINUOUS).scalingAura(Filters.self(), ctx -> 200 * (int) me(ctx).monsters().stream()
                        .filter(c -> c.isFaceUp() && saber(c)).count(), ctx -> 0),
                on("legacy", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && !d.byBattle() && d.uid() == ctx.source().uid
                                && ctx.triggerEvents().stream().anyMatch(o -> o instanceof DuelEvent.CardMoved m && m.uid() == d.uid() && m.from().isOnField()))
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !deck(ctx, xSaber).isEmpty())
                        .resolve(ctx -> search(ctx, xSaber)));

        // Pandaborg
        CardFilter psychic = (ctx, c) -> ctx.race(c) == MonsterRace.PSYCHIC && c.data.monster().level() == 4;
        add(r, 39091951L, destroyedByBattle("recruit").optional().canMissTiming().specialSummons()
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && canSummonFromDeck(ctx, psychic))
                .cost(Cost.payLp(800))
                .resolve(ctx -> summonFromDeck(ctx, psychic)));

        // XX-Saber Hyunlei
        add(r, 2203790L, on("sweep", TRIGGER).optional().canMissTiming()
                .destroysSpellTraps(ctx -> true)
                .when((ctx, e) -> summonedSelf(ctx, e, SummonType.SYNCHRO))
                .target(new Targeting(1, 3, (ctx, c) -> Filters.spellTrapOnField().test(ctx, c)))
                .resolve(ctx -> ctx.destroyAll(ctx.targets().stream().filter(ctx::isStillValidTarget).toList())));

        // Saber Hole
        add(r, 44901281L, on("activate", CARD_ACTIVATION).threatensMonsters(MonsterThreat.NEGATED_MONSTER)
                .condition(ctx -> ctx.respondingTo() == null && !ctx.beingSummoned().isEmpty()
                        && me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && saber(c)))
                .resolve(ctx -> List.copyOf(ctx.beingSummoned()).forEach(ctx::negateSummon)));

        // Psi-Curse — seul le tour de l'adversaire a des « monstres attaquants » adverses
        CardFilter killer = (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent() && !victims(ctx, c).isEmpty();
        add(r, 16678947L, on("activate", CARD_ACTIVATION).allowedInDamageStep().inflictsDamage(DamageThreat.OPPONENT)
                .threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .condition(ctx -> ctx.state().turnPlayer() == ctx.opponent() && ctx.recentEvents().stream().anyMatch(e ->
                        e instanceof DuelEvent.CardDestroyed d && d.byBattle() && ctx.state().card(d.uid()) != null
                                && ctx.state().card(d.uid()).owner == ctx.controller() && ctx.race(ctx.state().card(d.uid())) == MonsterRace.PSYCHIC))
                .target(Targeting.exactly(1, killer))
                .cost(Cost.of(ctx -> true, ctx -> {
                    CardInstance foe = ctx.target(0);
                    ctx.setCostValue(victims(ctx, foe).stream().reduce((a, b) -> b).map(ctx::level).orElse(0) * 300);
                }))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && ctx.destroy(t)) ctx.inflictDamage(ctx.opponent(), ctx.costValue());
                }));

        // XX-Saber Emmersblade
        CardFilter low = (ctx, c) -> saber(c) && c.data.monster().levelAtMost(4);
        add(r, 42737833L, destroyedByBattle("recruit").optional().canMissTiming().specialSummons()
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && canSummonFromDeck(ctx, low))
                .resolve(ctx -> summonFromDeck(ctx, low)));
    }
}
