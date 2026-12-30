package com.ygocraft.cards.cros;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;

/** Crossed Souls, lot G. */
final class CrosScriptsG {
    private CrosScriptsG() {}

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static List<CardInstance> rankUps(EffectContext ctx) {
        CardInstance me = ctx.source();
        return ctx.state().player(ctx.controller()).extraDeck().stream().filter(c -> c.data.isMonster() && c.data.monster().isXyz()
                && c.rank() == me.rank() + 1 && !c.data.name().startsWith("Number") && ctx.rankUpSummonable(c, me)).toList();
    }

    private static List<CardInstance> stellarknights(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).extraDeck().stream().filter(c -> Filters.isArchetype(c, "tellarknight")).toList();
    }

    static void register(CardScriptRegistry r) {
        // Tellarknight Ptolemaeus
        add(r, 18326736L,
                on("ptole_rise", EffectType.QUICK).specialSummons()
                        .condition(ctx -> up(ctx.source()) && ctx.state().chain().links().stream()
                                .noneMatch(l -> l.source().uid == ctx.source().uid && l.effect().key().equals("ptole_rise")) && !rankUps(ctx).isEmpty())
                        .cost(Cost.detach(3))
                        .resolve(ctx -> {
                            if (!up(ctx.source()) || ctx.source().controller() != ctx.controller()) return;
                            var found = rankUps(ctx);
                            if (found.isEmpty()) return;
                            CardInstance x = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.rankUpSummon(x, ctx.source(), ctx.choosePosition(x));
                        }),
                on("ptole_skip", EffectType.IGNITION)
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.detach(7))
                        .resolve(ctx -> ctx.skipNextTurn(ctx.opponent())),
                on("ptole_attach", EffectType.TRIGGER).optional().oncePerTurn()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && up(ctx.source()))
                        .condition(ctx -> up(ctx.source()) && !stellarknights(ctx).isEmpty())
                        .resolve(ctx -> {
                            var found = stellarknights(ctx);
                            if (!up(ctx.source()) || found.isEmpty()) return;
                            ctx.attachMaterial(ctx.select("ygocraft.select.attach_material", found, 1, 1).getFirst(), ctx.source());
                        }));

        // Galaxy Cyclone
        add(r, 5133471L,
                on("activate", EffectType.CARD_ACTIVATION).destroysTargets().destroysSpellTraps(ctx -> true)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.zone() != ZoneType.MONSTER_ZONE
                                && !c.isFaceUp() && c != ctx.source()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }),
                on("grave_cyclone", EffectType.IGNITION).hardOncePerTurn().destroysTargets().destroysSpellTraps(ctx -> true)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !ctx.sentToGraveyardThisTurn(ctx.source())
                                && ctx.canBanishFromGraveyard())
                        .cost(Cost.banishing(Cost.of(EffectContext::canBanishFromGraveyard, ctx -> ctx.banish(ctx.source()))))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.isFaceUp()
                                && c.zone() != ZoneType.MONSTER_ZONE && c != ctx.source()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }));

        // Number S39: Utopia Prime
        add(r, 86532744L, on("prime", EffectType.IGNITION).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .inflictsDamage(com.ygocraft.engine.effect.EffectParts.DamageThreat.OPPONENT)
                .condition(ctx -> up(ctx.source())
                        && ctx.state().player(ctx.opponent()).lifePoints() >= ctx.state().player(ctx.controller()).lifePoints() + 3000
                        && !specials(ctx).isEmpty())
                .cost(Cost.detachAnd(3, ctx -> ctx.state().player(ctx.controller()).lifePoints() > 10,
                        ctx -> ctx.payLifePoints(ctx.state().player(ctx.controller()).lifePoints() - 10)))
                .resolve(ctx -> {
                    List<CardInstance> found = specials(ctx);
                    ctx.destroyAndBanishAll(found);
                    int gone = (int) found.stream().filter(c -> c.zone() == ZoneType.BANISHED).count();
                    if (gone > 0) ctx.inflictDamage(ctx.opponent(), 300 * gone);
                }));

        // Galaxy-Eyes Full Armor Photon Dragon
        add(r, 39030163L,
                on("fa_gather", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .target(Targeting.upTo(2, (ctx, c) -> c.zone() == ZoneType.SPELL_TRAP_ZONE && ctx.equippedMonster(c) == ctx.source()))
                        .resolve(ctx -> {
                            for (int i = 0; i < ctx.targets().size(); i++) {
                                CardInstance t = ctx.target(i);
                                if (up(ctx.source()) && ctx.isStillValidTarget(t)) ctx.attachMaterial(t, ctx.source());
                            }
                        }),
                on("fa_strip", EffectType.IGNITION).oncePerTurn().destroysTargets().destroysSpellTraps(ctx -> true)
                        .threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.detach(1))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.isFaceUp() && c.controller() == ctx.opponent()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }));
    }

    private static List<CardInstance> specials(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).monsters().stream().filter(ctx::wasSpecialSummoned).toList();
    }
}
