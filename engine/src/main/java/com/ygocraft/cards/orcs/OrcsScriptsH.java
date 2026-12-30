package com.ygocraft.cards.orcs;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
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

import java.util.List;
import java.util.Set;

import static com.ygocraft.engine.effect.EffectType.*;

/** Order of Chaos, lot H (et les produits spéciaux du lot). */
final class OrcsScriptsH {
    private OrcsScriptsH() {}

    private static final CardData MAIZE_TOKEN = CardData.monster(74983882L, "Maize Token",
            new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.EARTH, MonsterRace.PLANT, 1, 0, 0), "Special Summoned by a card effect.");

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, com.ygocraft.engine.effect.EffectParts.CardFilter f) {
        return on(key, CONTINUOUS).restriction(kind, f);
    }

    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static List<CardInstance> hand(EffectContext ctx) { return ctx.state().player(ctx.controller()).hand(); }

    private static List<CardInstance> grave(EffectContext ctx) { return ctx.state().player(ctx.controller()).graveyard(); }

    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }

    private static boolean monster(EffectContext ctx, CardInstance c, Attribute a) { return c.data.isMonster() && ctx.hasAttribute(c, a); }

    private static boolean sentFromFieldToGrave(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField() && m.to() == ZoneType.GRAVEYARD;
    }

    private static boolean end(DuelEvent e) {
        return e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && p.step() == null && p.timing() == null;
    }

    static void register(CardScriptRegistry r) {
        // Vampiric Koala — dommages de combat contre un monstre : autant de LP.
        add(r, 1371589L, on("drink", TRIGGER).allowedInDamageStep().recoversLp(DamageThreat.CONTROLLER)
                .when((ctx, e) -> e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid && b.player() == ctx.opponent()
                        && b.victimUid() >= 0)
                .cost(Cost.of(ctx -> true, ctx -> ctx.setCostValue(ctx.triggerEvents().stream()
                        .filter(e -> e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid)
                        .mapToInt(e -> ((DuelEvent.BattleDamage) e).amount()).sum())))
                .resolve(ctx -> ctx.gainLifePoints(ctx.controller(), ctx.costValue())));

        // Koalo-Koala — envoyez 1 Bête de la main : détruit un monstre adverse.
        add(r, 7243511L, on("throw", IGNITION).destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()))
                .cost(Cost.sending(Cost.choose("ygocraft.select.send", ctx -> hand(ctx).stream()
                        .filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.BEAST).toList(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard))))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }));

        // Dark Flattop — ranime un « Reactor » / SKY FIRE ; détruit : une Machine de Niveau 5 ou moins de la main.
        add(r, 67904682L,
                on("launch", IGNITION).oncePerTurn().specialSummons()
                        .condition(OrcsScriptsH::room)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && (c.data.name().contains("Reactor") || Filters.hasName(c, "Flying Fortress SKY FIRE"))
                                && ctx.canBeSpecialSummonedProperly(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && room(ctx)) ctx.specialSummonProperly(t, ctx.controller(), ctx.choosePosition(t));
                        }),
                on("scramble", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> sentFromFieldToGrave(ctx, e) && ctx.destroyedOnFieldThisTurn(ctx.source()))
                        .condition(ctx -> room(ctx) && !smallMachines(ctx).isEmpty())
                        .resolve(ctx -> {
                            if (!room(ctx) || smallMachines(ctx).isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", smallMachines(ctx), 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                        }));

        // M-X-Saber Invoker — détachez 1 : 1 Guerrier TERRE de Niveau 4 du Deck en Défense, détruit à la End Phase.
        add(r, 4423206L, on("invoke", IGNITION).oncePerTurn().specialSummons()
                .condition(ctx -> room(ctx) && !sabers(ctx).isEmpty())
                .cost(Cost.detach(1))
                .resolve(ctx -> {
                    if (!room(ctx) || sabers(ctx).isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", sabers(ctx), 1, 1).getFirst();
                    if (ctx.specialSummon(c, ctx.controller(), BattlePosition.FACE_UP_DEFENSE)) {
                        int life = c.incarnation();
                        ctx.atEndPhase(end -> { if (c.zone() == ZoneType.MONSTER_ZONE && c.incarnation() == life) end.destroy(c); });
                    }
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Catapult Warrior — Sacrifiez un « Junk » : dommages égaux à son ATK d'origine.
        add(r, 37474917L, on("launch", IGNITION).oncePerTurn().inflictsDamage(DamageThreat.OPPONENT)
                .cost(Cost.choose("ygocraft.select.tribute", ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                        .filter(c -> c.data.name().contains("Junk") && c.isFaceUp() && ctx.canBeTributed(c)).toList(), 1,
                        (ctx, chosen) -> {
                            ctx.setCostValue(Math.max(0, ctx.originalAtk(chosen.getFirst())));
                            chosen.forEach(ctx::tribute);
                        }))
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), ctx.costValue())));

        // X-Saber Souza — Sacrifiez un « X-Saber » : gagne 1 effet parmi 2 jusqu'à la fin du tour.
        add(r, 63612442L,
                on("empower", IGNITION)
                        .condition(ctx -> monsterUp(ctx.source()))
                        .cost(Cost.declaring(Cost.choose("ygocraft.select.tribute", ctx -> ctx.state().player(ctx.controller())
                                        .monsters().stream().filter(c -> c != ctx.source() && c.isFaceUp() && c.data.name().contains("X-Saber")
                                                && ctx.canBeTributed(c)).toList(), 1, (ctx, chosen) -> chosen.forEach(ctx::tribute)),
                                "ygocraft.select.effect", ctx -> List.of("ygocraft.option.souza_slay", "ygocraft.option.souza_trap")))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (!monsterUp(self)) return;
                            if (ctx.costValue() == 0) ctx.setCardCounter(self, "souza", ctx.state().turnNumber());
                            else {
                                int life = self.incarnation();
                                ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_TRAPS,
                                        (c2, c) -> c == self && c.incarnation() == life);
                            }
                        }),
                on("slay", TRIGGER).allowedInDamageStep().threatensMonsters()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.START && duellist(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance foe = duellist(ctx);
                            if (foe != null) ctx.destroy(foe);
                        }));

        // Junk Forward — Invocation depuis la main sans monstre.
        add(r, 56410040L, on("procedure", CONTINUOUS)
                .handSpecialSummon(ctx -> ctx.state().player(ctx.controller()).monsters().isEmpty()));

        // Shooting Quasar Dragon — attaques = nombre de non-Syntoniseurs ; annule une activation ; laisse Shooting Star.
        add(r, 35952884L,
                rule("proper", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, Filters.self()),
                on("barrage", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.BATTLE && ctx.wasSpecialSummoned(ctx.source())
                            && ctx.synchroMaterialCount(ctx.source()) > 1 && ctx.state().turnPlayer() == ctx.controller())
                        ctx.allowAttacks(ctx.source(), ctx.synchroMaterialCount(ctx.source()) - 1);
                }),
                on("negate", QUICK).oncePerTurn().allowedInDamageStep().threatensMonsters(MonsterThreat.NEGATED_MONSTER)
                        .destroysSpellTraps(ctx -> true)
                        .condition(ctx -> monsterUp(ctx.source()) && ctx.respondingTo() != null)
                        .resolve(ctx -> {
                            if (ctx.negateActivationOnly(ctx.respondingTo())) ctx.destroyAnywhere(ctx.respondingTo().source());
                        }),
                on("legacy", TRIGGER).optional().canMissTiming().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from() == ZoneType.MONSTER_ZONE)
                        .condition(ctx -> room(ctx) && !shootingStars(ctx).isEmpty())
                        .resolve(ctx -> {
                            if (!room(ctx) || shootingStars(ctx).isEmpty()) return;
                            CardInstance c = shootingStars(ctx).getFirst();
                            ctx.specialSummonFromExtra(c, ctx.choosePosition(c));
                        }));

        // Dark Diviner — indestructible au combat ; égalise une cible plus forte ; détruit : 3 cartes du Deck adverse au Cimetière.
        add(r, 31919988L,
                rule("tough", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, Filters.self()),
                on("foresee", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.attackerUid() == ctx.source().uid
                                && stronger(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance t = stronger(ctx);
                            if (t != null) ctx.modifyStatsUntil(t, ctx.effectiveAtk(ctx.source()) - ctx.effectiveAtk(t), 0,
                                    EffectContext.Until.END_OF_BATTLE_PHASE);
                        }),
                on("mill", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.CardMoved m) || m.to() != ZoneType.GRAVEYARD || m.from() != ZoneType.MONSTER_ZONE) return false;
                            return ctx.destroyedByBattleThisTurn(ctx.source()).stream()
                                    .anyMatch(c -> c.uid == m.uid() && c.owner == ctx.opponent());
                        })
                        .resolve(ctx -> ctx.sendTopOfDeckToGraveyard(ctx.opponent(), 3)));

        // Familiar-Possessed - Dharc — voir EEN (mêmes Familiers).
        add(r, 21390858L,
                on("procedure", CONTINUOUS).handSpecialSummon((ctx, mats) -> mats.size() == 2 && mats.stream().allMatch(CardInstance::isFaceUp)
                        && (Filters.hasName(mats.get(0), "Dharc the Dark Charmer") && ctx.hasAttribute(mats.get(1), Attribute.DARK)
                        || Filters.hasName(mats.get(1), "Dharc the Dark Charmer") && ctx.hasAttribute(mats.get(0), Attribute.DARK))),
                rule("from_deck", RestrictionKind.PROCEDURE_ALSO_FROM_DECK, (ctx, c) -> false),
                rule("pierce", RestrictionKind.PIERCING, (ctx, c) -> c == ctx.source() && ctx.summonedByOwnProcedure(c)),
                on("search", TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && ctx.summonedByOwnProcedure(ctx.source()))
                        .condition(ctx -> !lightCasters(ctx).isEmpty())
                        .resolve(ctx -> {
                            if (lightCasters(ctx).isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.add_to_hand", lightCasters(ctx), 1, 1).getFirst();
                            ctx.reveal(c);
                            ctx.returnToHand(c);
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Lightpulsar Dragon
        add(r, 99365553L,
                on("procedure", CONTINUOUS).banishingEachProcedure((ctx, c) -> monster(ctx, c, Attribute.LIGHT),
                        (ctx, c) -> monster(ctx, c, Attribute.DARK)),
                // shortcut: effet activé (et non procédure sans chaîne) ; à changer si une procédure « depuis le Cimetière » avec envoi existe
                on("grave_rise", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                        .cost(Cost.sending(Cost.chooseSet("ygocraft.select.send", ctx -> hand(ctx).stream()
                                        .filter(c -> monster(ctx, c, Attribute.LIGHT) || monster(ctx, c, Attribute.DARK)).toList(), 2,
                                ctx -> hand(ctx).stream().anyMatch(a -> monster(ctx, a, Attribute.LIGHT)
                                        && hand(ctx).stream().anyMatch(b -> b != a && monster(ctx, b, Attribute.DARK))),
                                (ctx, s) -> s.stream().anyMatch(a -> monster(ctx, a, Attribute.LIGHT)
                                        && s.stream().anyMatch(b -> b != a && monster(ctx, b, Attribute.DARK))),
                                (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard))))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.GRAVEYARD && room(ctx))
                                ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                        }),
                on("echo", TRIGGER).optional().specialSummons()
                        .when(OrcsScriptsH::sentFromFieldToGrave)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && monster(ctx, c, Attribute.DARK) && ctx.race(c) == MonsterRace.DRAGON && ctx.level(c) >= 5
                                && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && room(ctx)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }));

        // Driven Daredevil — attaqué par plus fort : pas détruit, puis détruit l'attaquant après le calcul.
        add(r, 93353691L,
                rule("tough", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (ctx, c) -> c == ctx.source() && ctx.attackTarget() == c
                        && ctx.attacker() != null && ctx.effectiveAtk(ctx.attacker()) > ctx.effectiveAtk(c)),
                on("mark", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.AttackDeclared a)
                        ctx.setCardCounter(ctx.source(), "daredevil", a.targetUid() == ctx.source().uid ? a.attackerUid() + 1 : 0);
                }),
                on("crash", TRIGGER).allowedInDamageStep().threatensMonsters()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.AFTER_CALCULATION
                                && bully(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance foe = bully(ctx);
                            ctx.setCardCounter(ctx.source(), "daredevil", 0);
                            if (foe != null) ctx.destroy(foe);
                        }));

        // Great Poseidon Beetle — la cible en Attaque survit : ré-attaque la même, 2 fois par tour.
        add(r, 75292259L,
                on("mark", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.AttackDeclared a) || a.attackerUid() != ctx.source().uid) return;
                    CardInstance t = ctx.state().card(a.targetUid());
                    ctx.setCardCounter(ctx.source(), "beetle", t != null && t.controller() != ctx.controller() && monsterUp(t)
                            && t.position().isAttack() ? t.uid + 1 : 0);
                }),
                on("charge", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.END
                                && beetleTarget(ctx) != null && !ctx.usedThisTurn("beetle2"))
                        .resolve(ctx -> {
                            CardInstance t = beetleTarget(ctx);
                            if (t == null) return;
                            ctx.markUsedThisTurn(ctx.usedThisTurn("beetle1") ? "beetle2" : "beetle1");
                            ctx.attackAgainOnly(ctx.source(), t);
                        }));

        // Full-Force Strike
        add(r, 81000306L, on("activate", CARD_ACTIVATION).allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !monsterUp(t)) return;
                    int uid = t.uid, life = t.incarnation();
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (c2, c) -> c.uid == uid && c.incarnation() == life);
                    ctx.watchEvents(ctx.state().turnNumber(), (w, e) -> {
                        CardInstance m = w.state().card(uid);
                        if (m == null || m.incarnation() != life) return true;
                        if (e instanceof DuelEvent.AttackDeclared a && a.attackerUid() == uid) {
                            w.preventBattleDamage(0);
                            w.preventBattleDamage(1);
                            int foe = a.targetUid();
                            if (foe >= 0) w.afterThisDamageCalculation(after -> {
                                CardInstance d = after.state().card(foe);
                                if (d != null && d.zone() == ZoneType.MONSTER_ZONE && d.controller() != m.controller()) after.destroy(d);
                            });
                        }
                        return false;
                    });
                }));

        // Xyz Reflect
        add(r, 2371506L, on("activate", CARD_ACTIVATION).allowedInDamageStep().inflictsDamage(DamageThreat.OPPONENT)
                .threatensMonsters(MonsterThreat.NEGATED_MONSTER).destroysSpellTraps(ctx -> true)
                .condition(ctx -> ctx.respondingTo() != null && ctx.respondingTo().targetUids().stream().anyMatch(u -> {
                    CardInstance c = ctx.state().card(u);
                    return c != null && monsterUp(c) && c.data.monster().frame() == MonsterFrame.XYZ;
                }))
                .resolve(ctx -> {
                    var link = ctx.respondingTo();
                    if (!ctx.negateActivationOnly(link)) return;
                    ctx.destroyAnywhere(link.source());
                    ctx.inflictDamage(ctx.opponent(), 800);
                }));

        // Darklon
        add(r, 76202610L, on("shadow", TRIGGER).optional()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                        && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE))
                .resolve(ctx -> ctx.state().player(ctx.controller()).monsters().stream().filter(CardInstance::isFaceUp).forEach(c -> {
                    if (ctx.level(c) > 0) ctx.changeLevelThisTurn(c, 1);
                    ctx.changeAttribute(c, Attribute.DARK, true);
                })));

        // Sweet Corn
        add(r, 74983881L, on("pop", IGNITION).oncePerTurn().specialSummons().ignitionDuring(Phase.MAIN2)
                .condition(ctx -> monsterUp(ctx.source()) && ctx.state().phase() == Phase.MAIN2 && room(ctx))
                .cost(Cost.payLp(500))
                .resolve(ctx -> ctx.specialSummonToken(MAIZE_TOKEN, ctx.controller(), ctx.choosePosition(
                        ctx.source()))));

        // Splash Capture
        add(r, 39765115L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.Summoned s
                        && s.type() == SummonType.XYZ && s.player() == ctx.opponent()))
                .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.opponent()
                        && c.data.monster().frame() == MonsterFrame.XYZ && ctx.recentEvents().stream()
                        .anyMatch(e -> e instanceof DuelEvent.Summoned s && s.type() == SummonType.XYZ && s.uid() == c.uid)))
                .cost(Cost.choose("ygocraft.select.banish", ctx -> ctx.banishableGraveyardMonsters(
                        (c2, c) -> c2.race(c) == MonsterRace.FISH), 2, (ctx, chosen) -> chosen.forEach(ctx::banish)))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.takeControl(ctx.target(0), null); }));

        // Meteor Black Dragon : Fusion sans effet (rien à scripter).
    }

    private static List<CardInstance> smallMachines(EffectContext ctx) {
        return hand(ctx).stream().filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.MACHINE && ctx.levelAtMost(c, 5)
                && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> sabers(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> c.data.isMonster() && ctx.level(c) == 4
                && ctx.hasAttribute(c, Attribute.EARTH) && (ctx.race(c) == MonsterRace.WARRIOR || ctx.race(c) == MonsterRace.BEAST_WARRIOR)
                && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)).toList();
    }

    private static List<CardInstance> lightCasters(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> c.data.isMonster() && ctx.hasAttribute(c, Attribute.LIGHT)
                && ctx.race(c) == MonsterRace.SPELLCASTER && (ctx.level(c) == 3 || ctx.level(c) == 4)).toList();
    }

    private static List<CardInstance> shootingStars(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).extraDeck().stream().filter(c -> Filters.hasName(c, "Shooting Star Dragon")).toList();
    }

    /** Adversaire de combat de Souza, pendant le tour où il a gagné l'effet. */
    private static CardInstance duellist(EffectContext ctx) {
        CardInstance self = ctx.source(), a = ctx.attacker(), t = ctx.attackTarget();
        if (!monsterUp(self) || ctx.cardCounter(self, "souza") != ctx.state().turnNumber() || a == null || t == null) return null;
        CardInstance foe = a == self ? t : t == self ? a : null;
        return foe != null && foe.controller() != self.controller() && foe.zone() == ZoneType.MONSTER_ZONE ? foe : null;
    }

    /** Attaquant plus fort mémorisé par Driven Daredevil. */
    private static CardInstance bully(EffectContext ctx) {
        int uid = ctx.cardCounter(ctx.source(), "daredevil") - 1;
        CardInstance foe = uid < 0 ? null : ctx.state().card(uid);
        return monsterUp(ctx.source()) && foe != null && foe.zone() == ZoneType.MONSTER_ZONE
                && ctx.effectiveAtk(foe) > ctx.effectiveAtk(ctx.source()) ? foe : null;
    }

    private static CardInstance stronger(EffectContext ctx) {
        CardInstance t = ctx.attackTarget();
        return monsterUp(ctx.source()) && t != null && monsterUp(t) && ctx.effectiveAtk(t) > ctx.effectiveAtk(ctx.source()) ? t : null;
    }

    private static CardInstance beetleTarget(EffectContext ctx) {
        int uid = ctx.cardCounter(ctx.source(), "beetle") - 1;
        CardInstance t = uid < 0 ? null : ctx.state().card(uid);
        return monsterUp(ctx.source()) && t != null && monsterUp(t) && t.controller() != ctx.controller() ? t : null;
    }
}
