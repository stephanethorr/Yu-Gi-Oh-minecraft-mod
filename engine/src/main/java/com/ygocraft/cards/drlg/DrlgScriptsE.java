package com.ygocraft.cards.drlg;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static com.ygocraft.engine.effect.EffectType.*;

/** Dragons of Legend, lot E. */
final class DrlgScriptsE {
    private DrlgScriptsE() {}

    private static final String SPLASH = "Number 73: Abyss Splash";
    private static final Pattern NUMBER = Pattern.compile("Number (C?)(\\d+):.*");

    static void register(CardScriptRegistry r) {
        // Number 73: Abyss Splash — détachez 1 : double l'ATK jusqu'à la fin du tour adverse ; ses dommages de ce tour sont divisés par 2.
        add(r, 36076683L, on("splash", QUICK).oncePerTurn().allowedInDamageStep()
                .condition(ctx -> up(ctx.source()) && ctx.damageNotYetCalculated())
                .cost(Cost.detach(1))
                .resolve(ctx -> {
                    CardInstance me = ctx.source();
                    if (!up(me)) return;
                    int lastTurn = ctx.state().turnNumber() + (ctx.state().turnPlayer() == ctx.controller() ? 1 : 0);
                    ctx.setFinalAtkUntilTurn(me, ctx.effectiveAtk(me) * 2, lastTurn);
                    int uid = me.uid, life = me.incarnation();
                    ctx.restrictThisTurn(RestrictionKind.HALVE_BATTLE_DAMAGE_DEALT, (c2, c) -> c.uid == uid && c.incarnation() == life);
                }));

        // Number C73: Abyss Supra Splash — pendant le calcul : votre combattant gagne l'ATK adverse ; indestructible par effets si « 73 » en Matériel.
        add(r, 96864105L, on("supra", QUICK).allowedInDamageStep()
                        .condition(ctx -> up(ctx.source()) && calculating(ctx) && battlers(ctx) != null
                                && ctx.effectiveAtk(battlers(ctx)[1]) > 0 && ctx.cardCounter(ctx.source(), "supra") != battle(ctx))
                        .cost(oncePerBattle())
                        .resolve(ctx -> {
                            CardInstance[] b = battlers(ctx);
                            if (b != null) ctx.modifyStatsUntil(b[0], ctx.effectiveAtk(b[1]), 0, EffectContext.Until.END_OF_DAMAGE_CALCULATION);
                        }),
                on("shell", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT,
                        (ctx, c) -> c == ctx.source() && hasMaterial(ctx.source(), SPLASH)));

        // Rank-Up-Magic Quick Chaos — 1 Xyz « Number » (hors « C ») : la « Number C » de même numéro et de Rang +1.
        add(r, 33252803L, on("activate", CARD_ACTIVATION).specialSummons()
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && !quickChaos(ctx, c).isEmpty()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !up(t) || t.controller() != ctx.controller()) return;
                    List<CardInstance> found = quickChaos(ctx, t);
                    if (found.isEmpty()) return;
                    CardInstance x = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    ctx.rankUpSummon(x, t, ctx.choosePosition(x));
                }));

        // Number C5: Chaos Chimera Dragon — +1000 par Matériel ; attaque à nouveau ; fin de Battle Phase : payez la moitié des LP.
        add(r, 69757518L,
                on("power", CONTINUOUS).scalingAura(Filters.self(), ctx -> 1000 * ctx.overlayCount(ctx.source()), ctx -> 0),
                on("again", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.END
                                && up(ctx.source()) && ctx.attacker() == ctx.source())
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            CardInstance me = ctx.source();
                            if (!up(me)) return;
                            ctx.attackAgainInARow(me);
                            int uid = me.uid, life = me.incarnation();
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK_DIRECTLY, (c2, c) -> c.uid == uid && c.incarnation() == life);
                        }),
                on("harvest", TRIGGER).optional().oncePerTurn()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.BATTLE && p.step() == BattleStep.END)
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.of(ctx -> true, ctx -> ctx.halveLifePoints(ctx.controller())))
                        .target(Targeting.exactly(2, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD))
                        .resolve(ctx -> {
                            List<CardInstance> both = new ArrayList<>();
                            for (CardInstance t : new CardInstance[]{ctx.target(0), ctx.target(1)}) if (ctx.isStillValidTarget(t)) both.add(t);
                            if (both.size() < 2) return;
                            CardInstance top = ctx.select("ygocraft.select.to_deck_top", both, 1, 1).getFirst();
                            CardInstance other = both.get(0) == top ? both.get(1) : both.get(0);
                            ctx.sendToDeckTop(top);
                            if (up(ctx.source())) ctx.attachMaterial(other, ctx.source());
                        }));

        // Rank-Up-Magic Admiration of the Thousands — Xyz des deux Cimetières de même Rang : « Number C » / « CXyz » de Rang +1.
        add(r, 96142517L, on("activate", CARD_ACTIVATION).specialSummons().hardOncePerTurn()
                .condition(ctx -> !ctx.specialSummonedThisTurn(ctx.controller()) && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                .target(new Targeting(2, 30, (ctx, c) -> xyzInGrave(c) && thousandPartners(ctx, c), (ctx, chosen) ->
                        chosen.stream().map(CardInstance::rank).distinct().count() == 1
                                && chosen.stream().map(c -> c.owner).distinct().count() == 2
                                && !thousandExtra(ctx, chosen.getFirst().rank()).isEmpty()))
                .cost(Cost.of(ctx -> !ctx.specialSummonedThisTurn(ctx.controller()),
                        ctx -> ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON, EffectParts.CardFilter.ANY)))
                .resolve(ctx -> {
                    List<CardInstance> targets = new ArrayList<>();
                    for (int i = 0; i < 30; i++) {
                        CardInstance t = ctx.target(i);
                        if (t != null && ctx.isStillValidTarget(t)) targets.add(t);
                    }
                    if (targets.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    List<CardInstance> found = thousandExtra(ctx, targets.getFirst().rank());
                    if (found.isEmpty()) return;
                    CardInstance x = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    if (!ctx.specialSummon(x, ctx.controller(), ctx.choosePosition(x))) return;
                    targets.forEach(t -> ctx.attachMaterial(t, x));
                }));

        // Number C106: Giant Red Hand — avec un « Number » en Matériel : à toute activation sur le Terrain (obligatoire), détachez 1 et annulez.
        add(r, 55888045L,
                on("must", CONTINUOUS).restriction(RestrictionKind.MANDATORY_CHAIN_RESPONSE, Filters.self()),
                on("seal", QUICK).oncePerTurn().allowedInDamageStep()
                        .condition(ctx -> up(ctx.source()) && ctx.respondingTo() != null && ctx.activationZone(ctx.respondingTo()).isOnField()
                                && ctx.source().overlayUnits().stream().anyMatch(u -> u.data.name().startsWith("Number ")))
                        .resolve(ctx -> {
                            CardInstance me = ctx.source();
                            if (!up(me) || me.overlayUnits().isEmpty()) return;
                            ctx.detachMaterial(ctx.select("ygocraft.select.detach", List.copyOf(me.overlayUnits()), 1, 1).getFirst());
                            Set<Long> seen = ctx.state().allCards().stream()
                                    .filter(c -> c != me && c.zone().isOnField() && c.isFaceUp())
                                    .map(c -> (long) c.uid << 32 | c.incarnation()).collect(Collectors.toSet());
                            ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN,
                                    (c2, c) -> seen.contains((long) c.uid << 32 | c.incarnation()));
                        }));
    }

    // ---- aides ----

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean hasMaterial(CardInstance c, String name) {
        return c.overlayUnits().stream().anyMatch(u -> u.data.name().equals(name));
    }

    private static boolean calculating(EffectContext ctx) {
        return ctx.state().battleStep() == BattleStep.DAMAGE && ctx.state().damageTiming() == DamageStepTiming.BEFORE_CALCULATION;
    }

    /** {votre combattant, l'adverse}, ou null. */
    private static CardInstance[] battlers(EffectContext ctx) {
        CardInstance a = ctx.attacker(), d = ctx.attackTarget();
        if (a == null || d == null || !up(a) || !up(d) || a.controller() == d.controller()) return null;
        return a.controller() == ctx.controller() ? new CardInstance[]{a, d} : new CardInstance[]{d, a};
    }

    private static int battle(EffectContext ctx) {
        return ctx.attacker() == null ? 0 : ctx.state().turnNumber() * 100000 + ctx.attacker().uid * 10 + ctx.attacker().attacksThisTurn();
    }

    private static Cost oncePerBattle() {
        Cost detach = Cost.detach(1);
        return new Cost() {
            public boolean canPay(EffectContext ctx) { return detach.canPay(ctx); }
            public void pay(EffectContext ctx) { detach.pay(ctx); }
            public EffectParts.CostChoice choice(EffectContext ctx) { return detach.choice(ctx); }
            public void pay(EffectContext ctx, List<CardInstance> chosen) {
                ctx.setCardCounter(ctx.source(), "supra", battle(ctx));
                detach.pay(ctx, chosen);
            }
        };
    }

    private static List<CardInstance> extra(EffectContext ctx) { return ctx.state().player(ctx.controller()).extraDeck(); }

    private static List<CardInstance> quickChaos(EffectContext ctx, CardInstance base) {
        Matcher m = NUMBER.matcher(base.data.name());
        if (!m.matches() || !m.group(1).isEmpty()) return List.of();
        String upgrade = "Number C" + m.group(2) + ":";
        return extra(ctx).stream().filter(x -> x.data.name().startsWith(upgrade) && x.rank() == base.rank() + 1
                && ctx.rankUpSummonable(x, base)).toList();
    }

    private static boolean xyzInGrave(CardInstance c) {
        return c.zone() == ZoneType.GRAVEYARD && c.data.isMonster() && c.data.monster().isXyz();
    }

    private static List<CardInstance> thousandExtra(EffectContext ctx, int rank) {
        return extra(ctx).stream().filter(x -> (x.data.name().matches("Number C\\d.*") || x.data.name().startsWith("CXyz"))
                && x.rank() == rank + 1 && ctx.canBeSpecialSummoned(x)).toList();
    }

    private static boolean thousandPartners(EffectContext ctx, CardInstance c) {
        return ctx.state().player(1 - c.owner).graveyard().stream().anyMatch(o -> xyzInGrave(o) && o.rank() == c.rank())
                && !thousandExtra(ctx, c.rank()).isEmpty();
    }
}
