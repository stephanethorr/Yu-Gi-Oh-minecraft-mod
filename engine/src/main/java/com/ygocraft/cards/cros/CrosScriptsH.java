package com.ygocraft.cards.cros;

import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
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
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

import static com.ygocraft.engine.effect.EffectType.*;

/** Crossed Souls, lot H. */
final class CrosScriptsH {
    private CrosScriptsH() {}

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static boolean up(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static List<CardInstance> mine(EffectContext ctx) { return ctx.state().player(ctx.controller()).monsters(); }

    private static List<CardInstance> deck(EffectContext ctx) { return ctx.state().player(ctx.controller()).deck(); }

    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }

    private static boolean madolche(CardInstance c) { return Filters.isArchetype(c, "Madolche"); }

    private static List<CardInstance> madolchesInDeck(EffectContext ctx) {
        return deck(ctx).stream().filter(c -> c.data.isMonster() && madolche(c) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static boolean deskbot(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Deskbot"); }

    private static List<CardInstance> deskbotPool(EffectContext ctx) {
        var p = ctx.state().player(ctx.controller());
        return java.util.stream.Stream.concat(p.hand().stream(), p.graveyard().stream())
                .filter(c -> deskbot(c) && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)).toList();
    }

    private static boolean twoLevels(EffectContext ctx) {
        return deskbotPool(ctx).stream().map(ctx::level).distinct().count() >= 2;
    }

    /** Ce monstre combat un monstre adverse (calcul des dommages en cours). */
    private static boolean battlingOpponent(EffectContext ctx) {
        CardInstance a = ctx.attacker(), t = ctx.attackTarget();
        return a != null && t != null && (a == ctx.source() || t == ctx.source()) && a.controller() != t.controller();
    }

    private static int battleKey(EffectContext ctx) {
        CardInstance a = ctx.attacker();
        return a == null ? -1 : ctx.state().turnNumber() * 10_000 + a.uid * 10 + a.attacksThisTurn();
    }

    private static boolean wingedBeast(EffectContext ctx, CardInstance c) { return monsterUp(c) && ctx.race(c) == MonsterRace.WINGED_BEAST; }

    private static List<CardInstance> harpistSearch(EffectContext ctx) {
        return deck(ctx).stream().filter(c -> c.data.isMonster() && c.data.monster().race() == MonsterRace.WINGED_BEAST
                && c.data.monster().level() == 4 && c.data.monster().atk() <= 1500 && c.data.monster().atk() >= 0).toList();
    }

    /** Monstre qui a activé le maillon auquel on répond, ailleurs que Magie/Piège. */
    private static boolean monsterEffect(EffectContext ctx, com.ygocraft.engine.chain.ChainLink l) {
        return l != null && l.source().data.isMonster() && l.effect().type() != CARD_ACTIVATION;
    }

    private static void clearWingResolve(EffectContext ctx) {
        var link = ctx.respondingTo();
        if (link == null || !ctx.negateActivationOnly(link)) return;
        CardInstance by = link.source();
        if (ctx.sourceStillThere(link) == null || !(by.zone().isOnField() || by.zone() == ZoneType.HAND)) return;
        int atk = by.data.isMonster() ? Math.max(0, ctx.originalAtk(by)) : 0;
        if (ctx.destroy(by) && monsterUp(ctx.source()) && atk > 0) ctx.modifyStatsUntil(ctx.source(), atk, 0, EffectContext.Until.END_OF_TURN);
    }

    private static List<CardInstance> risingDeck(EffectContext ctx, int level) {
        return deck(ctx).stream().filter(c -> c.data.isMonster() && c.data.monster().isPendulum() && c.data.monster().level() == level
                && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> risingFodder(EffectContext ctx) {
        return mine(ctx).stream().filter(c -> c.data.isMonster() && !c.isToken() && c.data.monster().hasLevel()
                && !risingDeck(ctx, c.data.monster().level()).isEmpty()
                && (ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 || c.sequence() < 5)).toList();
    }

    private static List<CardInstance> insects(EffectContext ctx) {
        return mine(ctx).stream().filter(c -> c.isFaceUp() && ctx.race(c) == MonsterRace.INSECT && c.data.monster().hasLevel()).toList();
    }

    /** Monstre détruit au combat par la source, encore sur la liste de ce tour (sinon null). */
    private static CardInstance killed(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.CardDestroyed d) || !d.byBattle() || d.uid() == ctx.source().uid) return null;
        return ctx.destroyedByBattleThisTurn(ctx.source()).stream().filter(c -> c.uid == d.uid()).findFirst().orElse(null);
    }

    static void register(CardScriptRegistry r) {
        // Madolche Puddingcess Chocolat-a-la-Mode (le Xyz sur un Rang 4 ou moins est lu par MaterialRules)
        add(r, 44311445L,
                on("refill", IGNITION).oncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && madolche(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.zone() == ZoneType.GRAVEYARD) ctx.shuffleIntoDeckOf(t, t.owner);
                        }),
                on("puddle", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.from() == ZoneType.GRAVEYARD && m.to() == ZoneType.DECK
                                && monsterUp(ctx.source()) && ctx.state().battleStep() != com.ygocraft.engine.phase.BattleStep.DAMAGE
                                && ctx.state().card(m.uid()) != null && ctx.state().card(m.uid()).owner == ctx.controller()
                                && madolche(ctx.state().card(m.uid()))
                                && ctx.source().overlayUnits().stream().anyMatch(u -> Filters.hasName(u, "Madolche Puddingcess")))
                        .condition(ctx -> monsterUp(ctx.source()) && room(ctx) && !madolchesInDeck(ctx).isEmpty())
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            List<CardInstance> found = madolchesInDeck(ctx);
                            if (!room(ctx) || found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            BattlePosition pos = ctx.chooseOption(ctx.controller(), "ygocraft.select.position",
                                    List.of("ygocraft.option.attack", "ygocraft.option.defense_set")) == 1
                                    ? BattlePosition.FACE_DOWN_DEFENSE : BattlePosition.FACE_UP_ATTACK;
                            if (ctx.specialSummon(c, ctx.controller(), pos) && pos == BattlePosition.FACE_DOWN_DEFENSE) ctx.reveal(c);
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Deskbot 004
        add(r, 22227683L,
                on("circuit", QUICK).allowedInDamageStep()
                        .condition(ctx -> monsterUp(ctx.source()) && ctx.state().damageTiming() == com.ygocraft.engine.phase.DamageStepTiming.BEFORE_CALCULATION
                                && battlingOpponent(ctx) && ctx.cardCounter(ctx.source(), "battle") != battleKey(ctx)
                                && deck(ctx).stream().anyMatch(c -> deskbot(c) && !Filters.hasName(c, "Deskbot 004") && ctx.canReachGraveyard(c)))
                        .cost(Cost.of(ctx -> ctx.cardCounter(ctx.source(), "battle") != battleKey(ctx),
                                ctx -> ctx.setCardCounter(ctx.source(), "battle", battleKey(ctx))))
                        .resolve(ctx -> {
                            ctx.preventBattleDamageThisTurn(ctx.opponent());
                            List<CardInstance> found = deck(ctx).stream()
                                    .filter(c -> deskbot(c) && !Filters.hasName(c, "Deskbot 004") && ctx.canReachGraveyard(c)).toList();
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.send_graveyard", found, 1, 1).getFirst();
                            ctx.sendToGraveyard(c);
                            ctx.shuffleDeck(ctx.controller());
                            if (c.zone() == ZoneType.GRAVEYARD && monsterUp(ctx.source()) && battlingOpponent(ctx)) {
                                int n = 500 * c.data.monster().level();
                                ctx.modifyStatsUntil(ctx.source(), n, n, EffectContext.Until.END_OF_DAMAGE_CALCULATION);
                            }
                        }),
                on("assembly", TRIGGER).optional().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> killed(ctx, e) != null)
                        .condition(ctx -> ctx.freeMonsterZoneCodes().stream().filter(z -> z / 5 == ctx.controller()).count() >= 2 && twoLevels(ctx))
                        .resolve(ctx -> {
                            if (ctx.freeMonsterZoneCodes().stream().filter(z -> z / 5 == ctx.controller()).count() < 2 || !twoLevels(ctx)) return;
                            CardInstance a = ctx.select("ygocraft.select.special_summon", deskbotPool(ctx).stream()
                                    .filter(c -> deskbotPool(ctx).stream().anyMatch(o -> ctx.level(o) != ctx.level(c))).toList(), 1, 1).getFirst();
                            CardInstance b = ctx.select("ygocraft.select.special_summon",
                                    deskbotPool(ctx).stream().filter(c -> ctx.level(c) != ctx.level(a)).toList(), 1, 1).getFirst();
                            ctx.specialSummon(a, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                            ctx.specialSummon(b, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                        }));

        // Harpie Harpist (le nom « Harpie Lady » est lu dans le texte : Filters.nameOf)
        add(r, 56585883L,
                on("chord", TRIGGER).optional().hardOncePerTurn()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE))
                        .target(Targeting.oneEach(
                                (ctx, c) -> c != ctx.source() && c.controller() == ctx.controller() && wingedBeast(ctx, c),
                                (ctx, c) -> c.controller() == ctx.opponent() && monsterUp(c)))
                        .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).toList().forEach(ctx::returnToHand)),
                on("grave_harp", TRIGGER).optional().hardOncePerTurn()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && p.timing() == null
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.sentToGraveyardThisTurn(ctx.source()))
                        .condition(ctx -> !harpistSearch(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = harpistSearch(ctx);
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
                            ctx.returnToHand(c);
                            ctx.reveal(c);
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Clear Wing Synchro Dragon
        add(r, 82044279L,
                on("wing_field", QUICK).oncePerTurn().allowedInDamageStep().threatensMonsters(EffectParts.MonsterThreat.NEGATED_MONSTER)
                        .condition(ctx -> {
                            var l = ctx.respondingTo();
                            return monsterUp(ctx.source()) && monsterEffect(ctx, l) && l.source() != ctx.source()
                                    && ctx.activationZone(l) == ZoneType.MONSTER_ZONE && ctx.level(l.source()) >= 5;
                        })
                        .resolve(CrosScriptsH::clearWingResolve),
                on("wing_target", QUICK).oncePerTurn().allowedInDamageStep().threatensMonsters(EffectParts.MonsterThreat.NEGATED_MONSTER)
                        .condition(ctx -> {
                            var l = ctx.respondingTo();
                            if (!monsterUp(ctx.source()) || !monsterEffect(ctx, l) || l.targetUids().size() != 1) return false;
                            CardInstance t = ctx.state().card(l.targetUids().getFirst());
                            return t != null && monsterUp(t) && ctx.level(t) >= 5;
                        })
                        .resolve(CrosScriptsH::clearWingResolve));

        // Sea Dragoons of Draconia (effet Pendule)
        add(r, 82114013L, on("pend_tide", TRIGGER).optional().hardOncePerTurn().specialSummons().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle()
                        && ctx.state().player(ctx.controller()).pendulumScales().contains(ctx.source()))
                .condition(ctx -> ctx.state().player(ctx.controller()).pendulumScales().contains(ctx.source()) && room(ctx)
                        && ctx.state().player(ctx.controller()).hand().stream().anyMatch(c -> c.isNormalMonster() && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    List<CardInstance> found = ctx.state().player(ctx.controller()).hand().stream()
                            .filter(c -> c.isNormalMonster() && ctx.canBeSpecialSummoned(c)).toList();
                    if (!room(ctx) || found.isEmpty() || !ctx.state().player(ctx.controller()).pendulumScales().contains(ctx.source())) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                }));

        // Ghost Ogre & Snow Rabbit (main et Terrain : clé commune avant le '#')
        add(r, 59438930L, ogre("ogre#hand").fromHand(), ogre("ogre#field"));

        // Monster Rebone
        add(r, 60621361L,
                on("activate", CARD_ACTIVATION).specialSummons()
                        .condition(ctx -> !ctx.specialSummonsThisTurn(ctx.opponent()).isEmpty() && room(ctx))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.opponent()
                                && c.data.isMonster() && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && ctx.source().zone().isOnField()
                                    && ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_DEFENSE)) {
                                ctx.setCardCounter(ctx.source(), "linked", t.uid + 1);
                                ctx.setCardCounter(t, "rebone", ctx.source().uid + 1);
                            }
                        }),
                // Comme Soul Resurrection : déclencheurs obligatoires (le Piège peut avoir quitté le Terrain pour n'importe où).
                on("left", TRIGGER).threatensMonsters(EffectParts.MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField() && !m.to().isOnField())
                        .resolve(ctx -> {
                            int uid = ctx.previousCardCounter(ctx.source(), "linked") - 1;
                            CardInstance t = uid < 0 ? null : ctx.state().card(uid);
                            if (t != null && t.zone() == ZoneType.MONSTER_ZONE && ctx.cardCounter(t, "rebone") == ctx.source().uid + 1) ctx.banish(t);
                        }),
                on("monster_left", TRIGGER)
                        .when((ctx, e) -> up(ctx.source()) && e instanceof DuelEvent.CardMoved m && m.from() == ZoneType.MONSTER_ZONE
                                && ctx.cardCounter(ctx.source(), "linked") == m.uid() + 1)
                        .resolve(ctx -> { if (ctx.source().zone().isOnField()) ctx.destroy(ctx.source()); }));

        // Pendulum Rising
        add(r, 74926274L, on("activate", CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                .condition(ctx -> !risingFodder(ctx).isEmpty())
                .cost(Cost.sending(Cost.choose("ygocraft.select.send_cost", CrosScriptsH::risingFodder, 1, (ctx, l) -> {
                    ctx.setCostValue(l.getFirst().data.monster().level());
                    ctx.sendToGraveyard(l.getFirst());
                })))
                .resolve(ctx -> {
                    List<CardInstance> found = risingDeck(ctx, ctx.costValue());
                    if (!room(ctx) || found.isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    if (ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c))) ctx.destroyAtEndPhaseOfTurn(c, ctx.state().turnNumber());
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Primitive Butterfly
        add(r, 98154550L,
                on("procedure", CONTINUOUS).handSpecialSummon(ctx -> mine(ctx).isEmpty()),
                on("flutter", IGNITION).oncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()) && !insects(ctx).isEmpty())
                        .resolve(ctx -> insects(ctx).forEach(c -> ctx.setCardCounter(c, com.ygocraft.engine.DuelEngine.LEVEL_FIXED_KEY, ctx.level(c) + 1))));

        // Half Unbreak
        add(r, 981540L, on("activate", CARD_ACTIVATION).allowedInDamageStep()
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    int uid = t.uid, life = t.incarnation();
                    CardFilter it = (x, c) -> c.uid == uid && c.incarnation() == life;
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, it);
                    ctx.restrictThisTurn(RestrictionKind.HALVE_OWN_BATTLE_DAMAGE_WITH, it);
                }));
    }

    private static EffectDefinition.Builder ogre(String key) {
        boolean hand = key.endsWith("#hand");
        return on(key, QUICK).hardOncePerTurn().allowedInDamageStep().threatensMonsters(EffectParts.MonsterThreat.ANY_MONSTER)
                .condition(ctx -> {
                    var l = ctx.respondingTo();
                    return l != null && l.source().zone().isOnField() && ctx.source().zone() == (hand ? ZoneType.HAND : ZoneType.MONSTER_ZONE)
                            && l.effect().type() != CARD_ACTIVATION && l.source() != ctx.source();
                })
                .cost(Cost.sending(Cost.of(ctx -> ctx.source().zone() == (hand ? ZoneType.HAND : ZoneType.MONSTER_ZONE),
                        ctx -> ctx.sendToGraveyard(ctx.source()))))
                .resolve(ctx -> {
                    var l = ctx.respondingTo();
                    if (l != null && ctx.sourceStillThere(l) != null && l.source().zone().isOnField()) ctx.destroy(l.source());
                });
    }
}
