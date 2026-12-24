package com.ygocraft.cards.tshd;

import com.ygocraft.cards.rds.RdsScriptsB;
import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.chain.ChainLink;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Condition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import static com.ygocraft.engine.effect.EffectType.*;

/** The Shining Darkness, lot D : Aile Noire, Infernity, annulations et retraits. */
final class TshdScriptsD {
    private TshdScriptsD() {}

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) { return on(key, CONTINUOUS).restriction(kind, f); }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }
    private static PlayerState foe(EffectContext ctx) { return ctx.state().player(ctx.opponent()); }
    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }
    private static boolean wing(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Blackwing"); }
    private static boolean inf(CardInstance c) { return Filters.isArchetype(c, "Infernity"); }
    private static boolean infMonster(CardInstance c) { return c.data.isMonster() && inf(c); }

    /** Main vide (la carte qui s'active depuis la main ne compte pas). */
    private static boolean emptyHand(EffectContext ctx) { return me(ctx).hand().stream().allMatch(c -> c == ctx.source()); }

    private static boolean onField(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    private static List<CardInstance> handWings(EffectContext ctx) { return me(ctx).hand().stream().filter(TshdScriptsD::wing).toList(); }

    private static List<CardInstance> graveInf(EffectContext ctx) {
        return me(ctx).graveyard().stream().filter(c -> infMonster(c) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> deckNamed(EffectContext ctx, String name) {
        return me(ctx).deck().stream().filter(c -> Filters.hasName(c, name) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static void summon(EffectContext ctx, List<CardInstance> cards) {
        List<BattlePosition> positions = cards.stream().map(ctx::choosePosition).toList();
        for (int i = 0; i < cards.size() && me(ctx).freeMonsterZone() >= 0; i++)
            ctx.specialSummon(cards.get(i), ctx.controller(), positions.get(i));
    }

    /** Monstres détruits au combat (envoyés au Cimetière) et contrôlés par ce joueur quand ils ont quitté le Terrain. */
    private static List<CardInstance> myBattleLosses(EffectContext ctx, List<DuelEvent> events) {
        return events.stream().filter(e -> e instanceof DuelEvent.CardDestroyed d && d.byBattle())
                .map(e -> ctx.state().card(((DuelEvent.CardDestroyed) e).uid()))
                .filter(c -> c != null && c.zone() == ZoneType.GRAVEYARD && ctx.controllerWhenItLeftTheField(c) == ctx.controller())
                .toList();
    }

    private static boolean opponentDeclaredDirect(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.AttackDeclared a) || a.targetUid() >= 0) return false;
        CardInstance m = ctx.state().card(a.attackerUid());
        return m != null && m.controller() == ctx.opponent() && m.zone() == ZoneType.MONSTER_ZONE;
    }

    /** Dommages de combat que ce joueur vient de subir (0 si aucun). */
    private static int battleDamageTaken(EffectContext ctx) {
        return ctx.recentEvents().stream().filter(e -> e instanceof DuelEvent.BattleDamage b && b.player() == ctx.controller())
                .mapToInt(e -> ((DuelEvent.BattleDamage) e).amount()).max().orElse(0);
    }

    private static boolean beforeCalculation(EffectContext ctx) {
        return ctx.state().damageTiming() == null || ctx.damageNotYetCalculated();
    }

    private static List<CardInstance> lightOrDarkSummoned(EffectContext ctx) {
        return ctx.beingSummoned().stream().filter(c -> ctx.hasAttribute(c, Attribute.LIGHT) || ctx.hasAttribute(c, Attribute.DARK)).toList();
    }

    /** Le maillon cible et détruirait exactement 1 monstre à moi. */
    private static boolean threatensMyMonster(EffectContext ctx, ChainLink link) {
        if (link == null || link.targetUids().size() != 1) return false;
        if (!ctx.threatensMonsters(link) && !link.effect().destroysTargets()) return false;
        CardInstance t = ctx.state().card(link.targetUids().getFirst());
        return t != null && t.zone() == ZoneType.MONSTER_ZONE && t.controller() == ctx.controller();
    }

    static void register(CardScriptRegistry r) {
        blackwing(r);
        infernity(r);
        others(r);
    }

    private static void blackwing(CardScriptRegistry r) {
        // Blackwing - Ghibli the Searing Wind
        add(r, 26775203L,
                on("guard", TRIGGER).optional().fromHand().specialSummons()
                        .when((ctx, e) -> ctx.source().zone() == ZoneType.HAND && opponentDeclaredDirect(ctx, e))
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.HAND && me(ctx).freeMonsterZone() >= 0)
                                ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                        }),
                on("switch", IGNITION).oncePerTurn().condition(ctx -> monsterUp(ctx.source()))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (!monsterUp(self)) return;
                            int atk = ctx.originalAtk(self), def = ctx.originalDef(self);
                            ctx.setOriginalAtk(self, def, EffectContext.Until.END_OF_TURN);
                            ctx.setOriginalDef(self, atk, EffectContext.Until.END_OF_TURN);
                        }));

        // Blackwing - Gust the Backblast
        add(r, 52869807L,
                on("procedure", CONTINUOUS).handSpecialSummon((ctx, mats) -> mats.isEmpty()
                        && me(ctx).monsters().isEmpty() && me(ctx).spellTraps().isEmpty()),
                on("gust", CONTINUOUS).scalingAura((ctx, c) -> c == ctx.attacker() && c.controller() == ctx.opponent()
                                && ctx.state().battleStep() == BattleStep.DAMAGE && ctx.attackTarget() != null
                                && ctx.attackTarget().controller() == ctx.controller() && wing(ctx.attackTarget()),
                        ctx -> -300, ctx -> 0));

        // Blackwing - Breeze the Zephyr — « pas de Matériel Synchro sauf Aile Noire » : MaterialRules (d'après le texte)
        add(r, 89258906L, on("breeze", TRIGGER).optional().fromHand().specialSummons()
                .when((ctx, e) -> ctx.source().zone() == ZoneType.HAND && (e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid
                        && m.from() == ZoneType.DECK && m.to() == ZoneType.HAND
                        || e instanceof DuelEvent.CardDrawn d && d.uid() == ctx.source().uid && ctx.drawnByEffect(d)))
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND && me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(ctx.source()))
                .resolve(ctx -> {
                    if (ctx.source().zone() == ZoneType.HAND && me(ctx).freeMonsterZone() >= 0)
                        ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                }));

        // Hunter of Black Feathers
        add(r, 73018302L, on("hunt", IGNITION).destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .condition(ctx -> {
                    if (!monsterUp(ctx.source())) return false;
                    List<CardInstance> up = foe(ctx).monsters().stream().filter(CardInstance::isFaceUp).toList();
                    return up.size() >= 2 && up.stream().map(ctx::race).distinct().count() == 1;
                })
                .cost(Cost.choose("ygocraft.select.send_cost", ctx -> me(ctx).hand(), 1, (ctx, one) -> one.forEach(ctx::sendToGraveyard)))
                .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.opponent()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.destroy(t);
                }));

        // Black-Winged Dragon
        add(r, 9012916L,
                rule("feather", RestrictionKind.EFFECT_DAMAGE_BECOMES_COUNTER, Filters.self()),
                on("weight", CONTINUOUS).scalingAura(Filters.self(), ctx -> -700 * ctx.cardCounter(ctx.source(), "shown_counter"), ctx -> 0),
                on("release", IGNITION).oncePerTurn().inflictsDamage(DamageThreat.OPPONENT)
                        .condition(ctx -> monsterUp(ctx.source()) && ctx.cardCounter(ctx.source(), "shown_counter") > 0)
                        .cost(Cost.of(ctx -> ctx.cardCounter(ctx.source(), "shown_counter") > 0, ctx -> {
                            ctx.setCostValue(ctx.cardCounter(ctx.source(), "shown_counter"));
                            ctx.setCardCounter(ctx.source(), "shown_counter", 0);
                        }))
                        .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                            int before = ctx.effectiveAtk(t);
                            ctx.modifyStats(t, -700 * ctx.costValue(), 0);
                            int lost = before - ctx.effectiveAtk(t);
                            if (lost > 0) ctx.inflictDamage(ctx.opponent(), lost);
                        }));

        // Black-Winged Strafe
        add(r, 67779172L, on("activate", CARD_ACTIVATION)
                .cost(Cost.choose("ygocraft.select.send_cost", TshdScriptsD::handWings, 1, (ctx, one) -> one.forEach(ctx::sendToGraveyard)))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()
                        && c.position().isDefense()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.position().isDefense()) ctx.sendToGraveyard(t);
                }));

        // Cards for Black Feathers
        add(r, 4168871L, on("activate", CARD_ACTIVATION).hardOncePerTurn().drawsCards()
                .condition(ctx -> !ctx.specialSummonedThisTurn(ctx.controller()) && me(ctx).deck().size() >= 2)
                .cost(Cost.choose("ygocraft.select.banish_cost", TshdScriptsD::handWings, 1, (ctx, one) -> {
                    one.forEach(ctx::banish);
                    int you = ctx.controller();
                    ctx.restrictThisTurn(RestrictionKind.SPECIAL_SUMMON_BLOCKED, (c2, c) -> c.controller() == you);
                }))
                .resolve(ctx -> ctx.draw(ctx.controller(), 2)));

        // Blackwing - Backlash
        add(r, 89040386L, on("activate", CARD_ACTIVATION).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> ctx.recentEvents().stream().anyMatch(e -> opponentDeclaredDirect(ctx, e))
                        && me(ctx).graveyard().stream().filter(TshdScriptsD::wing).count() >= 5)
                .resolve(ctx -> ctx.destroyAll(List.copyOf(foe(ctx).monsters()))));

        // Blackwing - Bombardment
        add(r, 25435080L, on("activate", CARD_ACTIVATION).allowedInDamageStep()
                .condition(TshdScriptsD::beforeCalculation)
                .cost(Cost.choose("ygocraft.select.tribute_cost", ctx -> me(ctx).monsters().stream()
                                .filter(c -> wing(c) && me(ctx).monsters().stream().anyMatch(s -> s != c && synchro(s))).toList(),
                        1, (ctx, one) -> {
                            ctx.setCostValue(ctx.effectiveAtk(one.getFirst()));
                            ctx.tribute(one.getFirst());
                        }))
                .target(Targeting.exactly(1, (ctx, c) -> c.controller() == ctx.controller() && synchro(c)).chosenAfterCost())
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp())
                        ctx.modifyStatsUntil(t, ctx.costValue(), 0, EffectContext.Until.END_OF_TURN);
                }));

        // Black Thunder
        add(r, 52833089L, on("activate", CARD_ACTIVATION).allowedInDamageStep().inflictsDamage(DamageThreat.OPPONENT)
                .condition(ctx -> myBattleLosses(ctx, ctx.recentEvents()).stream().anyMatch(TshdScriptsD::wing))
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 400 * foeCardCount(ctx))));
    }

    private static boolean synchro(CardInstance c) { return monsterUp(c) && c.data.monster().frame() == MonsterFrame.SYNCHRO; }

    private static int foeCardCount(EffectContext ctx) {
        return (int) Stream.concat(foe(ctx).monsters().stream(), foe(ctx).spellTraps().stream()).distinct().count();
    }

    private static void infernity(CardScriptRegistry r) {
        // Infernity Mirage
        add(r, 86197239L,
                rule("no_grave", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED_FROM_GRAVEYARD, Filters.self()),
                on("mirage", IGNITION).specialSummons()
                        .condition(ctx -> emptyHand(ctx) && me(ctx).monsters().size() <= PlayerState.MONSTER_ZONES - 1)
                        .cost(Cost.tributeSelf())
                        .target(Targeting.exactly(2, (ctx, c) -> c != ctx.source() && c.zone() == ZoneType.GRAVEYARD
                                && c.owner == ctx.controller() && infMonster(c) && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> summon(ctx, ctx.targets().stream().filter(ctx::isStillValidTarget).toList())));

        // Infernity Randomizer
        add(r, 13582837L, on("reload", IGNITION).oncePerTurn().drawsCards().inflictsDamage(DamageThreat.BOTH)
                .condition(ctx -> monsterUp(ctx.source()) && emptyHand(ctx) && !me(ctx).deck().isEmpty())
                .resolve(ctx -> {
                    int before = me(ctx).hand().size();
                    ctx.draw(ctx.controller(), 1);
                    if (me(ctx).hand().size() <= before) return;
                    CardInstance c = me(ctx).hand().getLast();
                    ctx.reveal(c);
                    if (c.data.isMonster()) ctx.inflictDamage(ctx.opponent(), c.data.monster().level() * 200);
                    else ctx.inflictDamage(ctx.controller(), 500);
                }));

        // Infernity Beetle
        add(r, 49080532L, on("swarm", IGNITION).specialSummons()
                .condition(ctx -> monsterUp(ctx.source()) && emptyHand(ctx) && !deckNamed(ctx, "Infernity Beetle").isEmpty())
                .cost(Cost.tributeSelf())
                .resolve(ctx -> {
                    List<CardInstance> found = deckNamed(ctx, "Infernity Beetle");
                    int max = Math.min(2, Math.min(found.size(), PlayerState.MONSTER_ZONES - me(ctx).monsters().size()));
                    if (max <= 0) return;
                    summon(ctx, ctx.select("ygocraft.select.special_summon", found, 1, max));
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Infernity Avenger — le Niveau repris est celui imprimé sur le monstre détruit
        // shortcut: un Niveau modifié au moment de la destruction n'est pas repris ; à lire à la sortie du Terrain si besoin.
        add(r, 85475641L, on("avenge", TRIGGER).optional().canMissTiming().allowedInDamageStep().specialSummons()
                .when((ctx, e) -> ctx.source().zone() == ZoneType.GRAVEYARD && !avenged(ctx, List.of(e)).isEmpty())
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && emptyHand(ctx) && me(ctx).freeMonsterZone() >= 0
                        && ctx.canBeSpecialSummoned(ctx.source()))
                .cost(Cost.of(Condition.ALWAYS, ctx -> ctx.setCostValue(avenged(ctx, ctx.triggerEvents()).stream()
                        .mapToInt(c -> c.data.monster().level()).findFirst().orElse(0))))
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (self.zone() != ZoneType.GRAVEYARD || !emptyHand(ctx) || me(ctx).freeMonsterZone() < 0) return;
                    if (ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self)) && ctx.costValue() > 0)
                        ctx.setCardCounter(ctx.state().card(self.uid), DuelEngine.LEVEL_FIXED_KEY, ctx.costValue());
                }));

        // Infernity Doom Dragon
        add(r, 72896720L, on("doom", IGNITION).oncePerTurn().destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .inflictsDamage(DamageThreat.OPPONENT)
                .condition(ctx -> monsterUp(ctx.source()) && emptyHand(ctx))
                .cost(Cost.of(Condition.ALWAYS, ctx -> ctx.forbidAttackUntilTurn(ctx.source(), ctx.state().turnNumber() + 1)))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    int half = ctx.effectiveAtk(t) / 2;
                    if (ctx.destroy(t)) ctx.inflictDamage(ctx.opponent(), half);
                }));

        // ZERO-MAX
        add(r, 30562585L, on("activate", CARD_ACTIVATION).specialSummons().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> emptyHand(ctx) && me(ctx).freeMonsterZone() >= 0 && ctx.state().phase() != Phase.MAIN2)
                .cost(Cost.of(ctx -> ctx.state().phase() != Phase.MAIN2, EffectContext::noBattlePhaseThisTurn))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && infMonster(c)
                        && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || me(ctx).freeMonsterZone() < 0) return;
                    if (!ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t))) return;
                    int atk = ctx.effectiveAtk(ctx.state().card(t.uid));
                    ctx.destroyAll(ctx.state().monstersOnField().stream().filter(c -> c.isFaceUp() && ctx.effectiveAtk(c) < atk).toList());
                }));

        // Infernity Launcher
        add(r, 66957584L,
                on("activate", CARD_ACTIVATION),
                on("load", IGNITION).oncePerTurn()
                        .condition(ctx -> onField(ctx.source()) && me(ctx).hand().stream().anyMatch(TshdScriptsD::infMonster))
                        .resolve(ctx -> {
                            List<CardInstance> found = me(ctx).hand().stream().filter(TshdScriptsD::infMonster).toList();
                            if (!found.isEmpty()) ctx.sendToGraveyard(ctx.select("ygocraft.select.send", found, 1, 1).getFirst());
                        }),
                on("fire", IGNITION).specialSummons()
                        .condition(ctx -> onField(ctx.source()) && emptyHand(ctx) && me(ctx).freeMonsterZone() >= 0)
                        .cost(Cost.of(ctx -> onField(ctx.source()), ctx -> ctx.sendToGraveyard(ctx.source())))
                        .target(Targeting.upTo(2, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && infMonster(c)
                                && ctx.canBeSpecialSummoned(c)).withSetRule((ctx, s) -> s.size() <= PlayerState.MONSTER_ZONES - me(ctx).monsters().size()))
                        .resolve(ctx -> {
                            if (emptyHand(ctx)) summon(ctx, ctx.targets().stream().filter(ctx::isStillValidTarget).toList());
                        }));

        // Infernity Reflector
        add(r, 15313433L, on("activate", CARD_ACTIVATION).allowedInDamageStep().specialSummons().inflictsDamage(DamageThreat.OPPONENT)
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && myBattleLosses(ctx, ctx.recentEvents()).stream().anyMatch(TshdScriptsD::inf))
                .cost(Cost.of(ctx -> me(ctx).hand().isEmpty() || !ctx.isRuleActive(RestrictionKind.NO_DISCARD_COSTS),
                        ctx -> List.copyOf(me(ctx).hand()).forEach(ctx::discard)))
                .target(Targeting.exactly(1, (ctx, c) -> infMonster(c) && ctx.canBeSpecialSummoned(c)
                        && myBattleLosses(ctx, ctx.recentEvents()).contains(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && me(ctx).freeMonsterZone() >= 0) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                    ctx.inflictDamage(ctx.opponent(), 1000);
                }));

        // Infernity Break
        add(r, 51717541L, on("activate", CARD_ACTIVATION).destroysTargets()
                .threatensMonsters(MonsterThreat.TARGETED_MONSTER).destroysSpellTraps(ctx -> ctx.targets().stream()
                        .anyMatch(c -> c != null && c.zone().isOnField() && c.zone() != ZoneType.MONSTER_ZONE))
                .condition(TshdScriptsD::emptyHand)
                .target(Targeting.oneEach((ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && inf(c),
                        (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()))
                .resolve(ctx -> {
                    CardInstance grave = null, field = null;
                    for (CardInstance t : ctx.targets()) {
                        if (t.zone() == ZoneType.GRAVEYARD) grave = t;
                        else if (t.zone().isOnField()) field = t;
                    }
                    if (grave == null || !ctx.isStillValidTarget(grave)) return;
                    ctx.banish(grave);
                    if (grave.zone() == ZoneType.BANISHED && field != null && ctx.isStillValidTarget(field)) ctx.destroy(field);
                }));

        // Infernity Inferno
        add(r, 14550855L, on("activate", CARD_ACTIVATION).makesDiscard()
                .condition(ctx -> !me(ctx).hand().isEmpty() && me(ctx).deck().stream().anyMatch(TshdScriptsD::inf))
                .resolve(ctx -> {
                    List<CardInstance> hand = List.copyOf(me(ctx).hand()), deck = me(ctx).deck().stream().filter(TshdScriptsD::inf).toList();
                    int max = Math.min(2, Math.min(hand.size(), deck.size()));
                    if (max == 0) return;
                    List<CardInstance> drop = ctx.select("ygocraft.select.discard", hand, 1, max);
                    List<CardInstance> sent = ctx.select("ygocraft.select.send", deck, drop.size(), drop.size());
                    drop.forEach(ctx::discard);
                    sent.forEach(ctx::sendToGraveyard);
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Phantom Hand
        add(r, 40555959L,
                on("activate", CARD_ACTIVATION),
                on("vanish", QUICK).oncePerTurn()
                        .condition(ctx -> onField(ctx.source()) && !me(ctx).hand().isEmpty()
                                && me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && inf(c)))
                        .resolve(ctx -> {
                            if (!onField(ctx.source())) return;
                            for (CardInstance c : List.copyOf(me(ctx).hand())) {
                                ctx.banishFaceDown(c);
                                if (c.zone() == ZoneType.BANISHED) ctx.returnToHandAtStandby(c, ctx.controller(), 1);
                            }
                        }));

        // Wave-Motion Inferno
        add(r, 63665606L,
                on("activate", CARD_ACTIVATION),
                on("boost", CONTINUOUS).scalingAura((ctx, c) -> monsterUp(c) && c.controller() == ctx.controller() && inf(c)
                        && me(ctx).hand().isEmpty(), ctx -> 400, ctx -> 400),
                on("vent", IGNITION)
                        .condition(ctx -> onField(ctx.source()) && !me(ctx).hand().isEmpty())
                        .cost(Cost.of(ctx -> onField(ctx.source()), ctx -> ctx.sendToGraveyard(ctx.source())))
                        .resolve(ctx -> List.copyOf(me(ctx).hand()).forEach(ctx::sendToGraveyard)));

        // Infernity Barrier
        add(r, 9059700L, on("activate", CARD_ACTIVATION).threatensMonsters(MonsterThreat.NEGATED_MONSTER).destroysSpellTraps(ctx -> true)
                .condition(ctx -> ctx.respondingTo() != null && ctx.respondingTo().controller() == ctx.opponent() && emptyHand(ctx)
                        && me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && c.position() == BattlePosition.FACE_UP_ATTACK && inf(c)))
                .resolve(ctx -> {
                    ChainLink link = ctx.respondingTo();
                    if (link != null && ctx.negateActivationOnly(link)) ctx.destroyAnywhere(link.source());
                }));

        // Infernity Destroyer
        add(r, 98954375L, on("destroyer", TRIGGER).allowedInDamageStep().inflictsDamage(DamageThreat.OPPONENT)
                .when((ctx, e) -> monsterUp(ctx.source()) && emptyHand(ctx) && e instanceof DuelEvent.CardDestroyed d && d.byBattle()
                        && ctx.destroyedByBattleThisTurn(ctx.source()).stream()
                        .anyMatch(c -> c.uid == d.uid() && c.owner == ctx.opponent() && c.zone() == ZoneType.GRAVEYARD))
                .resolve(ctx -> { if (emptyHand(ctx)) ctx.inflictDamage(ctx.opponent(), 1600); }));
    }

    /** Infernity Avenger : monstres à moi, autres que lui, détruits au combat par un monstre adverse. */
    private static List<CardInstance> avenged(EffectContext ctx, List<DuelEvent> events) {
        return myBattleLosses(ctx, events).stream()
                .filter(c -> c.data.isMonster() && !Filters.hasName(c, "Infernity Avenger")).toList();
    }

    private static void others(CardScriptRegistry r) {
        // Into the Void
        add(r, 93946239L, on("activate", CARD_ACTIVATION).drawsCards()
                .condition(ctx -> me(ctx).hand().stream().filter(c -> c != ctx.source()).count() >= 3 && !me(ctx).deck().isEmpty())
                .resolve(ctx -> {
                    int before = me(ctx).hand().size();
                    ctx.draw(ctx.controller(), 1);
                    if (me(ctx).hand().size() <= before) return;
                    int you = ctx.controller();
                    ctx.atEndPhase(end -> List.copyOf(end.state().player(you).hand()).forEach(end::discard));
                }));

        // Silent Graveyard
        add(r, 53778229L, on("activate", CARD_ACTIVATION).cost(RdsScriptsB.DISCARD_1)
                .resolve(EffectContext::negateGraveyardActivationsThisTurn));

        // Guard Mines
        add(r, 88928798L, on("activate", CARD_ACTIVATION).threatensMonsters(MonsterThreat.NEGATED_MONSTER).destroysSpellTraps(ctx -> true)
                .inflictsDamage(DamageThreat.OPPONENT)
                .condition(ctx -> threatensMyMonster(ctx, ctx.respondingTo()))
                .resolve(ctx -> {
                    ChainLink link = ctx.respondingTo();
                    if (link == null || !ctx.negateEffect(link)) return;
                    ctx.destroyAnywhere(link.source());
                    ctx.then();
                    ctx.inflictDamage(ctx.opponent(), 500);
                }));

        // Damage Gate
        add(r, 87106146L, on("activate", CARD_ACTIVATION).allowedInDamageStep().specialSummons()
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && battleDamageTaken(ctx) > 0)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                        && c.data.monster().atk() >= 0 && c.data.monster().atk() <= battleDamageTaken(ctx) && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && me(ctx).freeMonsterZone() >= 0) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                }));

        // Crevice Into the Different Dimension — l'Attribut déclaré est celui des 2 cibles (leur choix le montre)
        add(r, 49600724L, on("activate", CARD_ACTIVATION)
                .target(Targeting.exactly(2, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.data.isMonster() && ctx.canBanishFromGraveyard())
                        .withSetRule((ctx, s) -> s.size() == 2 && Arrays.stream(Attribute.values())
                                .anyMatch(a -> ctx.hasAttribute(s.get(0), a) && ctx.hasAttribute(s.get(1), a))))
                .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).toList().forEach(ctx::banish)));

        // Synchro Ejection
        add(r, 75105429L, on("activate", CARD_ACTIVATION).drawsCards()
                .target(Targeting.exactly(1, (ctx, c) -> synchro(c) && c.controller() == ctx.opponent()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                    ctx.banish(t);
                    CardInstance now = ctx.state().card(t.uid);
                    if (now != null && now.zone() == ZoneType.MONSTER_ZONE) return;
                    ctx.then();
                    ctx.draw(ctx.opponent(), 1);
                }));

        // Chaos Trap Hole
        add(r, 11593137L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.respondingTo() == null && !lightOrDarkSummoned(ctx).isEmpty())
                .cost(Cost.payLp(2000))
                .resolve(ctx -> lightOrDarkSummoned(ctx).forEach(ctx::negateSummonAndBanish)));
    }
}
