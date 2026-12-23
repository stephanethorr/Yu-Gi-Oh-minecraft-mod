package com.ygocraft.cards.ston;

import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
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
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.ygocraft.cards.potd.PotdScriptsA.*;
import static com.ygocraft.cards.potd.PotdScriptsB.*;
import static com.ygocraft.cards.ston.StonScripts.*;
import static com.ygocraft.engine.effect.EffectContext.A_COUNTER;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** STON, lot D : autres Magies et Pièges. */
final class StonScriptsD {
    private StonScriptsD() {}

    private static List<CardInstance> bigNormals(EffectContext ctx) {
        return summonable(ctx, me(ctx).hand(), c -> c.data.isNormalMonster() && c.data.monster().level() >= 5);
    }

    private static boolean fusion(CardInstance c) { return c.data.isMonster() && c.data.monster().frame() == MonsterFrame.FUSION; }

    private static boolean ritual(CardInstance c) { return c.data.isMonster() && c.data.monster().frame() == MonsterFrame.RITUAL; }

    /** « Destroy 1 face-up monster of that kind on the field. » (sans cible). */
    private static SimpleScript sweep(long id, java.util.function.Predicate<CardInstance> kind) {
        java.util.function.Function<EffectContext, List<CardInstance>> found = ctx -> ctx.state().monstersOnField().stream()
                .filter(c -> c.isFaceUp() && kind.test(c)).toList();
        return SimpleScript.of(id, act().threatensMonsters().condition(ctx -> !found.apply(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> all = found.apply(ctx);
                    if (!all.isEmpty()) ctx.destroy(ctx.select("ygocraft.select.destroy", all, 1, 1).getFirst());
                }).build());
    }

    private static List<CardInstance> aliens(EffectContext ctx) {
        return me(ctx).monsters().stream().filter(c -> c.isFaceUp() && Filters.isArchetype(c, "Alien")).toList();
    }

    private static List<CardInstance> foeFaceUp(EffectContext ctx) { return foe(ctx).monsters().stream().filter(CardInstance::isFaceUp).toList(); }

    static void register(CardScriptRegistry r) {
        add(r, SimpleScript.of(10667321L, act().specialSummons()                                    // Ancient Rules
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !bigNormals(ctx).isEmpty())
                .resolve(ctx -> summonOne(ctx, bigNormals(ctx))).build()));

        add(r, SimpleScript.of(74117290L, act().drawsCards().makesDiscard()                        // Dark World Dealings
                .condition(ctx -> !me(ctx).deck().isEmpty() && !foe(ctx).deck().isEmpty())
                .resolve(ctx -> {
                    ctx.draw(ctx.controller(), 1);
                    ctx.draw(ctx.opponent(), 1);
                    ctx.andThen(c2 -> {
                        List<CardInstance> mine = me(c2).hand(), theirs = foe(c2).hand();
                        List<CardInstance> a = mine.isEmpty() ? List.of() : c2.select(c2.controller(), "ygocraft.select.discard", mine, 1, 1);
                        List<CardInstance> b = theirs.isEmpty() ? List.of() : c2.select(c2.opponent(), "ygocraft.select.discard", theirs, 1, 1);
                        a.forEach(c2::discard);
                        b.forEach(c2::discard);
                    });
                }).build()));

        add(r, SimpleScript.of(73262676L, act().threatensMonsters()                                // "A" Cell Scatter Burst
                .condition(ctx -> !aliens(ctx).isEmpty() && !foeFaceUp(ctx).isEmpty())
                .target(Targeting.exactly(1, (ctx, c) -> aliens(ctx).contains(c)))
                .resolve(ctx -> {
                    CardInstance alien = ctx.target(0);
                    if (!ctx.isStillValidTarget(alien) || !alien.isFaceUp()) return;
                    List<CardInstance> foes = foeFaceUp(ctx);
                    Map<CardInstance, Integer> counters = new LinkedHashMap<>();
                    for (int i = 0; i < ctx.level(alien) && !foes.isEmpty(); i++)
                        counters.merge(ctx.select("ygocraft.select.a_counter", foes, 1, 1).getFirst(), 1, Integer::sum);
                    if (ctx.destroy(alien)) counters.forEach((m, n) -> ctx.setCardCounter(m, A_COUNTER, ctx.cardCounter(m, A_COUNTER) + n));
                }).build()));

        add(r, SimpleScript.of(45939841L, act().destroysTargets()                                  // Twister
                .cost(Cost.payLp(500))
                .target(Targeting.exactly(1, Filters.spellTrapOnField().and(Filters.notSelf()).and((ctx, c) -> c.isFaceUp())))
                .destroysSpellTraps(ctx -> !ctx.targets().isEmpty())
                .threatensTraps((ctx, p) -> ctx.targets().stream().anyMatch(c -> c.controller() == p && c.data.isTrap()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build()));

        add(r, SimpleScript.of(48712195L, act().build(), EffectDefinition.builder("trade", TRIGGER).optional().oncePerTurn().drawsCards()  // Card Trader
                .when((ctx, e) -> standbyOf(ctx, e, ctx.controller()) && ctx.source().isFaceUp())
                .condition(ctx -> !me(ctx).hand().isEmpty())
                .resolve(ctx -> {
                    if (me(ctx).hand().isEmpty()) return;
                    ctx.shuffleIntoDeckOf(ctx.select("ygocraft.select.deck_return", me(ctx).hand(), 1, 1).getFirst(), ctx.controller());
                    ctx.draw(ctx.controller(), 1);
                }).build()));

        add(r, SimpleScript.of(73872164L, act().destroysTargets().threatensMonsters()              // Eliminating the League
                .condition(ctx -> !foeFaceUp(ctx).isEmpty())
                .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> me(ctx).hand().stream().filter(c -> c != ctx.source() && c.data.isSpell()).toList(),
                        1, (ctx, one) -> one.forEach(ctx::discard)))
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                    String name = t.data.name();
                    if (!ctx.destroy(t)) return;
                    List<CardInstance> hand = List.copyOf(foe(ctx).hand());
                    hand.forEach(ctx::reveal);
                    hand.stream().filter(c -> Filters.hasName(c, name)).forEach(ctx::sendToGraveyard);
                }).build()));

        add(r, SimpleScript.of(9267769L, act().allowedInDamageStep()                               // Flashbang
                // juste après le combat (la fenêtre « après le calcul » du moteur) : une attaque directe adverse a fait des dommages
                .condition(ctx -> ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.BattleDamage b
                        && b.player() == ctx.controller() && b.victimUid() <= 0 && ctx.state().turnPlayer() == ctx.opponent()))
                .resolve(EffectContext::endPhaseNow).build()));

        add(r, SimpleScript.of(46652477L, act()                                                    // The Transmigration Prophecy
                .condition(ctx -> ctx.state().allCards().stream().filter(c -> c.zone() == ZoneType.GRAVEYARD).count() >= 2)
                .target(Targeting.exactly(2, Filters.cardInGraveyard()))
                .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).toList()
                        .forEach(c -> ctx.shuffleIntoDeckOf(c, c.owner))).build()));

        add(r, sweep(72150572L, StonScriptsD::fusion));                                            // Anti-Fusion Device
        add(r, sweep(9145181L, StonScriptsD::ritual));                                             // Ritual Sealing

        add(r, SimpleScript.of(35539880L, act().specialSummons()                                   // Birthright
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isNormalMonster() && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && up(ctx.source()) && ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_ATTACK))
                                link(ctx, t);
                        }).build(),
                leftDestroysLinked(), linkedDestroysThis()));

        add(r, SimpleScript.of(8323633L, act()                                                     // Cloak and Dagger
                        .condition(ctx -> !ctx.allCardNames().isEmpty())
                        .cost(Cost.declaring("ygocraft.select.declare_name", ctx -> ctx.allCardNames().stream()
                                .filter(com.ygocraft.engine.card.CardData::isMonster).map(c -> "card:" + c.id()).toList()))
                        .resolve(ctx -> {
                            var monsters = ctx.allCardNames().stream().filter(com.ygocraft.engine.card.CardData::isMonster).toList();
                            if (up(ctx.source())) ctx.setCardCounter(ctx.source(), "shown_name", (int) monsters.get(ctx.costValue()).id());
                        }).build(),
                EffectDefinition.builder("dagger", TRIGGER).allowedInDamageStep().threatensMonsters()
                        .when((ctx, e) -> up(ctx.source()) && !marked(ctx).isEmpty()
                                && (e instanceof DuelEvent.Summoned || e instanceof DuelEvent.PositionChanged p && p.position().isFaceUp()))
                        .resolve(ctx -> {
                            if (!up(ctx.source())) return;
                            List<CardInstance> found = marked(ctx);
                            if (found.isEmpty()) return;
                            found.forEach(ctx::banish);
                            ctx.banish(ctx.source());
                        }).build()));

        add(r, SimpleScript.of(34717238L, act()                                                    // Pulling the Rug
                .condition(ctx -> {
                    var link = ctx.respondingTo();
                    return link != null && link.source().data.isMonster() && ctx.isEffectMonster(link.source())
                            && link.effect().type() == EffectType.TRIGGER && ctx.recentEvents().stream()
                            .anyMatch(e -> e instanceof DuelEvent.Summoned s && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE));
                })
                .resolve(ctx -> ctx.negateActivation(ctx.respondingTo()))
                .threatensMonsters(com.ygocraft.engine.effect.EffectParts.MonsterThreat.NEGATED_MONSTER).build()));
    }

    private static List<CardInstance> marked(EffectContext ctx) {
        int id = ctx.cardCounter(ctx.source(), "shown_name");
        return foe(ctx).monsters().stream().filter(c -> c.isFaceUp() && c.data.id() == id).toList();
    }
}
