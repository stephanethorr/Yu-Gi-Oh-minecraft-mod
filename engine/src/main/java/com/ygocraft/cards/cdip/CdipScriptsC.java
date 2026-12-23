package com.ygocraft.cards.cdip;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.EventListener;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static com.ygocraft.cards.cdip.CdipScripts.*;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** CDIP, lot C : les cartes de chaîne. */
final class CdipScriptsC {
    private CdipScriptsC() {}

    /** « Activate only as Chain Link {@code n} or higher », sans deux cartes de même nom dans la chaîne. */
    private static boolean chainLink(EffectContext ctx, int n) {
        var links = ctx.state().chain().links();
        if (links.size() < n - 1) return false;
        Set<String> names = new java.util.HashSet<>();
        names.add(ctx.source().data.name());
        return links.stream().allMatch(l -> names.add(l.source().data.name()));
    }

    /** « After a Chain with 3 or more Links resolves », sans noms en double. */
    private static boolean longChain(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.ChainResolved c && c.links() >= 3 && !c.repeatedName() && up(ctx.source());
    }

    private static SimpleScript combo(long id) {
        return SimpleScript.of(id, rule("twice", RestrictionKind.SECOND_ATTACK, (ctx, c) -> c == ctx.source() && ctx.chainedInMainPhase1()));
    }

    /** « Chain Link 2 or 3: add to the Deck and shuffle. Chain Link 4 or higher: return to the hand. » */
    private static void recycle(EffectContext ctx) {
        int n = ctx.resolvingLink().number();
        if (n >= 4) ctx.returnToHand(ctx.source());
        else if (n >= 2) ctx.shuffleIntoDeckOf(ctx.source(), ctx.source().owner);
    }

    static void register(CardScriptRegistry r) {
        add(r, SimpleScript.of(9628664L, EffectDefinition.builder("iris", TRIGGER).drawsCards()
                .when(CdipScriptsC::longChain).resolve(ctx -> ctx.draw(ctx.controller(), 1)).build()));
        add(r, SimpleScript.of(45023678L, EffectDefinition.builder("punisher", TRIGGER).threatensMonsters().destroysSpellTraps(ctx -> true)
                .when((ctx, e) -> longChain(ctx, e) && !targetsOf(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> options = targetsOf(ctx);
                    if (!options.isEmpty()) ctx.destroy(ctx.select("ygocraft.select.destroy", options, 1, 1).getFirst());
                }).build()));
        add(r, combo(8806072L));
        add(r, combo(44800181L));
        add(r, SimpleScript.of(71395725L, EffectDefinition.builder("ares", CONTINUOUS).onEvent((ctx, e) -> {
            if (e instanceof DuelEvent.ChainResolved c && c.links() >= 2 && up(ctx.source())) ctx.modifyStats(ctx.source(), 500, 0);
        }).build()));

        add(r, SimpleScript.of(91623717L, act().inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                .condition(ctx -> chainLink(ctx, 2))
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 400 * ctx.resolvingLink().number())).build()));
        add(r, SimpleScript.of(37011715L, act().specialSummons()
                .condition(ctx -> chainLink(ctx, 4) && me(ctx).freeMonsterZone() >= 0)
                .target(Targeting.exactly(1, Filters.monsterInGraveyard().and((ctx, c) -> ctx.canBeSpecialSummoned(c))))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && me(ctx).freeMonsterZone() >= 0) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                }).build()));
        add(r, SimpleScript.of(63516460L, act().destroysSpellTraps(ctx -> true).condition(ctx -> chainLink(ctx, 3))
                .target(Targeting.exactly(1, Filters.spellTrapOnField().and(Filters.notSelf())))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build()));
        add(r, SimpleScript.of(98444741L, act().drawsCards().condition(ctx -> chainLink(ctx, 4))
                .resolve(ctx -> ctx.draw(ctx.controller(), 2)).build()));
        add(r, SimpleScript.of(24838456L, act().condition(ctx -> chainLink(ctx, 4))
                .cost(Cost.of(ctx -> true, ctx -> ctx.payLifePoints(me(ctx).lifePoints() / 2)))
                .threatensMonsters().destroysSpellTraps(ctx -> true)
                .resolve(ctx -> ctx.state().chain().links().stream().filter(l -> l.source() != ctx.source()).toList()
                        .forEach(ctx::negateActivation)).build()));
        add(r, SimpleScript.of(25050038L, act().recoversLp(EffectParts.DamageThreat.CONTROLLER)
                .resolve(ctx -> { ctx.gainLifePoints(ctx.controller(), 500); recycle(ctx); }).build()));
        add(r, SimpleScript.of(51449743L, act().inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                .resolve(ctx -> { ctx.inflictDamage(ctx.opponent(), 500); recycle(ctx); }).build()));
    }

    private static List<CardInstance> targetsOf(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>(foe(ctx).monsters());
        foe(ctx).spellTraps().stream().filter(c -> !out.contains(c)).forEach(out::add);
        return out;
    }
}
