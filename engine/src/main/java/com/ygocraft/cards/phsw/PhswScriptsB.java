package com.ygocraft.cards.phsw;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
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
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;
import java.util.stream.Stream;

import static com.ygocraft.engine.effect.EffectType.*;

/** Photon Shockwave, lot B. */
final class PhswScriptsB {
    private PhswScriptsB() {}

    static void register(CardScriptRegistry r) {
        // Naturia Marron
        add(r, 24694698L,
                on("sow", TRIGGER).optional()
                        .when((ctx, e) -> normalSummoned(ctx, e))
                        .condition(ctx -> me(ctx).deck().stream().anyMatch(c -> naturia(c)))
                        .resolve(ctx -> {
                            List<CardInstance> found = me(ctx).deck().stream().filter(PhswScriptsB::naturia).toList();
                            if (found.isEmpty()) return;
                            ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_grave", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }),
                on("harvest", IGNITION).oncePerTurn().drawsCards()
                        .condition(ctx -> up(ctx.source()) && !me(ctx).deck().isEmpty())
                        .target(Targeting.exactly(2, (ctx, c) -> mineInGrave(ctx, c) && naturia(c)))
                        .resolve(ctx -> {
                            List<CardInstance> still = ctx.targets().stream().filter(ctx::isStillValidTarget).toList();
                            if (still.size() != 2) return;
                            still.forEach(c -> ctx.shuffleIntoDeckOf(c, c.owner));
                            ctx.then();
                            ctx.draw(ctx.controller(), 1);
                        }));

        // Prior of the Ice Barrier — pas de Niveau 5+ Invoqué Spécialement le tour où on utilise la procédure.
        add(r, 50088247L,
                on("procedure", CONTINUOUS).handSpecialSummon((ctx, mats) -> mats.isEmpty()
                        && me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && Filters.isArchetype(c, "Ice Barrier"))
                        && ctx.cardsSummonedThisTurn().stream().noneMatch(c -> c.controller() == ctx.controller()
                        && ctx.wasSpecialSummoned(c) && !ctx.levelAtMost(c, 4))),
                on("chill", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.SPECIAL
                            && ctx.summonedByOwnProcedure(ctx.source())) {
                        int me = ctx.controller();
                        ctx.restrictThisTurn(RestrictionKind.SPECIAL_SUMMON_BLOCKED,
                                (x, c) -> c.controller() == me && c.data.monster().hasLevel() && !x.levelAtMost(c, 4));
                    }
                }),
                on("relay", IGNITION).specialSummons()
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.tributeSelf())
                        .target(Targeting.exactly(1, (ctx, c) -> mineInGrave(ctx, c) && c.data.isMonster()
                                && Filters.isArchetype(c, "Ice Barrier") && !Filters.hasName(c, "Prior of the Ice Barrier")
                                && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && me(ctx).freeMonsterZone() >= 0)
                                ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }));

        // Vylon Ohm
        add(r, 5237827L, on("store", TRIGGER)
                .when((ctx, e) -> normalSummoned(ctx, e))
                .target(Targeting.exactly(1, (ctx, c) -> mineInGrave(ctx, c) && c.data.isSpell()
                        && c.data.spellType() == com.ygocraft.engine.card.SpellType.EQUIP))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    ctx.banish(t);
                    if (t.zone() == ZoneType.BANISHED) ctx.returnToHandAtStandby(t, ctx.controller(), 1);
                }));

        // Laval Dual Slasher
        add(r, 31632536L,
                on("pierce", CONTINUOUS).restriction(RestrictionKind.PIERCING, (ctx, c) -> c == ctx.source() && lavals(ctx) >= 3),
                on("again", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.PhaseChanged p)) return;
                    CardInstance t = ctx.attackTarget();
                    if (p.timing() == DamageStepTiming.BEFORE_CALCULATION && ctx.attacker() == ctx.source())
                        ctx.setCardCounter(ctx.source(), "dual", t != null && t.position().isDefense() ? 1 : 0);
                    else if (p.timing() == DamageStepTiming.END && ctx.cardCounter(ctx.source(), "dual") == 1
                            && lavals(ctx) >= 2 && up(ctx.source()) && !ctx.usedThisTurn("dual_slash")) {
                        ctx.markUsedThisTurn("dual_slash");
                        ctx.setCardCounter(ctx.source(), "dual", 0);
                        ctx.allowAttackAgain(ctx.source());
                    }
                }));

        // Gem-Turtle
        add(r, 64734090L, on("flip", FLIP).optional().resolve(ctx -> {
            List<CardInstance> found = me(ctx).deck().stream().filter(c -> Filters.hasName(c, "Gem-Knight Fusion")).toList();
            if (found.isEmpty()) return;
            ctx.returnToHand(ctx.selectRevealed("ygocraft.select.add_to_hand", found, 1, 1).getFirst());
            ctx.shuffleDeck(ctx.controller());
        }));

        // Laval Lancelord
        add(r, 123709L,
                on("free", CONTINUOUS).restriction(RestrictionKind.MAY_NORMAL_SUMMON_WITHOUT_TRIBUTES_IF, (ctx, c) -> true),
                on("mark", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.NORMAL
                            && ctx.tributesOf(ctx.source()).isEmpty())
                        ctx.setCardCounter(ctx.source(), "lance", 1);
                }),
                on("burnout", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && p.timing() == null
                                && up(ctx.source()) && ctx.cardCounter(ctx.source(), "lance") == 1
                                && ctx.normalOrFlipSummonedThisTurn(ctx.source()))
                        .resolve(ctx -> { if (up(ctx.source())) ctx.sendToGraveyard(ctx.source()); }),
                on("relic", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && m.to() == ZoneType.GRAVEYARD && (ctx.destroyedOnFieldThisTurn(ctx.source())))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.BANISHED && c.owner == ctx.controller()
                                && c.isFaceUp() && c.data.isMonster() && ctx.hasAttribute(c, Attribute.FIRE)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }));

        // Gishki Beast
        add(r, 36227804L, on("call", TRIGGER).optional().specialSummons()
                .when((ctx, e) -> normalSummoned(ctx, e))
                .target(Targeting.exactly(1, (ctx, c) -> mineInGrave(ctx, c) && c.data.isMonster() && Filters.isArchetype(c, "Gishki")
                        && ctx.levelAtMost(c, 4) && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && me(ctx).freeMonsterZone() >= 0)
                        ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                }));

        // Gem-Knight Emerald
        add(r, 69243722L, on("trade", IGNITION).specialSummons()
                .condition(ctx -> up(ctx.source()) && ctx.canBanish())
                .cost(Cost.choose("ygocraft.select.banish_from_field", ctx -> me(ctx).monsters().stream()
                        .filter(c -> c.isFaceUp() && c != ctx.source() && c.isNormalMonster()).toList(), 1, (ctx, l) -> {
                    ctx.banish(ctx.source());
                    ctx.banish(l.getFirst());
                }))
                .target(Targeting.exactly(1, (ctx, c) -> mineInGrave(ctx, c) && c.data.isMonster()
                        && c.data.monster().frame() == MonsterFrame.FUSION && Filters.isArchetype(c, "Gem-Knight")
                        && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && me(ctx).freeMonsterZone() >= 0)
                        ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                }));
    }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Stream.of(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean up(CardInstance c) { return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean naturia(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Naturia"); }

    private static boolean mineInGrave(EffectContext ctx, CardInstance c) { return c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller(); }

    private static boolean normalSummoned(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE);
    }

    private static int lavals(EffectContext ctx) {
        return (int) me(ctx).graveyard().stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, "Laval")).count();
    }
}
