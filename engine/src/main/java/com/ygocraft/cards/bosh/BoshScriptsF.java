package com.ygocraft.cards.bosh;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.Arrays;
import java.util.List;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Breakers of Shadow, lot F. */
final class BoshScriptsF {
    private BoshScriptsF() {}

    private static final String SAMURAI = "Superheavy Samurai";

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) {
        return on(key, CONTINUOUS).restriction(kind, f);
    }

    private static void card(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean mine(EffectContext ctx, CardInstance c) { return c.controller() == ctx.controller(); }

    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }

    private static boolean samurai(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, SAMURAI); }

    private static boolean ninja(CardInstance c) { return Filters.isArchetype(c, "Ninja"); }

    private static boolean ninjaMonster(CardInstance c) { return (c.data.isMonster() || c.isTrapMonster()) && ninja(c); }

    private static boolean spellTrapInGrave(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).graveyard().stream().anyMatch(c -> c.data.isSpell() || c.data.isTrap());
    }

    private static boolean selfSummoned(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() != SummonType.FLIP;
    }

    static void register(CardScriptRegistry r) {
        samurai(r);
        ninjas(r);
        spellTraps(r);
    }

    private static void samurai(CardScriptRegistry r) {
        // Superheavy Samurai Magnet
        card(r, 89091772L,
                rule("only_me", RestrictionKind.CANNOT_BE_ATTACK_TARGET, (ctx, c) -> c != ctx.source() && mine(ctx, c)),
                on("magnet_call", TRIGGER).optional().canMissTiming().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().usesNormalSummon())
                        .condition(ctx -> room(ctx) && !smallSamurai(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = smallSamurai(ctx);
                            if (!room(ctx) || found.isEmpty()) return;
                            CardInstance m = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            if (!ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m))) return;
                            CardInstance me = ctx.source();
                            if (up(me) && me.position() == BattlePosition.FACE_UP_ATTACK) {
                                ctx.then();
                                ctx.changePosition(me, BattlePosition.FACE_UP_DEFENSE);
                            }
                        }));

        // Superheavy Samurai Prepped Defense
        card(r, 15495787L,
                rule("no_normal", RestrictionKind.NORMAL_OR_FLIP_SUMMON_REQUIRES, (ctx, c) -> !spellTrapInGrave(ctx)),
                on("prep_shield", TRIGGER).optional().canMissTiming().fromHand().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.BattleDamage d && d.player() == ctx.controller() && d.amount() > 0
                                && ctx.source().zone() == ZoneType.HAND)
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && !spellTrapInGrave(ctx) && room(ctx)
                                && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(ctx -> {
                            CardInstance me = ctx.source();
                            if (me.zone() != ZoneType.HAND || !room(ctx)
                                    || !ctx.specialSummon(me, ctx.controller(), ctx.choosePosition(me))) return;
                            int uid = me.uid, life = me.incarnation();
                            CardFilter self = (c2, c) -> c.uid == uid && c.incarnation() == life;
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, self);
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, self);
                        }));

        // Superheavy Samurai General Jade
        card(r, 42880485L,
                on("pend_lock_unnegatable", CONTINUOUS)
                        .restriction(RestrictionKind.CONTROLLER_CANNOT_PENDULUM_SUMMON_MATCHING, (ctx, c) -> !samurai(c)),
                on("pend_jade_level", IGNITION).oncePerTurn()
                        .condition(ctx -> ctx.source().zone().isOnField() && ctx.source().isFaceUp())
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && mine(ctx, c) && samurai(c) && !(c.data.isMonster() && c.data.monster().isXyz())))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.source().zone().isOnField() && ctx.isStillValidTarget(t) && up(t))
                                ctx.setCardCounter(t, EffectContext.LEVEL_COUNTER, ctx.cardCounter(t, EffectContext.LEVEL_COUNTER) + 1);
                        }),
                rule("one", RestrictionKind.MAY_TRIBUTE_ONE_IF, (ctx, c) -> samurai(c)),
                on("jade_turn", TRIGGER).optional().canMissTiming().allowedInDamageStep()
                        .when(BoshScriptsF::selfSummoned)
                        .condition(ctx -> up(ctx.source()))
                        .resolve(ctx -> {
                            CardInstance me = ctx.source();
                            if (up(me)) ctx.changePosition(me, me.position() == BattlePosition.FACE_UP_ATTACK
                                    ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK);
                        }),
                rule("defense_attack", RestrictionKind.CAN_ATTACK_IN_DEFENSE, Filters.self()),
                rule("with_def", RestrictionKind.ATTACKS_WITH_DEF, Filters.self()));

        // Superheavy Samurai General Coral
        card(r, 78274190L,
                on("pend_scale4", CONTINUOUS).condition(BoshScriptsF::spellTrapInGrave),
                on("pend_coral_again", TRIGGER).optional().oncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> ctx.source().zone().isOnField() && e instanceof DuelEvent.CardDestroyed d && d.byBattle()
                                && killer(ctx, d.uid()) != null)
                        .cost(Cost.of(ctx -> true, ctx -> {
                            for (DuelEvent e : ctx.recentEvents())
                                if (e instanceof DuelEvent.CardDestroyed d && d.byBattle() && killer(ctx, d.uid()) != null)
                                    ctx.setCostValue(killer(ctx, d.uid()).uid);
                        }))
                        .resolve(ctx -> {
                            CardInstance m = ctx.state().card(ctx.costValue());
                            if (ctx.source().zone().isOnField() && m != null && up(m) && mine(ctx, m) && samurai(m))
                                ctx.attackAgainInARow(m);
                        }),
                on("coral_draw", IGNITION).hardOncePerTurn().drawsCards()
                        .condition(ctx -> up(ctx.source()) && !spellTrapInGrave(ctx) && !ctx.state().player(ctx.controller()).deck().isEmpty())
                        .cost(Cost.chooseUpTo("ygocraft.select.tribute",
                                ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                                        .filter(c -> samurai(c) && ctx.canBeTributed(c)).toList(),
                                ctx -> Math.min(2, ctx.state().player(ctx.controller()).deck().size()),
                                (ctx, chosen) -> { ctx.setCostValue(chosen.size()); chosen.forEach(ctx::tribute); }))
                        .resolve(ctx -> ctx.draw(ctx.controller(), ctx.costValue())));

        // Superheavy Samurai Beast Kyubi
        card(r, 85528209L,
                rule("defense_attack", RestrictionKind.CAN_ATTACK_IN_DEFENSE, Filters.self()),
                rule("with_def", RestrictionKind.ATTACKS_WITH_DEF, Filters.self()),
                on("kyubi_def", CONTINUOUS).scalingAura(Filters.self(), ctx -> 0, ctx -> spellTrapInGrave(ctx) ? 0
                        : 900 * (int) ctx.state().player(ctx.opponent()).monsters().stream().filter(ctx::wasSpecialSummoned).count()));
    }

    private static List<CardInstance> smallSamurai(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream()
                .filter(c -> samurai(c) && ctx.levelAtMost(c, 4) && ctx.canBeSpecialSummoned(c)).toList();
    }

    /** Votre « Superheavy Samurai » attaquant (au tour de son contrôleur) qui vient de détruire au combat ce monstre adverse. */
    private static CardInstance killer(EffectContext ctx, int victim) {
        if (ctx.state().turnPlayer() != ctx.controller()) return null;
        for (CardInstance m : ctx.state().player(ctx.controller()).monsters())
            if (up(m) && samurai(m) && ctx.destroyedByBattleThisTurn(m).stream()
                    .anyMatch(v -> v.uid == victim && v.owner == ctx.opponent()))
                return m;
        return null;
    }

    private static void ninjas(CardScriptRegistry r) {
        // Twilight Ninja Shingetsu
        card(r, 14541657L,
                rule("veil_attack", RestrictionKind.CANNOT_BE_ATTACK_TARGET,
                        (ctx, c) -> c != ctx.source() && mine(ctx, c) && c.isFaceUp() && ninja(c)),
                rule("veil_target", RestrictionKind.CANNOT_BE_TARGETED_BY_SOURCE_OPPONENT,
                        (ctx, c) -> c != ctx.source() && mine(ctx, c) && c.isFaceUp() && c.zone() == ZoneType.MONSTER_ZONE && ninja(c)),
                on("moon_search", TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> {
                            CardInstance me = ctx.source();
                            if (!(e instanceof DuelEvent.CardDestroyed d) || d.uid() != me.uid || me.zone() != ZoneType.GRAVEYARD)
                                return false;
                            return d.byBattle() || me.owner == ctx.controller() && ctx.controllerWhenItLeftTheField(me) == me.owner
                                    && ctx.destroyedBy(me) != me.owner;
                        })
                        .condition(ctx -> !ninjasInDeck(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = ninjasInDeck(ctx);
                            if (found.isEmpty()) return;
                            ctx.returnToHand(ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Twilight Ninja Nichirin, the Chunin — 1 effet parmi 2, une fois par tour.
        card(r, 40945356L,
                on("nin_guard", QUICK)
                        .condition(ctx -> up(ctx.source()) && !ctx.usedThisTurn("nichirin") && ctx.state().damageTiming() == null)
                        .cost(discardNinja())
                        .resolve(ctx -> {
                            CardFilter guarded = (c2, c) -> c.controller() == c2.controller() && c.zone().isOnField()
                                    && (ninjaMonster(c) && c.zone() == ZoneType.MONSTER_ZONE
                                    || Filters.isArchetype(c, "Ninjitsu Art"));
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, guarded);
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, guarded);
                        }),
                on("nin_boost", QUICK).allowedInDamageStep()
                        .condition(ctx -> up(ctx.source()) && !ctx.usedThisTurn("nichirin")
                                && (ctx.state().damageTiming() == null
                                || ctx.state().damageTiming().ordinal() < DamageStepTiming.CALCULATION.ordinal())
                                && !myNinjas(ctx).isEmpty())
                        .cost(discardNinja())
                        .resolve(ctx -> {
                            List<CardInstance> mine = myNinjas(ctx);
                            if (mine.isEmpty()) return;
                            CardInstance t = ctx.select("ygocraft.select.target", mine, 1, 1).getFirst();
                            ctx.modifyStatsUntil(t, 1000, 0, EffectContext.Until.END_OF_TURN);
                        }));

        // Twilight Ninja Getsuga, the Shogun
        card(r, 76930964L,
                rule("one", RestrictionKind.MAY_TRIBUTE_ONE_IF, (ctx, c) -> ninja(c)),
                on("getsuga_call", IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && ctx.source().position() == BattlePosition.FACE_UP_ATTACK
                                && ctx.freeMonsterZoneCodes().size() >= 2)
                        .target(Targeting.exactly(2, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && ninjaMonster(c) && !Filters.hasName(c, "Twilight Ninja Getsuga, the Shogun")
                                && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance me = ctx.source();
                            if (!up(me) || me.position() != BattlePosition.FACE_UP_ATTACK) return;
                            ctx.changePosition(me, BattlePosition.FACE_UP_DEFENSE);
                            if (me.position() != BattlePosition.FACE_UP_DEFENSE) return;
                            List<CardInstance> back = new java.util.ArrayList<>();
                            for (CardInstance c : List.of(ctx.target(0), ctx.target(1)))
                                if (ctx.isStillValidTarget(c) && c.zone() == ZoneType.GRAVEYARD) back.add(c);
                            int free = ctx.freeMonsterZoneCodes().size();
                            if (back.isEmpty() || free <= 0) return;
                            if (back.size() > free) back = new java.util.ArrayList<>(ctx.select("ygocraft.select.special_summon", back, free, free));
                            List<BattlePosition> positions = back.stream().map(ctx::choosePosition).toList();
                            for (int i = 0; i < back.size(); i++) ctx.specialSummon(back.get(i), ctx.controller(), positions.get(i));
                        }));
    }

    private static Cost discardNinja() {
        return Cost.choose("ygocraft.select.discard_cost",
                ctx -> ctx.state().player(ctx.controller()).hand().stream().filter(BoshScriptsF::ninjaMonster).toList(), 1,
                (ctx, l) -> { ctx.markUsedThisTurn("nichirin"); l.forEach(ctx::discard); });
    }

    private static List<CardInstance> myNinjas(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream().filter(c -> up(c) && ninja(c)).toList();
    }

    private static List<CardInstance> ninjasInDeck(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> ninjaMonster(c) && !Filters.hasName(c, "Twilight Ninja Shingetsu") && ctx.addable(c)).toList();
    }

    private static void spellTraps(CardScriptRegistry r) {
        // Solemn Strike
        card(r, 40605147L,
                on("activate", CARD_ACTIVATION)
                        .condition(ctx -> !specials(ctx).isEmpty() || ctx.respondingTo() != null && monsterEffect(ctx.respondingTo()))
                        .cost(Cost.payLp(1500))
                        .threatensMonsters(com.ygocraft.engine.effect.EffectParts.MonsterThreat.NEGATED_MONSTER)
                        .resolve(ctx -> {
                            if (ctx.respondingTo() != null) {
                                var link = ctx.respondingTo();
                                ctx.negateActivation(link);
                                // effet activé depuis la main : « détruisez cette carte » aussi (le moteur ne détruit que sur le Terrain)
                                if (link.source().zone() == ZoneType.HAND) ctx.destroyAnywhere(link.source());
                            }
                            else specials(ctx).forEach(ctx::negateSummon);
                        }));

        // Twin Twisters
        card(r, 43898403L,
                on("activate", CARD_ACTIVATION).fromHand().destroysTargets().destroysSpellTraps(ctx -> true)
                        .cost(Cost.choose("ygocraft.select.discard_cost",
                                ctx -> ctx.state().player(ctx.controller()).hand().stream().filter(c -> c != ctx.source()).toList(), 1,
                                (ctx, l) -> l.forEach(ctx::discard)))
                        .target(Targeting.upTo(2, (ctx, c) -> c != ctx.source() && c.zone().isOnField()
                                && c.zone() != ZoneType.MONSTER_ZONE))
                        .resolve(ctx -> ctx.destroyAll(ctx.targets().stream().filter(ctx::isStillValidTarget).toList())));
    }

    private static List<CardInstance> specials(EffectContext ctx) {
        return ctx.respondingTo() != null ? List.of()
                : ctx.beingSummoned().stream().filter(c -> !ctx.beingNormalSummoned(c)).toList();
    }

    private static boolean monsterEffect(com.ygocraft.engine.chain.ChainLink l) {
        CardInstance s = l.source();
        return l.effect().type() != EffectType.CARD_ACTIVATION && !l.effect().key().startsWith(com.ygocraft.engine.DuelEngine.PEND)
                && !l.effect().key().equals(com.ygocraft.engine.DuelEngine.SCALE_KEY) && (s.data.isMonster() || s.isTrapMonster());
    }
}
