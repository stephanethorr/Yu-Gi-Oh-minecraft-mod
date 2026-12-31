package com.ygocraft.cards.core;

import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;

/** Clash of Rebellions, lot A. */
final class CoreScriptsA {
    private CoreScriptsA() {}

    private static final long WAVERING_EYES = 31222701L;

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static boolean up(CardInstance c) { return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    static void register(CardScriptRegistry r) {
        // Storming Mirror Force
        r.register(SimpleScript.of(5650082L, on("activate", EffectType.CARD_ACTIVATION)
                .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && ctx.state().card(a.attackerUid()).controller() == ctx.opponent())
                .condition(ctx -> !attackPosition(ctx).isEmpty())
                .resolve(ctx -> attackPosition(ctx).forEach(ctx::returnToHand)).build()));

        // Wavering Eyes
        r.register(SimpleScript.of(WAVERING_EYES, on("activate", EffectType.CARD_ACTIVATION).destroysSpellTraps(ctx -> !scales(ctx).isEmpty())
                .inflictsDamage((ctx, p) -> p == ctx.opponent())
                .condition(ctx -> !scales(ctx).isEmpty())
                .resolve(CoreScriptsA::wavering).build()));

        // Chicken Game
        r.register(new SimpleScript(67616300L, List.of(
                on("activate", EffectType.CARD_ACTIVATION).build(),
                on("safe", EffectType.CONTINUOUS).restriction(RestrictionKind.LOWEST_LP_TAKES_NO_DAMAGE, (ctx, c) -> false).build(),
                chicken())));

        // Tatsunoko
        r.register(SimpleScript.of(55863245L,
                on("mark", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == com.ygocraft.engine.summon.SummonType.SYNCHRO)
                        ctx.setCardCounter(ctx.source(), "synchro", 1);
                }).build(),
                on("hand", EffectType.CONTINUOUS).restriction(RestrictionKind.SYNCHRO_OPTIONAL_HAND_PARTNER,
                        (ctx, c) -> ctx.cardCounter(ctx.source(), "synchro") > 0).build(),
                on("untouched", EffectType.CONTINUOUS).restriction(RestrictionKind.UNAFFECTED_BY_OTHER_MONSTER_EFFECTS,
                        (ctx, c) -> c == ctx.source()).build()));

        // Pianissimo
        r.register(SimpleScript.of(70899775L, on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep()
                .condition(ctx -> ctx.state().battleStep() != BattleStep.DAMAGE || ctx.state().damageTiming() != null
                        && ctx.state().damageTiming().ordinal() <= DamageStepTiming.BEFORE_CALCULATION.ordinal())
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !up(t)) return;
                    ctx.setOriginalAtk(t, 100, EffectContext.Until.END_OF_TURN);
                    int uid = t.uid, life = t.incarnation();
                    com.ygocraft.engine.effect.EffectParts.CardFilter it = (x, c) -> c.uid == uid && c.incarnation() == life && c.isFaceUp();
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, it);
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, it);
                }).build()));
    }

    private static List<CardInstance> attackPosition(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).monsters().stream().filter(c -> c.position().isAttack()).toList();
    }

    private static List<CardInstance> scales(EffectContext ctx) {
        var all = new ArrayList<>(ctx.state().player(ctx.controller()).pendulumScales());
        all.addAll(ctx.state().player(ctx.opponent()).pendulumScales());
        return all;
    }

    private static List<CardInstance> deck(EffectContext ctx) { return ctx.state().player(ctx.controller()).deck(); }

    private static void wavering(EffectContext ctx) {
        var targets = scales(ctx);
        ctx.destroyAll(targets);
        var left = scales(ctx);
        int n = (int) targets.stream().filter(c -> !left.contains(c)).count();
        if (n >= 1) {
            ctx.then();
            ctx.inflictDamage(ctx.opponent(), 500);
        }
        if (n >= 2) add(ctx, deck(ctx).stream().filter(c -> c.data.isMonster() && c.data.monster().isPendulum()).toList());
        if (n >= 3) {
            var field = ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c != ctx.source()).toList();
            if (!field.isEmpty()) {
                var pick = ctx.select("ygocraft.select.banish", field, 0, 1);
                if (!pick.isEmpty()) {
                    ctx.then();
                    ctx.banish(pick.getFirst());
                }
            }
        }
        if (n >= 4) add(ctx, deck(ctx).stream().filter(c -> c.data.id() == WAVERING_EYES).toList());
    }

    /** « You can add 1 … from your Deck to your hand » : facultatif. */
    private static void add(EffectContext ctx, List<CardInstance> found) {
        if (found.isEmpty()) return;
        var pick = ctx.select("ygocraft.select.add_to_hand", found, 0, 1);
        if (pick.isEmpty()) return;
        ctx.then();
        ctx.returnToHand(pick.getFirst());
        ctx.reveal(pick.getFirst());
        ctx.shuffleDeck(ctx.controller());
    }

    /** « The turn player can pay 1000 LP, then activate 1 of these effects ; Neither player can respond. » */
    private static EffectDefinition chicken() {
        return on("game", EffectType.IGNITION).eitherPlayer().oncePerTurn().drawsCards()
                .condition(ctx -> ctx.state().turnPlayer() == ctx.controller()
                        && (ctx.state().phase() == Phase.MAIN1 || ctx.state().phase() == Phase.MAIN2))
                .cost(Cost.payLp(1000))
                .restriction(RestrictionKind.NO_RESPONSE_TO_THIS_EFFECT, (ctx, c) -> false)
                .resolve(ctx -> {
                    var options = new ArrayList<>(List.of("ygocraft.option.draw", "ygocraft.option.destroy_this",
                            "ygocraft.option.opponent_gains_1000"));
                    if (deck(ctx).isEmpty()) options.removeFirst();
                    String chosen = options.get(ctx.chooseOption(ctx.controller(), "ygocraft.select.effect", options));
                    switch (chosen) {
                        case "ygocraft.option.draw" -> ctx.draw(ctx.controller(), 1);
                        case "ygocraft.option.destroy_this" -> ctx.destroy(ctx.source());
                        default -> ctx.gainLifePoints(ctx.opponent(), 1000);
                    }
                }).build();
    }
}
