package com.ygocraft.cards.tshd;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectContext.Until;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

import static com.ygocraft.engine.effect.EffectType.*;

/** The Shining Darkness, lot E. */
final class TshdScriptsE {
    private TshdScriptsE() {}

    static void register(CardScriptRegistry r) {
        // Changer Synchron
        add(r, 25652655L, on("switch", TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.type() == SummonType.SYNCHRO && ctx.source().zone() == ZoneType.GRAVEYARD
                        && ctx.state().card(s.uid()) != null && ctx.synchroMaterialsInGraveyard(ctx.state().card(s.uid())).contains(ctx.source()))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t))
                        ctx.changePosition(t, t.position().isAttack() ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK);
                }));

        // Trust Guardian / Flare Resonator : effets donnés au Synchro par le moteur.
        add(r, 87319876L, rule("guard", RestrictionKind.SYNCHRO_GUARD, Filters.self()));
        add(r, 13708425L, rule("flare", RestrictionKind.SYNCHRO_BONUS_ATK_300, Filters.self()));

        // Synchro Magnet
        add(r, 50702124L,
                on("procedure", CONTINUOUS).cannotNormalSummon(),
                rule("free", RestrictionKind.FREELY_SPECIAL_SUMMONABLE, Filters.self()),
                on("cling", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.type() == SummonType.SYNCHRO && s.player() == ctx.controller()
                                && ctx.source().zone() == ZoneType.HAND)
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.HAND && me(ctx).freeMonsterZone() >= 0)
                                ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                        }));

        // Chaos King Archfiend
        add(r, 36407615L, on("chaos", TRIGGER).optional()
                .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.attackerUid() == ctx.source().uid && monsterUp(ctx.source()))
                .condition(ctx -> ctx.state().player(ctx.opponent()).monsters().stream().anyMatch(CardInstance::isFaceUp))
                .resolve(ctx -> ctx.state().player(ctx.opponent()).monsters().stream().filter(CardInstance::isFaceUp).toList().forEach(m -> {
                    int atk = ctx.effectiveAtk(m), def = ctx.effectiveDef(m);
                    ctx.modifyStatsUntil(m, def - atk, atk - def, Until.END_OF_BATTLE_PHASE);
                })));

        // Splendid Rose
        add(r, 4290468L,
                on("prune", IGNITION).oncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()))
                        .cost(plant())
                        .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent())))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !monsterUp(t)) return;
                            ctx.modifyStatsUntil(t, -(ctx.effectiveAtk(t) / 2), 0, Until.END_OF_TURN);
                        }),
                on("bloom", QUICK)
                        .condition(ctx -> monsterUp(ctx.source()) && ctx.state().phase() == Phase.BATTLE
                                && ctx.state().turnPlayer() == ctx.controller() && ctx.attacker() == null && ctx.source().attacksThisTurn() == 1)
                        .cost(plant())
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (!monsterUp(self)) return;
                            ctx.modifyStatsUntil(self, -(ctx.effectiveAtk(self) / 2), 0, Until.END_OF_TURN);
                            ctx.allowAttacks(self, 2);
                        }));

        // Chaos Goddess
        add(r, 31385077L, on("raise", IGNITION).oncePerTurn().specialSummons()
                .condition(ctx -> monsterUp(ctx.source()) && me(ctx).freeMonsterZone() >= 0)
                .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_graveyard", ctx -> me(ctx).hand().stream()
                        .filter(c -> c.data.isMonster() && ctx.hasAttribute(c, Attribute.LIGHT)).toList(), 1, (ctx, l) -> ctx.sendToGraveyard(l.getFirst()))))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                        && ctx.level(c) >= 5 && ctx.hasAttribute(c, Attribute.DARK) && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || me(ctx).freeMonsterZone() < 0) return;
                    if (ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t))) ctx.forbidSynchroMaterial(ctx.state().card(t.uid));
                }));

        // Intercept Wave
        add(r, 39440937L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> !synchros(ctx).isEmpty())
                .resolve(ctx -> {
                    synchros(ctx).stream().filter(c -> c.isFaceUp() && c.position().isAttack())
                            .forEach(c -> ctx.changePosition(c, BattlePosition.FACE_UP_DEFENSE));
                    ctx.atEndPhase(c2 -> synchros(c2).stream().filter(CardInstance::isFaceUp).toList().forEach(c2::returnToHand));
                }));
    }

    private static List<CardInstance> synchros(EffectContext ctx) {
        return ctx.state().monstersOnField().stream()
                .filter(c -> c.data.isMonster() && c.data.monster().frame() == MonsterFrame.SYNCHRO).toList();
    }

    private static Cost plant() {
        return Cost.choose("ygocraft.select.banish_graveyard",
                ctx -> ctx.banishableGraveyardMonsters((x, c) -> x.race(c) == MonsterRace.PLANT), 1, (ctx, l) -> ctx.banish(l.getFirst()));
    }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) { return on(key, CONTINUOUS).restriction(kind, f); }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }
}
