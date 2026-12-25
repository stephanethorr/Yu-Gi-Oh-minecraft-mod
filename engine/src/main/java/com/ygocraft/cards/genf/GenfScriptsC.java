package com.ygocraft.cards.genf;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.EventListener;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

import static com.ygocraft.cards.special.SpecialScripts10C.*;
import static com.ygocraft.engine.effect.EffectType.*;

/** Generation Force, lot C. */
final class GenfScriptsC {
    private GenfScriptsC() {}

    private static boolean aquatic(MonsterRace r) {
        return r == MonsterRace.FISH || r == MonsterRace.SEA_SERPENT || r == MonsterRace.AQUA;
    }

    private static boolean normalSummon(DuelEvent.Summoned s) {
        return s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE;
    }

    private static boolean myEndPhase(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && p.timing() == null
                && ctx.state().turnPlayer() == ctx.controller();
    }

    static void register(CardScriptRegistry r) {
        // Tiras, Keeper of Genesis — tout ne vaut que tant qu'il a des Matériels.
        add(r, 31386180L,
                on("shield", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT,
                        (ctx, c) -> c == ctx.source() && ctx.overlayCount(c) > 0),
                on("mark", CONTINUOUS).onEvent((ctx, e) -> {
                    CardInstance me = ctx.source();
                    if (monsterUp(me) && e instanceof DuelEvent.AttackDeclared a && (a.attackerUid() == me.uid || a.targetUid() == me.uid))
                        ctx.setCardCounter(me, "battled", ctx.state().turnNumber());
                }),
                on("strike", TRIGGER).threatensMonsters(MonsterThreat.TARGETED_MONSTER).destroysTargets()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.BATTLE && p.step() == BattleStep.END
                                && monsterUp(ctx.source()) && ctx.overlayCount(ctx.source()) > 0
                                && ctx.cardCounter(ctx.source(), "battled") == ctx.state().turnNumber())
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            if (monsterUp(ctx.source()) && ctx.overlayCount(ctx.source()) > 0 && ctx.isStillValidTarget(ctx.target(0)))
                                ctx.destroy(ctx.target(0));
                        }),
                on("fade", TRIGGER)
                        .when((ctx, e) -> myEndPhase(ctx, e) && monsterUp(ctx.source()) && ctx.overlayCount(ctx.source()) > 0)
                        .resolve(ctx -> {
                            CardInstance me = ctx.source();
                            if (monsterUp(me) && ctx.overlayCount(me) > 0)
                                ctx.detachMaterial(ctx.select("ygocraft.select.detach", me.overlayUnits(), 1, 1).getFirst());
                        }));

        // Explosive Urchin
        CardFilter foeTrap = (ctx, c) -> c.zone().isOnField() && c.isFaceUp() && c.data.isTrap() && c.controller() == ctx.opponent();
        java.util.function.Predicate<EffectContext> trapUp = ctx -> ctx.state().allCards().stream().anyMatch(c -> foeTrap.test(ctx, c));
        add(r, 52140003L,
                on("activate", CARD_ACTIVATION).condition(ctx -> {
                    var link = ctx.respondingTo();
                    return link != null && link.controller() == ctx.opponent() && link.source().data.isTrap()
                            && link.effect().type() == CARD_ACTIVATION && trapUp.test(ctx);
                }),
                on("burn", TRIGGER).inflictsDamage((ctx, p) -> p == ctx.opponent())
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY && p.timing() == null
                                && ctx.state().turnPlayer() == ctx.controller() && ctx.source().isFaceUp() && trapUp.test(ctx))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().isFaceUp() && trapUp.test(ctx))
                                ctx.inflictDamage(ctx.opponent(), 1000);
                        }),
                on("fuse", CONTINUOUS).onEvent((ctx, e) -> {
                    CardInstance me = ctx.source();
                    if (me.zone() != ZoneType.SPELL_TRAP_ZONE || !me.isFaceUp() || !myEndPhase(ctx, e)) return;
                    int n = ctx.cardCounter(me, "shown_end_phases") + 1;
                    ctx.setCardCounter(me, "shown_end_phases", n);
                    if (n >= 3) ctx.sendToGraveyard(me);
                }));

        // Perditious Puppeteer
        CardFilter weak = (ctx, c) -> monsterUp(c) && c.controller() == ctx.opponent() && ctx.levelAtMost(c, 3);
        add(r, 71564150L, on("strings", IGNITION).oncePerTurn()
                .condition(ctx -> monsterUp(ctx.source()) && ctx.controlCanChange() && me(ctx).freeMonsterZone() >= 0
                        && ctx.state().monstersOnField().stream().anyMatch(c -> weak.test(ctx, c)))
                .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> me(ctx).hand(), 1, (ctx, l) -> ctx.discard(l.getFirst())))
                .resolve(ctx -> {
                    List<CardInstance> taken = new java.util.ArrayList<>();
                    for (CardInstance c : ctx.state().monstersOnField().stream().filter(c -> weak.test(ctx, c)).toList())
                        if (me(ctx).freeMonsterZone() >= 0 && ctx.takeControl(c, EffectContext.Until.END_OF_TURN)) {
                            taken.add(c);
                            ctx.forbidTributeThisTurn(c);
                        }
                    if (taken.isEmpty()) return;
                    var lives = taken.stream().collect(java.util.stream.Collectors.toMap(c -> c.uid, CardInstance::incarnation));
                    CardFilter theirs = (x, c) -> lives.getOrDefault(c.uid, -1) == c.incarnation();
                    ctx.restrictThisTurn(RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED, theirs);
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_SYNCHRO_MATERIAL, theirs);
                }));

        // Wingtortoise
        add(r, 10132124L, on("glide", TRIGGER).optional().canMissTiming().specialSummons()
                .when((ctx, e) -> {
                    ZoneType from = ctx.source().zone();
                    if (from != ZoneType.HAND && from != ZoneType.GRAVEYARD || !(e instanceof DuelEvent.CardMoved m)
                            || m.from() != ZoneType.MONSTER_ZONE || m.to() != ZoneType.BANISHED) return false;
                    CardInstance c = ctx.state().card(m.uid());
                    return c != null && c.data.isMonster() && aquatic(c.data.monster().race())
                            && ctx.wasFaceUpWhenItLeftTheField(c) && ctx.controllerWhenItLeftTheField(c) == ctx.controller();
                })
                .resolve(ctx -> {
                    CardInstance s = ctx.source();
                    if ((s.zone() == ZoneType.HAND || s.zone() == ZoneType.GRAVEYARD) && me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(s))
                        ctx.specialSummon(s, ctx.controller(), ctx.choosePosition(s));
                }));

        // Space-Time Police
        add(r, 47126872L,
                on("arrest", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.type().isSpecial() && s.uid() == ctx.source().uid)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.isFaceUp() && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0), me = ctx.source();
                            if (!ctx.isStillValidTarget(t)) return;
                            int uid = t.uid;
                            ctx.banish(t);
                            CardInstance b = ctx.state().card(uid);
                            if (b == null || b.zone() != ZoneType.BANISHED || !monsterUp(me)) return;
                            ctx.setCardCounter(me, "arrested", uid + 1);
                            ctx.setCardCounter(me, "arrested_life", b.incarnation());
                        }),
                on("release", TRIGGER).specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid
                                && m.from() == ZoneType.MONSTER_ZONE && ctx.previousCardCounter(ctx.source(), "arrested") > 0)
                        .resolve(ctx -> {
                            CardInstance b = ctx.state().card(ctx.previousCardCounter(ctx.source(), "arrested") - 1);
                            if (b == null || b.zone() != ZoneType.BANISHED
                                    || b.incarnation() != ctx.previousCardCounter(ctx.source(), "arrested_life")) return;
                            if (!b.data.isMonster()) ctx.setFromHand(b);   // shortcut: du côté de son propriétaire (= l'adversaire sauf carte volée)
                            else if (ctx.state().player(ctx.opponent()).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(b, BattlePosition.FACE_DOWN_DEFENSE))
                                ctx.specialSummon(b, ctx.opponent(), BattlePosition.FACE_DOWN_DEFENSE);
                        }));

        // Master of the Flaming Dragonswords
        add(r, 34160055L, on("temper", TRIGGER).optional()
                .when((ctx, e) -> {
                    if (!(e instanceof DuelEvent.Summoned s) || !normalSummon(s) || s.player() != ctx.controller() || !monsterUp(ctx.source())) return false;
                    CardInstance m = ctx.state().card(s.uid());
                    return m != null && monsterUp(m) && !Filters.hasName(m, ctx.source().data.name());
                })
                .resolve(ctx -> {
                    for (DuelEvent e : ctx.triggerEvents())
                        if (e instanceof DuelEvent.Summoned s && normalSummon(s) && s.player() == ctx.controller() && s.uid() != ctx.source().uid) {
                            CardInstance m = ctx.state().card(s.uid());
                            if (m != null && monsterUp(m)) ctx.lowerLevelOnField(m, -1);   // « perdre -1 Niveau » = +1
                            break;
                        }
                    if (monsterUp(ctx.source())) ctx.modifyStatsUntil(ctx.source(), 300, 0, EffectContext.Until.END_OF_TURN);
                }));

        // Jawsman
        add(r, 50532786L,
                on("no_special", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, Filters.self()),
                on("water_tributes", CONTINUOUS).restriction(RestrictionKind.TRIBUTES_MUST_MATCH, (ctx, c) -> ctx.hasAttribute(c, Attribute.WATER)),
                on("school", CONTINUOUS).scalingAura(Filters.self(), ctx -> 300 * (int) me(ctx).monsters().stream()
                        .filter(c -> c != ctx.source() && c.isFaceUp() && ctx.hasAttribute(c, Attribute.WATER)).count(), ctx -> 0));

        // Lost Blue Breaker
        add(r, 95231062L, on("break", IGNITION).destroysTargets().destroysSpellTraps(ctx -> true)
                .condition(ctx -> monsterUp(ctx.source()) && ctx.state().monstersOnField().stream()
                        .anyMatch(c -> c != ctx.source() && c.isFaceUp() && aquatic(ctx.race(c))))
                .cost(Cost.tributeSelf())
                .target(Targeting.exactly(1, Filters.spellTrapOnField()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }));

        // Double or Nothing!
        add(r, 94770493L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.state().phase() == Phase.BATTLE && ctx.negatedAttacker() != null)
                .target(Targeting.exactly(1, (ctx, c) -> c == ctx.negatedAttacker() && c.isFaceUp()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !monsterUp(t)) return;
                    ctx.allowAttackAgain(t);
                    int uid = t.uid, life = t.incarnation();
                    ctx.watchEvents(ctx.state().turnNumber(), (c2, e) -> {
                        CardInstance m = c2.state().card(uid);
                        if (m == null || m.incarnation() != life || !monsterUp(m)) return true;
                        if (!(e instanceof DuelEvent.PhaseChanged p) || p.timing() != DamageStepTiming.START || c2.attacker() != m) return false;
                        c2.modifyStatsUntil(m, c2.effectiveAtk(m), 0, EffectContext.Until.END_OF_DAMAGE_STEP);
                        return true;
                    });
                }));

        // Adreus, Keeper of Armageddon
        add(r, 94119480L, on("reap", IGNITION).oncePerTurn().destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .destroysSpellTraps(ctx -> true)
                .condition(ctx -> monsterUp(ctx.source()))
                .cost(Cost.detach(1))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.isFaceUp() && c.controller() == ctx.opponent()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }));

        // Orient Dragon
        add(r, 68124775L, on("exile", TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.type() == SummonType.SYNCHRO && s.uid() == ctx.source().uid)
                .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.opponent()
                        && c.data.monster().frame() == MonsterFrame.SYNCHRO))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.banish(ctx.target(0)); }));

        // Quill Pen of Gulldos
        CardFilter wind = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                && ctx.hasAttribute(c, Attribute.WIND);
        CardFilter field = (ctx, c) -> c.zone().isOnField() && c != ctx.source();
        add(r, 27980138L, on("activate", CARD_ACTIVATION)
                .target(Targeting.exactly(3, wind.or(field)).withSetRule((ctx, s) ->
                        s.stream().filter(c -> wind.test(ctx, c)).count() == 2 && s.stream().filter(c -> field.test(ctx, c)).count() == 1))
                .resolve(ctx -> {
                    List<CardInstance> birds = ctx.targets().stream().filter(c -> wind.test(ctx, c)).toList();
                    if (birds.size() != 2 || !birds.stream().allMatch(ctx::isStillValidTarget)) return;
                    CardInstance back = ctx.targets().stream().filter(c -> field.test(ctx, c)).findFirst().orElse(null);
                    boolean bounce = back != null && ctx.isStillValidTarget(back);
                    birds.forEach(ctx::sendToDeckBottom);
                    ctx.shuffleDeck(ctx.controller());
                    if (bounce) ctx.returnToHand(back);
                }));

        // Smashing Horn
        add(r, 93396832L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> {
                    var link = ctx.respondingTo();
                    return link != null && link.effect().monsterThreat() == MonsterThreat.NEGATED_MONSTER
                            && (link.source().data.isMonster() || link.source().data.isTrap());
                })
                .resolve(ctx -> { if (ctx.respondingTo() != null) ctx.negateActivation(ctx.respondingTo()); }));

        // Spearfish Soldier
        add(r, 84569017L, on("school", CONTINUOUS).scalingAura(Filters.self(), ctx -> 100 * (int) ctx.state().allCards().stream()
                .filter(c -> c.zone() == ZoneType.BANISHED && c.owner == ctx.controller() && c.isFaceUp() && c.data.isMonster()
                        && aquatic(c.data.monster().race())).count(), ctx -> 0));

        // Damage Vaccine Omega MAX
        add(r, 98535702L, on("activate", CARD_ACTIVATION).allowedInDamageStep().recoversLp((ctx, p) -> p == ctx.controller())
                .condition(ctx -> damageTaken(ctx) > 0)
                .cost(Cost.of(ctx -> damageTaken(ctx) > 0, ctx -> ctx.setCostValue(damageTaken(ctx))))
                .resolve(ctx -> ctx.gainLifePoints(ctx.controller(), ctx.costValue())));
    }

    private static int damageTaken(EffectContext ctx) {
        int last = 0;
        for (DuelEvent e : ctx.recentEvents()) {
            if (e instanceof DuelEvent.BattleDamage b && b.player() == ctx.controller()) last = b.amount();
            else if (e instanceof DuelEvent.EffectDamage d && d.player() == ctx.controller()) last = d.amount();
        }
        return last;
    }
}
