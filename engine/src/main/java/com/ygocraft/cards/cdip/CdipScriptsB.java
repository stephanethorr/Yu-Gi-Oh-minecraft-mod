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

import com.ygocraft.cards.rds.RdsScriptsB;

/** CDIP, lot B : démons, « Vanity », Statues-Barrières. */
final class CdipScriptsB {
    private CdipScriptsB() {}

    private static boolean diedInBattle(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid && ctx.source().zone() == ZoneType.GRAVEYARD;
    }

    /** « Neither player can Special Summon monsters, except {@code a} monsters. » */
    private static SimpleScript statue(long id, Attribute a) {
        return SimpleScript.of(id, rule("barrier", RestrictionKind.SPECIAL_SUMMON_BLOCKED, (ctx, c) -> !ctx.hasAttribute(c, a)));
    }

    static void register(CardScriptRegistry r) {
        add(r, SimpleScript.of(86209650L, EffectDefinition.builder("asmodian", TRIGGER).allowedInDamageStep()
                .recoversLp(EffectParts.DamageThreat.BOTH).when(CdipScriptsB::diedInBattle)
                .resolve(ctx -> { ctx.gainLifePoints(ctx.controller(), 800); ctx.gainLifePoints(ctx.opponent(), 800); }).build()));
        add(r, SimpleScript.of(12694768L, EffectDefinition.builder("abaki", TRIGGER).allowedInDamageStep()
                .inflictsDamage(EffectParts.DamageThreat.BOTH).when(CdipScriptsB::diedInBattle)
                .resolve(ctx -> { ctx.inflictDamage(ctx.controller(), 500); ctx.inflictDamage(ctx.opponent(), 500); }).build()));
        add(r, SimpleScript.of(58098303L, rule("no_special", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, Filters.self()),
                EffectDefinition.builder("flame", TRIGGER).drawsCards()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && (s.type() == com.ygocraft.engine.summon.SummonType.NORMAL || s.type() == com.ygocraft.engine.summon.SummonType.TRIBUTE))
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)).build()));
        add(r, SimpleScript.of(84290642L, EffectDefinition.builder("snipe", IGNITION).condition(ctx -> up(ctx.source()))
                .cost(RdsScriptsB.DISCARD_1).threatensMonsters()
                .destroysSpellTraps(ctx -> true)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField()))
                .resolve(ctx -> {
                    int die = ctx.rollDie();
                    if (die != 1 && die != 6 && ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0));
                }).build()));
        add(r, SimpleScript.of(11685347L, EffectDefinition.builder("blast", CONTINUOUS).onEvent((ctx, e) -> {
            if (e instanceof DuelEvent.ChainLinkAdded a && a.number() >= 2 && up(ctx.source())
                    && (ctx.isSpellCardActivation(a) || ctx.isTrapCardActivation(a))) ctx.inflictDamage(ctx.opponent(), 500);
        }).build()));

        add(r, SimpleScript.of(47084486L, rule("no_special", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, Filters.self()),
                rule("lock", RestrictionKind.NO_SPECIAL_SUMMONS, CardFilter.ANY)));
        add(r, SimpleScript.of(72634965L, rule("no_special", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, Filters.self()),
                rule("lock", RestrictionKind.OPPONENT_SPECIAL_SUMMON_BLOCKED, CardFilter.ANY)));

        add(r, statue(84478195L, Attribute.DARK));
        add(r, statue(10963799L, Attribute.WATER));
        add(r, statue(47961808L, Attribute.FIRE));
        add(r, statue(73356503L, Attribute.WIND));
        add(r, statue(19740112L, Attribute.EARTH));
        add(r, statue(46145256L, Attribute.LIGHT));
    }
}
