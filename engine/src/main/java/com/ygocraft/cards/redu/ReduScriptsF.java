package com.ygocraft.cards.redu;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Return of the Duelist, lot F (plus Infernity General et Gustav Max, des promos). */
final class ReduScriptsF {
    private ReduScriptsF() {}

    private static final long UNIFLORA = 36318200L;
    private static final String TYPES = "sword_types";

    static void register(CardScriptRegistry r) {
        // Sword Breaker — détachez 1, déclarez un Type ; au début de la Damage Step, détruit un monstre d'un Type déclaré.
        r.register(SimpleScript.of(64689404L,
                on("declare", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.declaring(Cost.detach(1), "ygocraft.select.declare_type", ctx -> Arrays.stream(MonsterRace.values())
                                .map(x -> "ygocraft.race." + x.name().toLowerCase(Locale.ROOT)).toList()))
                        .resolve(ctx -> {
                            if (up(ctx.source())) ctx.setCardCounter(ctx.source(), TYPES, ctx.cardCounter(ctx.source(), TYPES) | 1 << ctx.costValue());
                        }).build(),
                on("break", EffectType.TRIGGER).allowedInDamageStep().threatensMonsters()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.START && declaredFoe(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance foe = declaredFoe(ctx);
                            if (foe != null) ctx.destroy(foe);
                        }).build()));

        // Uniflora — Cimetière tout Bête : Sacrifiez-la, Invoquez une Bête de la main ou du Cimetière (pas d'attaque ce tour).
        r.register(SimpleScript.of(UNIFLORA, on("call", EffectType.IGNITION).specialSummons().cost(Cost.tributeSelf())
                .condition(ctx -> up(ctx.source()) && ctx.state().player(ctx.controller()).graveyard().stream()
                        .allMatch(c -> !c.data.isMonster() || ctx.race(c) == MonsterRace.BEAST) && !beasts(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = beasts(ctx);
                    if (found.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    if (ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c))) ctx.forbidAttackUntilTurn(c, ctx.state().turnNumber());
                }).build()));

        // Imairuka — détruite par l'adversaire : la carte du dessus au Cimetière ; si c'est un monstre EAU, piochez 1.
        r.register(SimpleScript.of(41952656L, on("splash", EffectType.TRIGGER).allowedInDamageStep().drawsCards()
                .when((ctx, e) -> {
                    CardInstance me = ctx.source();
                    return e instanceof DuelEvent.CardDestroyed d && d.uid() == me.uid && me.zone() == ZoneType.GRAVEYARD
                            && me.owner == ctx.controller() && ctx.controllerWhenItLeftTheField(me) == me.owner
                            && ctx.destroyedOnFieldByOpponentThisTurn(me);
                })
                .resolve(ctx -> {
                    var deck = ctx.state().player(ctx.controller()).deck();
                    if (deck.isEmpty()) return;
                    CardInstance top = deck.getFirst();
                    boolean water = top.data.isMonster() && top.data.monster().attribute() == Attribute.WATER;
                    ctx.sendTopOfDeckToGraveyard(ctx.controller(), 1);
                    if (water && ctx.state().player(ctx.controller()).graveyard().stream().anyMatch(c -> c.data == top.data))
                        ctx.draw(ctx.controller(), 1);
                }).build()));

        // Dust Knight — FLIP : 1 monstre TERRE du Deck au Cimetière.
        r.register(SimpleScript.of(35195612L, on("flip", EffectType.FLIP)
                .resolve(ctx -> {
                    List<CardInstance> earth = ctx.state().player(ctx.controller()).deck().stream()
                            .filter(c -> c.data.isMonster() && c.data.monster().attribute() == Attribute.EARTH).toList();
                    if (earth.isEmpty()) return;
                    ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_grave", earth, 1, 1).getFirst());
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Infernity General — main vide : bannissez-le du Cimetière, ranimez 2 « Infernity » de Niveau 3 ou moins, annulés.
        CardFilter infernity = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                && Filters.isArchetype(c, "Infernity") && ctx.levelAtMost(c, 3) && ctx.canBeSpecialSummoned(c);
        r.register(SimpleScript.of(17502671L, on("grave_rally", EffectType.IGNITION).specialSummons()
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.state().player(ctx.controller()).hand().isEmpty()
                        && ctx.state().player(ctx.controller()).monsters().size() <= 3)
                .cost(Cost.banishing(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard(), ctx -> ctx.banish(ctx.source()))))
                .target(Targeting.exactly(2, infernity))
                .resolve(ctx -> {
                    List<CardInstance> back = ctx.targets().stream().filter(t -> ctx.isStillValidTarget(t) && ctx.canBeSpecialSummoned(t)).toList();
                    var positions = back.stream().map(ctx::choosePosition).toList();          // toutes les questions avant d'agir
                    for (int i = 0; i < back.size(); i++) {
                        CardInstance t = back.get(i);
                        if (ctx.state().player(ctx.controller()).freeMonsterZone() >= 0
                                && ctx.specialSummon(t, ctx.controller(), positions.get(i))) ctx.negateEffects(t);
                    }
                }).build()));

        // Superdreadnought Rail Cannon Gustav Max — détachez 1 : 2000 dommages.
        r.register(SimpleScript.of(56910167L, on("fire", EffectType.IGNITION).oncePerTurn().cost(Cost.detach(1))
                .condition(ctx -> up(ctx.source()))
                .inflictsDamage((ctx, p) -> p == ctx.opponent())
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 2000)).build()));
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static List<CardInstance> beasts(EffectContext ctx) {
        var me = ctx.state().player(ctx.controller());
        return java.util.stream.Stream.concat(me.hand().stream(), me.graveyard().stream())
                .filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.BEAST && c.data.id() != UNIFLORA && ctx.canBeSpecialSummoned(c))
                .toList();
    }

    /** Le monstre que Sword Breaker combat, s'il est face recto et d'un Type déclaré. */
    private static CardInstance declaredFoe(EffectContext ctx) {
        CardInstance me = ctx.source();
        if (!up(me)) return null;
        CardInstance foe = ctx.attacker() == me ? ctx.attackTarget() : ctx.attackTarget() == me ? ctx.attacker() : null;
        return foe != null && up(foe) && (ctx.cardCounter(me, TYPES) & 1 << ctx.race(foe).ordinal()) != 0 ? foe : null;
    }
}
