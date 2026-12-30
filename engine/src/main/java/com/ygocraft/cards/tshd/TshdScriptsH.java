package com.ygocraft.cards.tshd;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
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
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;

/** The Shining Darkness, lot H. */
final class TshdScriptsH {
    private TshdScriptsH() {}

    static void register(CardScriptRegistry r) {
        // Fairy Archer
        r.register(SimpleScript.of(48742406L, EffectDefinition.builder("volley", EffectType.IGNITION).hardOncePerTurn()
                .inflictsDamage(DamageThreat.OPPONENT)
                .condition(ctx -> ctx.source().attacksThisTurn() == 0 && lights(ctx) > 0)
                .cost(Cost.of(ctx -> true, ctx -> ctx.forbidAttackUntilTurn(ctx.source(), ctx.state().turnNumber())))
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 400 * lights(ctx))).build()));

        // Memory Crush King
        r.register(SimpleScript.of(75675029L, EffectDefinition.builder("crush", EffectType.TRIGGER).inflictsDamage(DamageThreat.OPPONENT)
                .when((ctx, e) -> e instanceof DuelEvent.BattleDamage d && d.sourceUid() == ctx.source().uid && d.victimUid() < 0
                        && d.player() == ctx.opponent() && !synchros(ctx).isEmpty())
                .resolve(ctx -> {
                    int n = 0;
                    for (CardInstance c : synchros(ctx)) {
                        ctx.banish(c);
                        CardInstance now = ctx.state().card(c.uid);
                        if (now != null && now.zone() == ZoneType.BANISHED) n++;
                    }
                    if (n > 0) ctx.inflictDamage(ctx.opponent(), 1000 * n);
                }).build()));

        // Ronintoadin (nom « Des Frog » et Matériel Synchro interdit : moteur, d'après le texte)
        r.register(SimpleScript.of(1357146L, EffectDefinition.builder("grave_return", EffectType.IGNITION).specialSummons()
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && me(ctx).freeMonsterZone() >= 0
                        && ctx.canBeSpecialSummoned(ctx.source()))
                .cost(Cost.choose("ygocraft.select.banish_graveyard", ctx -> ctx.banishableGraveyardMonsters(
                        (c2, c) -> c != ctx.source() && Filters.isArchetype(c, "Frog")), 1, (ctx, l) -> ctx.banish(l.getFirst())))
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (self.zone() == ZoneType.GRAVEYARD && me(ctx).freeMonsterZone() >= 0)
                        ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self));
                }).build()));

        // Pyramid of Wonders
        r.register(SimpleScript.of(66835946L,
                activation().build(),
                EffectDefinition.builder("power", EffectType.CONTINUOUS).scalingAura(
                        (ctx, c) -> c.controller() == ctx.controller() && c.zone() == ZoneType.MONSTER_ZONE && ctx.race(c) == MonsterRace.ZOMBIE,
                        ctx -> 200 * ctx.state().player(ctx.opponent()).monsters().size(), ctx -> 0).build(),
                EffectDefinition.builder("wonder", EffectType.CONTINUOUS).restriction(RestrictionKind.SENT_INSTEAD_OF_LONE_MONSTER,
                        (ctx, m) -> m.controller() == ctx.controller() && m.isFaceUp() && ctx.race(m) == MonsterRace.ZOMBIE
                                && me(ctx).monsters().stream().filter(c -> c.isFaceUp() && ctx.race(c) == MonsterRace.ZOMBIE).count() == 1).build()));

        // The Fountain in the Sky
        r.register(SimpleScript.of(92223641L,
                activation().build(),
                EffectDefinition.builder("spring", EffectType.TRIGGER).optional().allowedInDamageStep().recoversLp(DamageThreat.CONTROLLER)
                        .when((ctx, e) -> faceUp(ctx.source()) && fallen(ctx, e) != null)
                        .cost(Cost.of(ctx -> ctx.recentEvents().stream().anyMatch(e -> fallen(ctx, e) != null), ctx -> {
                            for (DuelEvent e : ctx.recentEvents()) {
                                CardInstance c = fallen(ctx, e);
                                if (c == null) continue;
                                ctx.setCostValue(c.data.monster().atk());
                                ctx.banish(c);
                                return;
                            }
                        }))
                        .resolve(ctx -> ctx.gainLifePoints(ctx.controller(), ctx.costValue())).build()));

        // Leeching the Light
        r.register(SimpleScript.of(90263923L, activation()
                .condition(ctx -> me(ctx).monsters().stream().anyMatch(c -> c.position().isAttack() && c.isFaceUp()))
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent())
                        .and((ctx, c) -> ctx.hasAttribute(c, Attribute.LIGHT))))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                    int atk = ctx.effectiveAtk(t);
                    for (CardInstance m : List.copyOf(me(ctx).monsters()))
                        if (m.isFaceUp() && m.position().isAttack()) ctx.modifyStatsUntil(m, atk, 0, EffectContext.Until.END_OF_TURN);
                }).build()));

        // Power Frame
        r.register(SimpleScript.of(53656677L, activation()
                .condition(ctx -> {
                    CardInstance a = ctx.attacker(), t = ctx.attackTarget();
                    return a != null && t != null && a.controller() == ctx.opponent() && t.controller() == ctx.controller() && t.isFaceUp()
                            && ctx.effectiveAtk(a) > ctx.effectiveAtk(t);
                })
                .target(Targeting.exactly(1, (ctx, c) -> c == ctx.attackTarget()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0), a = ctx.attacker();
                    if (a == null || !ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                    int gain = Math.max(0, ctx.effectiveAtk(a) - ctx.effectiveAtk(t));
                    if (ctx.negateAttack() && faceUp(ctx.source())) ctx.equip(ctx.source(), t, gain, 0);
                }).build()));

        // Assault Spirits
        r.register(SimpleScript.of(87043568L,
                activation().target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByYou())))
                        .resolve(ctx -> {
                            if (faceUp(ctx.source()) && ctx.isStillValidTarget(ctx.target(0)) && ctx.target(0).isFaceUp())
                                ctx.equip(ctx.source(), ctx.target(0), 0, 0);
                        }).build(),
                EffectDefinition.builder("spirit", EffectType.QUICK).oncePerTurn().allowedInDamageStep()
                        .condition(ctx -> faceUp(ctx.source()) && ctx.state().phase() == Phase.BATTLE && ctx.state().damageTiming() != null
                                && ctx.damageNotYetCalculated() && ctx.attacker() != null && ctx.attacker() == ctx.equippedMonster(ctx.source()))
                        .cost(Cost.sending(Cost.choose("ygocraft.select.hand_to_send", ctx -> me(ctx).hand().stream()
                                .filter(c -> c.data.isMonster() && c.data.monster().atk() >= 0 && c.data.monster().atk() <= 1000).toList(), 1,
                                (ctx, l) -> {
                                    ctx.setCostValue(l.getFirst().data.monster().atk());
                                    ctx.sendToGraveyard(l.getFirst());
                                })))
                        .resolve(ctx -> {
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            if (m != null && m.isFaceUp()) ctx.modifyStatsUntil(m, ctx.costValue(), 0, EffectContext.Until.END_OF_TURN);
                        }).build()));
    }

    private static boolean faceUp(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static EffectDefinition.Builder activation() { return EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION); }

    private static int lights(EffectContext ctx) {
        return (int) me(ctx).monsters().stream().filter(c -> c.isFaceUp() && ctx.hasAttribute(c, Attribute.LIGHT)).count();
    }

    private static List<CardInstance> synchros(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).graveyard().stream()
                .filter(c -> c.data.isMonster() && c.data.monster().frame() == MonsterFrame.SYNCHRO).toList();
    }

    /** Monstre LUMIÈRE de cet événement, détruit au combat et dans votre Cimetière, ou null. */
    private static CardInstance fallen(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.CardDestroyed d && d.byBattle())) return null;
        CardInstance c = ctx.state().card(d.uid());
        return c != null && c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                && ctx.hasAttribute(c, Attribute.LIGHT) ? c : null;
    }
}
