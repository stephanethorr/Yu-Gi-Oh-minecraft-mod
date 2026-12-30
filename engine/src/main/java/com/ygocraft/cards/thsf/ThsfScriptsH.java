package com.ygocraft.cards.thsf;

import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.*;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.engine.effect.EffectType.*;

/** The Secret Forces, lot H (avec les produits spéciaux : PGL2, YZ06, YF07). */
final class ThsfScriptsH {
    private ThsfScriptsH() {}

    static void register(CardScriptRegistry r) {
        // Number 52: Diamond Crab King
        add(r, 7194917L,
                on("unique", CONTINUOUS).restriction(RestrictionKind.UNIQUE_FACE_UP, Filters.self()),
                on("claws", IGNITION).oncePerTurn().cost(Cost.detach(1))
                        .condition(ctx -> up(ctx.source()))
                        .resolve(ctx -> {
                            if (!up(ctx.source())) return;
                            ctx.setFinalDefThisTurn(ctx.source(), 0);
                            ctx.setFinalAtkThisTurn(ctx.source(), 3000);
                        }),
                on("rest", CONTINUOUS).onEvent((ctx, e) -> {
                    CardInstance me = ctx.source();
                    if (!up(me) || !(e instanceof DuelEvent.PhaseChanged p) || p.phase() != Phase.BATTLE) return;
                    if (p.step() == BattleStep.END) {
                        if (me.attacksThisTurn() > 0 && me.position() == BattlePosition.FACE_UP_ATTACK)
                            ctx.changePosition(me, BattlePosition.FACE_UP_DEFENSE);
                    } else if (p.timing() == DamageStepTiming.END && ctx.attackTarget() == me && me.overlayUnits().isEmpty()
                            && me.position().isDefense()) ctx.changePosition(me, BattlePosition.FACE_UP_ATTACK);
                }));

        // Black Rose Moonlight Dragon — bounce d'un monstre Invoqué Spécialement de l'adversaire.
        add(r, 33698022L, on("moonlight", TRIGGER).hardOncePerTurn().allowedInDamageStep()
                .when((ctx, e) -> {
                    if (!(e instanceof DuelEvent.Summoned s) || !up(ctx.source())) return false;
                    if (s.type() == com.ygocraft.engine.summon.SummonType.NORMAL || s.type() == com.ygocraft.engine.summon.SummonType.TRIBUTE
                            || s.type() == com.ygocraft.engine.summon.SummonType.FLIP) return false;
                    if (s.uid() == ctx.source().uid) return true;
                    CardInstance m = ctx.state().card(s.uid());
                    return m != null && m.zone() == ZoneType.MONSTER_ZONE && m.isFaceUp() && m.controller() == ctx.opponent()
                            && !ctx.levelAtMost(m, 4) && ctx.level(m) >= 5;
                })
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()
                        && ctx.wasSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t)) ctx.returnToHand(t);
                }));

        // Rose Lover — bannie du Cimetière : 1 Plante de la main, insensible aux Pièges adverses ce tour.
        add(r, 89252157L, on("grave_bloom", IGNITION).hardOncePerTurn().specialSummons()
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanish() && ctx.canBanishFromGraveyard()
                        && room(ctx) && !plants(ctx, me(ctx).hand()).isEmpty())
                .cost(Cost.banishing(Cost.of(ctx -> true, ctx -> ctx.banish(ctx.source()))))
                .resolve(ctx -> {
                    List<CardInstance> found = plants(ctx, me(ctx).hand());
                    if (!room(ctx) || found.isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    if (ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c))) {
                        int life = c.incarnation();
                        ctx.restrictThisTurn(RestrictionKind.UNAFFECTED_BY_OPPONENT_TRAPS, (c2, m) -> m == c && m.incarnation() == life);
                    }
                }));

        // Rose Paladin
        add(r, 96385345L,
                on("thorns", TRIGGER).optional().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && up(ctx.source())
                                && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == d.uid()
                                        && c.zone() == ZoneType.GRAVEYARD && c.owner != ctx.controller()))
                        .condition(ctx -> !plants(ctx, handOrDeck(ctx)).isEmpty() && ctx.canBeTributed(ctx.source()))
                        .cost(Cost.of(ctx -> ctx.canBeTributed(ctx.source()), ctx -> ctx.tribute(ctx.source())))
                        .resolve(ctx -> {
                            List<CardInstance> found = plants(ctx, handOrDeck(ctx));
                            if (!room(ctx) || found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            boolean deck = c.zone() == ZoneType.DECK;
                            ctx.specialSummon(c, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                            if (deck) ctx.shuffleDeck(ctx.controller());
                        }),
                on("search", IGNITION).hardOncePerTurn()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && ctx.canReachGraveyard(ctx.source()) && !bigPlants(ctx).isEmpty())
                        .cost(Cost.sending(Cost.of(ctx -> true, ctx -> ctx.sendToGraveyard(ctx.source()))))
                        .resolve(ctx -> {
                            List<CardInstance> found = bigPlants(ctx);
                            if (found.isEmpty()) return;
                            ctx.returnToHand(ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Ghost Charon, the Underworld Boatman
        add(r, 23379054L, on("ferry", IGNITION).hardOncePerTurn().specialSummons()
                .condition(ctx -> up(ctx.source()) && ctx.canBanish() && ctx.canBanishFromGraveyard()
                        && me(ctx).monsters().size() == 1 && !ctx.state().player(ctx.opponent()).monsters().isEmpty()
                        && ctx.specialSummonsThisTurn(ctx.controller()).stream().allMatch(d -> d.monster().race() == MonsterRace.DRAGON))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                        && c.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.FUSION
                        && !ferried(ctx, ctx.level(c) + ctx.level(ctx.source())).isEmpty()))
                .cost(Cost.of(ctx -> true, ctx -> ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING,
                        (c2, m) -> c2.race(m) != MonsterRace.DRAGON)))
                .resolve(ctx -> {
                    CardInstance self = ctx.source(), t = ctx.target(0);
                    if (!up(self) || !ctx.isStillValidTarget(t)) return;
                    int lv = ctx.level(self) + ctx.level(t);
                    int selfUid = self.uid, targetUid = t.uid;
                    ctx.banish(self);
                    ctx.banish(t);
                    if (ctx.state().card(selfUid).zone() != ZoneType.BANISHED || ctx.state().card(targetUid).zone() != ZoneType.BANISHED) return;
                    List<CardInstance> found = ferried(ctx, lv);
                    if (found.isEmpty()) return;
                    CardInstance s = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    ctx.specialSummonFromExtra(s, ctx.choosePosition(s));
                }));

        // Blackwing - Kris the Crack of Dawn
        add(r, 81105204L,
                on("procedure", CONTINUOUS).handSpecialSummon(ctx -> !ctx.usedOncePerDuel("procedure:81105204:" + ctx.state().turnNumber())
                        && me(ctx).monsters().stream().anyMatch(m -> m.isFaceUp() && blackwing(m)
                                && !Filters.hasName(m, "Blackwing - Kris the Crack of Dawn"))),
                on("once", CONTINUOUS).restriction(RestrictionKind.PROCEDURE_ONCE_PER_TURN, Filters.self()),
                on("shield", CONTINUOUS).restriction(RestrictionKind.ONCE_PER_TURN_SPELL_TRAP_INDESTRUCTIBLE, Filters.self()));

        // Blackwing - Pinaki the Waxing Moon
        add(r, 55610595L,
                on("track", CONTINUOUS).onEvent(EffectParts.EventListener.alsoJustSentToGraveyard((ctx, e) -> {
                    if (e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                            && m.to() == ZoneType.GRAVEYARD && ctx.source().zone() == ZoneType.GRAVEYARD)
                        ctx.setCardCounter(ctx.source(), "pinaki", ctx.state().turnNumber());
                })),
                on("wane", TRIGGER).optional().hardOncePerTurn()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.cardCounter(ctx.source(), "pinaki") == ctx.state().turnNumber())
                        .condition(ctx -> !wings(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = wings(ctx);
                            if (found.isEmpty()) return;
                            ctx.returnToHand(ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Tristan, Knight of the Underworld
        add(r, 96163807L,
                on("recall", TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && (s.type() == com.ygocraft.engine.summon.SummonType.NORMAL || s.type() == com.ygocraft.engine.summon.SummonType.TRIBUTE))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && ctx.race(c) == MonsterRace.ZOMBIE && !c.data.monster().isLink()
                                && c.data.monster().def() == 0))
                        .resolve(ctx -> {
                            if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0));
                        }),
                on("pack", CONTINUOUS).scalingAura((ctx, c) -> c == ctx.source(), ctx -> me(ctx).monsters().stream()
                        .anyMatch(m -> m != ctx.source() && m.isFaceUp() && ctx.race(m) == MonsterRace.ZOMBIE) ? 300 : 0, ctx -> 0));

        // Isolde, Belle of the Underworld
        add(r, 22657402L,
                on("procedure", CONTINUOUS).handSpecialSummon(ctx -> ctx.state().allCards().stream()
                        .anyMatch(c -> c.zone().isOnField() && c.isFaceUp() && c.controller() == ctx.controller()
                                && Filters.hasName(c, "Tristan, Knight of the Underworld"))),
                on("only", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, Filters.self()),
                on("serenade", IGNITION).hardOncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .target(Targeting.upTo(2, (ctx, c) -> up(c) && c.controller() == ctx.controller()
                                && ctx.race(c) == MonsterRace.ZOMBIE && ctx.level(c) > 0))
                        .cost(Cost.declaringEncoded("ygocraft.select.level_declare",
                                ctx -> declarable(ctx).stream().map(l -> "ygocraft.option.level_" + l).toList(),
                                (ctx, index) -> declarable(ctx).get(index)))
                        .resolve(ctx -> {
                            int level = ctx.costValue();
                            for (CardInstance t : ctx.targets())
                                if (ctx.isStillValidTarget(t) && up(t)) ctx.setLevelThisTurn(t, level);
                            ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING,
                                    (c2, m) -> c2.race(m) != MonsterRace.ZOMBIE);
                        }));

        // Blackwing Tamer - Obsidian Hawk Joe
        add(r, 81983656L,
                on("call", IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && room(ctx))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && ctx.race(c) == MonsterRace.WINGED_BEAST && ctx.level(c) >= 5 && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && room(ctx) && ctx.canBeSpecialSummoned(t))
                                ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }),
                on("shift#effect", QUICK).hardOncePerTurn().allowedInDamageStep()
                        .condition(ctx -> up(ctx.source()) && targetsMeOnly(ctx))
                        .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && up(c) && c.controller() == ctx.controller()
                                && blackwing(c) && ctx.respondingTo() != null && ctx.isAppropriateTarget(ctx.respondingTo(), c)))
                        .resolve(ctx -> {
                            var link = ctx.respondingTo();
                            if (link != null && ctx.isStillValidTarget(ctx.target(0))) ctx.retarget(link, ctx.target(0));
                        }),
                on("shift#attack", TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> up(ctx.source()) && attackedNow(ctx, e))
                        .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && up(c) && c.controller() == ctx.controller()
                                && blackwing(c) && ctx.canRetargetAttack(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && up(t) && ctx.attacker() != null) ctx.retargetAttack(t);
                        }));

        // Blackwing - Nothung the Starlight
        add(r, 95040215L,
                on("starfall", TRIGGER).hardOncePerTurn().allowedInDamageStep().inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && s.type() != com.ygocraft.engine.summon.SummonType.NORMAL
                                && s.type() != com.ygocraft.engine.summon.SummonType.TRIBUTE
                                && s.type() != com.ygocraft.engine.summon.SummonType.FLIP)
                        .resolve(ctx -> {
                            int before = ctx.state().player(ctx.opponent()).lifePoints();
                            ctx.inflictDamage(ctx.opponent(), 800);
                            if (ctx.state().player(ctx.opponent()).lifePoints() >= before) return;
                            List<CardInstance> found = ctx.state().player(ctx.opponent()).monsters().stream().filter(CardInstance::isFaceUp).toList();
                            if (found.isEmpty()) return;
                            CardInstance t = ctx.select("ygocraft.select.lose_atk_def", found, 1, 1).getFirst();
                            ctx.then();
                            ctx.modifyStats(t, -800, -800);
                        }),
                on("flock", CONTINUOUS).restriction(RestrictionKind.EXTRA_NORMAL_SUMMON, (ctx, c) -> blackwing(c)));

        // Number 95: Galaxy-Eyes Dark Matter Dragon
        add(r, 58820923L,
                on("no_xyz", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_XYZ_MATERIAL, Filters.self()),
                on("annihilate", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && s.type() == com.ygocraft.engine.summon.SummonType.XYZ)
                        .condition(ctx -> differentDragons(ctx) >= 3 && ctx.state().player(ctx.opponent()).deck().size() > 2)
                        .cost(Cost.sending(Cost.of(ctx -> differentDragons(ctx) >= 3, ctx -> {
                            List<CardInstance> picked = new ArrayList<>();
                            for (int i = 0; i < 3; i++) {
                                List<CardInstance> left = dragons(ctx).stream()
                                        .filter(c -> picked.stream().noneMatch(p -> p.data.name().equals(c.data.name()))).toList();
                                picked.add(ctx.select("ygocraft.select.send_to_graveyard", left, 1, 1).getFirst());
                            }
                            picked.forEach(ctx::sendToGraveyard);
                            ctx.shuffleDeck(ctx.controller());
                        })))
                        .resolve(ctx -> {
                            List<CardInstance> found = ctx.state().player(ctx.opponent()).deck().stream().filter(c -> c.data.isMonster()).toList();
                            if (found.size() < 3 || !ctx.canBanish()) return;
                            for (CardInstance c : ctx.select(ctx.opponent(), "ygocraft.select.banish_from_deck", found, 3, 3)) ctx.banish(c);
                            ctx.shuffleDeck(ctx.opponent());
                        }),
                on("barrage", IGNITION)
                        .condition(ctx -> up(ctx.source()) && ctx.canStillEnterBattlePhase())
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            CardInstance me = ctx.source();
                            if (!up(me)) return;
                            int life = me.incarnation();
                            ctx.allowAttacks(me, 2);
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK_DIRECTLY,
                                    (c2, c) -> c == me && c.incarnation() == life && c.attacksThisTurn() > 0);
                        }));

        // Number 14: Greedy Sarameya
        add(r, 21313376L,
                on("greed", CONTINUOUS).restriction(RestrictionKind.REFLECTS_OPPONENT_EFFECT_DAMAGE, Filters.self()),
                on("devour", TRIGGER).optional().allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && up(ctx.source())
                                && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == d.uid()
                                        && c.zone() == ZoneType.GRAVEYARD && c.owner != ctx.controller()))
                        .cost(Cost.of(ctx -> ctx.source().overlayUnits().size() > 0, ctx -> {
                            ctx.setCostValue(Math.max(0, ctx.destroyedByBattleThisTurn(ctx.source()).stream()
                                    .filter(c -> c.zone() == ZoneType.GRAVEYARD).mapToInt(ctx::originalAtk).max().orElse(0)));
                            List<CardInstance> units = ctx.source().overlayUnits();
                            ctx.detachMaterial(units.size() == 1 ? units.getFirst()
                                    : ctx.select("ygocraft.select.detach", units, 1, 1).getFirst());
                        }))
                        .resolve(ctx -> ctx.destroyAll(ctx.state().monstersOnField().stream()
                                .filter(c -> c.isFaceUp() && ctx.effectiveAtk(c) <= ctx.costValue()).toList())));

        // Number 21: Frozen Lady Justice
        add(r, 57707471L,
                on("frost", CONTINUOUS).scalingAura((ctx, c) -> c == ctx.source(),
                        ctx -> 1000 * ctx.source().overlayUnits().size(), ctx -> 0),
                on("justice", IGNITION).oncePerTurn().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .condition(ctx -> up(ctx.source()) && !defenders(ctx).isEmpty())
                        .cost(Cost.detach(1))
                        .resolve(ctx -> ctx.destroyAll(defenders(ctx))));
    }

    private static List<CardInstance> defenders(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).monsters().stream().filter(c -> c.position().isDefense()).toList();
    }

    private static List<CardInstance> dragons(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.DRAGON && ctx.canReachGraveyard(c)).toList();
    }

    private static long differentDragons(EffectContext ctx) {
        return dragons(ctx).stream().map(c -> c.data.name()).distinct().count();
    }

    private static boolean targetsMeOnly(EffectContext ctx) {
        var link = ctx.respondingTo();
        return link != null && link.controller() == ctx.opponent() && link.targetUids().size() == 1
                && link.targetUids().getFirst() == ctx.source().uid;
    }

    private static boolean attackedNow(EffectContext ctx, DuelEvent e) {
        int attacker = e instanceof DuelEvent.AttackDeclared a && a.targetUid() == ctx.source().uid ? a.attackerUid()
                : e instanceof DuelEvent.AttackRedirected x && x.targetUid() == ctx.source().uid ? x.attackerUid() : -1;
        if (attacker < 0) return false;
        CardInstance a = ctx.state().card(attacker);
        return a != null && a.controller() == ctx.opponent();
    }

    /** Niveaux 5 à 8 qu'aucune cible n'a déjà (Duel.AnnounceLevel(tp,5,8,lv1,lv2)). */
    private static List<Integer> declarable(EffectContext ctx) {
        List<Integer> out = new ArrayList<>();
        for (int l = 5; l <= 8; l++) {
            int level = l;
            if (ctx.targets().stream().noneMatch(t -> ctx.level(t) == level)) out.add(l);
        }
        return out;
    }

    private static List<CardInstance> ferried(EffectContext ctx, int level) {
        return me(ctx).extraDeck().stream().filter(c -> c.data.isMonster()
                && c.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.SYNCHRO && ctx.race(c) == MonsterRace.DRAGON
                && ctx.level(c) == level && ctx.canBeSpecialSummonedFromExtra(c)).toList();
    }

    private static boolean blackwing(CardInstance c) { return Filters.isArchetype(c, "Blackwing"); }

    private static List<CardInstance> wings(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && blackwing(c)
                && !Filters.hasName(c, "Blackwing - Pinaki the Waxing Moon")).toList();
    }

    private static List<CardInstance> handOrDeck(EffectContext ctx) {
        return java.util.stream.Stream.concat(me(ctx).hand().stream(), me(ctx).deck().stream()).toList();
    }

    private static List<CardInstance> plants(EffectContext ctx, List<CardInstance> from) {
        return from.stream().filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.PLANT && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> bigPlants(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.PLANT
                && !ctx.levelAtMost(c, 6) && ctx.level(c) >= 7).toList();
    }

    private static com.ygocraft.engine.state.PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean room(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(SimpleScript.of(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toArray(EffectDefinition[]::new)));
    }
}
