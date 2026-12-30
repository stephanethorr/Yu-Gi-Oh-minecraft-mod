package com.ygocraft.cards.prio;

import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.*;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.SummonProcedure;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

import static com.ygocraft.engine.effect.EffectType.*;

/** Primal Origin, lot H. */
final class PrioScriptsH {
    private PrioScriptsH() {}

    static void register(CardScriptRegistry r) {
        // Battlin' Boxer Big Bandage
        add(r, 86325573L,
                on("sturdy", CONTINUOUS).restriction(RestrictionKind.ONCE_PER_TURN_BATTLE_INDESTRUCTIBLE, Filters.self()),
                on("level", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && !leveled(ctx).isEmpty())
                        .target(Targeting.exactly(1, (ctx, c) -> (c.zone() == ZoneType.GRAVEYARD || c.zone() == ZoneType.BANISHED && c.isFaceUp())
                                && c.owner == ctx.controller() && boxer(c) && ctx.level(c) >= 1))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t)) return;
                            int level = ctx.level(t);
                            leveled(ctx).forEach(c -> ctx.setCardCounter(c, DuelEngine.LEVEL_FIXED_KEY, level));
                        }));

        // Battlin' Boxer Veil
        add(r, 13313278L, on("veil", TRIGGER).optional().canMissTiming().allowedInDamageStep().fromHand().specialSummons()
                .recoversLp(EffectParts.DamageThreat.CONTROLLER)
                .when((ctx, e) -> ctx.source().zone() == ZoneType.HAND && e instanceof DuelEvent.BattleDamage d
                        && d.player() == ctx.controller() && d.amount() > 0)
                .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(ctx.source()))
                .cost(Cost.of(ctx -> true, ctx -> ctx.setCostValue(ctx.recentEvents().stream()
                        .filter(e -> e instanceof DuelEvent.BattleDamage d && d.player() == ctx.controller())
                        .mapToInt(e -> ((DuelEvent.BattleDamage) e).amount()).sum())))
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (self.zone() != ZoneType.HAND || !ctx.canBeSpecialSummoned(self)) return;
                    if (ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self))) ctx.gainLifePoints(ctx.controller(), ctx.costValue());
                }));

        // Last Counter
        add(r, 86049351L, on("counter", CARD_ACTIVATION).inflictsDamage(EffectParts.DamageThreat.CONTROLLER)
                .condition(ctx -> ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.AttackDeclared)
                        && fighter(ctx) != null && !partners(ctx, fighter(ctx)).isEmpty())
                .resolve(ctx -> {
                    CardInstance mine = fighter(ctx);
                    if (mine == null) return;
                    boolean attacking = mine == ctx.attacker();
                    CardInstance foe = attacking ? ctx.attackTarget() : ctx.attacker();
                    if (!ctx.negateAttack()) return;
                    int uid = mine.uid;
                    ctx.sendToGraveyard(mine);
                    CardInstance gone = ctx.state().card(uid);
                    if (gone == null || gone.zone() != ZoneType.GRAVEYARD || !up(foe) || foe.controller() != ctx.opponent()) return;
                    List<CardInstance> found = boxers(ctx).stream().filter(c -> c.uid != uid && (!attacking || c.position().isAttack())).toList();
                    if (found.isEmpty()) return;
                    CardInstance other = ctx.select("ygocraft.select.gain_atk", found, 1, 1).getFirst();
                    int atk = ctx.originalAtk(foe);
                    ctx.modifyStats(other, atk, 0);
                    if (ctx.calculateBattle(attacking ? other : foe, attacking ? foe : other)) ctx.inflictDamage(ctx.controller(), atk);
                }));

        // Starduston — Invocation : envoyer au moins 1 « Duston » ; ATK/DEF = 1000 par monstre envoyé.
        add(r, 95403418L,
                on("procedure", CONTINUOUS).procedure(SummonProcedure.sendingAtLeast(1,
                        (ctx, c) -> up(c) && c.controller() == ctx.controller() && Filters.nameOf(c).contains("Duston"))),
                on("only", CONTINUOUS).restriction(RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false),
                on("stats", CONTINUOUS).originalStats(ctx -> 1000 * ctx.banishedForSummon(ctx.source()),
                        ctx -> 1000 * ctx.banishedForSummon(ctx.source())),
                on("no_special", CONTINUOUS).restriction(RestrictionKind.OPPONENT_SPECIAL_SUMMON_BLOCKED, CardFilter.ANY),
                on("no_flip", CONTINUOUS).restriction(RestrictionKind.NO_FLIP_SUMMON, (ctx, c) -> c.controller() == ctx.opponent()),
                on("no_set", CONTINUOUS).restriction(RestrictionKind.CARD_CANNOT_BE_ACTIVATED, (ctx, c) -> c.controller() == ctx.opponent()
                        && (c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE) && !c.isFaceUp()),
                on("alone", CONTINUOUS).restriction(RestrictionKind.DESTROYED_UNLESS, (ctx, c) ->
                        ctx.state().player(ctx.controller()).monsters().size() <= ctx.state().player(ctx.opponent()).monsters().size()));

        // Madolche Anjelly
        add(r, 34680482L,
                on("flee", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.destroyedBy(ctx.source()) != ctx.source().owner
                                && (ctx.arrivedFrom(ctx.source()) == ZoneType.HAND
                                || ctx.controllerWhenItLeftTheField(ctx.source()) == ctx.source().owner))
                        .resolve(ctx -> { if (ctx.source().zone() == ZoneType.GRAVEYARD) ctx.shuffleIntoDeckOf(ctx.source(), ctx.source().owner); }),
                on("tribute", IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && !madolches(ctx).isEmpty())
                        .cost(Cost.tributeSelf())
                        .resolve(ctx -> {
                            List<CardInstance> found = madolches(ctx);
                            if (found.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            boolean done = ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                            ctx.shuffleDeck(ctx.controller());
                            if (!done) return;
                            int uid = c.uid, life = c.incarnation();
                            ctx.restrictUntilEndOfTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE,
                                    (c2, m) -> m.uid == uid && m.incarnation() == life, Integer.MAX_VALUE);
                            int due = ctx.state().turnNumber() + (ctx.state().turnPlayer() == ctx.controller() ? 2 : 1);
                            ctx.atEndPhaseOfTurn(due, later -> {
                                CardInstance m = later.state().card(uid);
                                if (m != null && m.incarnation() == life && m.zone() == ZoneType.MONSTER_ZONE) later.shuffleIntoDeckOf(m, m.owner);
                            });
                        }));

        // Pilica, Descendant of Gusto
        add(r, 71175527L, on("pilica", TRIGGER).optional().hardOncePerTurn().allowedInDamageStep().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() != SummonType.FLIP)
                .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                        && c.data.monster().isTuner() && ctx.hasAttribute(c, Attribute.WIND)
                        && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0
                            && ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_DEFENSE)) ctx.negateEffects(t);
                    // « also » : à la résolution (effet annulé = pas de restriction)
                    ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING,
                            (c2, m) -> !c2.hasAttribute(m, Attribute.WIND));
                }));

        // Double Dragon Descent
        add(r, 13166648L, on("descent", CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                .condition(ctx -> ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.AttackDeclared)
                        && ctx.attacker() != null && ctx.attackTarget() == null && ctx.attacker().controller() == ctx.opponent()
                        && ctx.attacker().data.monster().frame() == MonsterFrame.XYZ && !dragons(ctx).isEmpty()
                        && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                .resolve(ctx -> {
                    List<CardInstance> found = dragons(ctx);
                    if (found.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    if (!ctx.specialSummonFromExtra(c, BattlePosition.FACE_UP_ATTACK)) return;
                    CardInstance a = ctx.attacker();
                    if (a == null || !up(a)) return;
                    ctx.setFinalAtk(c, ctx.effectiveAtk(a));
                    ctx.negateEffects(c);
                    if (ctx.retargetAttack(c)) ctx.proceedToDamageCalculation();
                }));

        // Dawn Knight — un seul des deux effets par tour.
        add(r, 6351548L,
                on("dawn#field", TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> sentFrom(ctx, e, true))
                        .condition(ctx -> !lights(ctx, ctx.state().player(ctx.controller()).deck()).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = lights(ctx, ctx.state().player(ctx.controller()).deck());
                            if (found.isEmpty()) return;
                            ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_graveyard", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }),
                on("dawn#deck", TRIGGER).hardOncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> sentFrom(ctx, e, false))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && ctx.hasAttribute(c, Attribute.LIGHT)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.sendToDeckTop(ctx.target(0)); }));

        // Diamond Core of Koa'ki Meiru
        add(r, 81994591L,
                on("activate", CARD_ACTIVATION)
                        .condition(ctx -> !cores(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = cores(ctx);
                            if (found.isEmpty()) return;
                            ctx.returnToHand(ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }),
                on("grave_guard", IGNITION)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD)
                        .cost(Cost.of(ctx -> true, ctx -> ctx.banish(ctx.source())))
                        .resolve(ctx -> {
                            int me = ctx.controller();
                            CardFilter mine = (c2, m) -> m.controller() == me && m.zone() == ZoneType.MONSTER_ZONE && m.isFaceUp()
                                    && Filters.nameOf(m).contains("Koa'ki Meiru");
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, mine);
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, mine);
                        }));
    }

    // ------------------------------------------------------------------ aides

    private static boolean boxer(CardInstance c) { return c.data.isMonster() && Filters.nameOf(c).contains("Battlin' Boxer"); }

    private static List<CardInstance> boxers(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream().filter(c -> up(c) && boxer(c)).toList();
    }

    private static List<CardInstance> leveled(EffectContext ctx) {
        return boxers(ctx).stream().filter(c -> ctx.level(c) >= 1).toList();
    }

    /** Mon « Battlin' Boxer » engagé contre un monstre adverse face recto. */
    private static CardInstance fighter(EffectContext ctx) {
        CardInstance a = ctx.attacker(), t = ctx.attackTarget();
        if (a == null || t == null) return null;
        CardInstance mine = a.controller() == ctx.controller() ? a : t, foe = mine == a ? t : a;
        return mine.controller() == ctx.controller() && up(mine) && boxer(mine) && up(foe) && foe.controller() == ctx.opponent() ? mine : null;
    }

    private static List<CardInstance> partners(EffectContext ctx, CardInstance mine) {
        boolean attacking = mine == ctx.attacker();
        return boxers(ctx).stream().filter(c -> c != mine && (!attacking || c.position().isAttack())).toList();
    }

    private static List<CardInstance> madolches(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> c.data.isMonster() && Filters.nameOf(c).contains("Madolche") && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> dragons(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).extraDeck().stream()
                .filter(c -> c.data.isMonster() && c.data.monster().frame() == MonsterFrame.XYZ && ctx.race(c) == MonsterRace.DRAGON
                        && ctx.hasAttribute(c, Attribute.LIGHT) && ctx.canBeSpecialSummonedFromExtra(c)).toList();
    }

    private static boolean sentFrom(EffectContext ctx, DuelEvent e, boolean field) {
        return e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD
                && ctx.source().zone() == ZoneType.GRAVEYARD && (field ? m.from().isOnField() : m.from() == ZoneType.DECK);
    }

    private static List<CardInstance> lights(EffectContext ctx, List<CardInstance> from) {
        return from.stream().filter(c -> c.data.isMonster() && ctx.hasAttribute(c, Attribute.LIGHT)).toList();
    }

    private static List<CardInstance> cores(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> Filters.nameOf(c).contains("Koa'ki Meiru") && !Filters.hasName(c, "Diamond Core of Koa'ki Meiru")).toList();
    }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(SimpleScript.of(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toArray(EffectDefinition[]::new)));
    }
}
