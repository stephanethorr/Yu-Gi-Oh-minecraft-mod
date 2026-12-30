package com.ygocraft.cards.prio;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.StatAura;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** Primal Origin, lot D. */
final class PrioScriptsD {
    private PrioScriptsD() {}

    static final CardData BATTLE_EAGLE = CardData.monster(10389143L, "Battle Eagle Token",
            new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.WIND, MonsterRace.MACHINE, 6, 2000, 0), "");

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }
    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }
    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) {
        return on(key, EffectType.CONTINUOUS).restriction(kind, f);
    }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }
    private static boolean galaxy(CardInstance c) { return Filters.isArchetype(c, "Galaxy"); }
    private static boolean utopia(CardInstance c) { return Filters.isArchetype(c, "Utopia"); }
    private static boolean xyz(CardInstance c) { return c.data.isMonster() && c.data.monster().isXyz(); }
    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }
    private static int freeZones(EffectContext ctx) {
        return (int) java.util.stream.IntStream.range(0, 5).filter(i -> ctx.state().player(ctx.controller()).monsterZone(i) == null).count();
    }

    static void register(CardScriptRegistry r) {
        monsters(r);
        xyzMonsters(r);
        spellsAndTraps(r);
    }

    // ------------------------------------------------------------------ monstres

    private static void monsters(CardScriptRegistry r) {
        // Galaxy Mirror Sage
        add(r, 98263709L,
                on("seen", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.PositionChanged p && p.uid() == ctx.source().uid && p.from() != null && !p.from().isFaceUp()
                            && p.position().isFaceUp()) ctx.setCardCounter(ctx.source(), "flipped", 1);
                }),
                on("flip", EffectType.FLIP)
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.MONSTER_ZONE) ctx.setCardCounter(ctx.source(), "flipped", 1);
                            int n = (int) ctx.state().player(ctx.controller()).graveyard().stream()
                                    .filter(c -> c.data.isMonster() && galaxy(c)).count();
                            if (n > 0) ctx.gainLifePoints(ctx.controller(), 500 * n);
                        }),
                on("heir", EffectType.TRIGGER).optional().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.previousCardCounter(ctx.source(), "flipped") == 1)
                        .condition(ctx -> room(ctx) && !heirs(ctx).isEmpty())
                        .resolve(ctx -> {
                            var found = heirs(ctx);
                            if (!room(ctx) || found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            boolean fromDeck = c.zone() == ZoneType.DECK;
                            if (ctx.specialSummon(c, ctx.controller(), BattlePosition.FACE_DOWN_DEFENSE)) ctx.banishWhenItLeaves(c);
                            if (fromDeck) ctx.shuffleDeck(ctx.controller());
                        }));

        // Galaxy Tyranno
        add(r, 24658418L,
                on("ambush", EffectType.TRIGGER).optional().fromHand().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> {
                            int uid = e instanceof DuelEvent.AttackDeclared a ? a.targetUid()
                                    : e instanceof DuelEvent.AttackRedirected x ? x.targetUid() : -1;
                            CardInstance t = uid < 0 ? null : ctx.state().card(uid);
                            return t != null && ctx.source().zone() == ZoneType.HAND && up(t) && t.controller() == ctx.controller() && galaxy(t);
                        })
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && room(ctx)
                                && ctx.canBeSpecialSummoned(ctx.source(), BattlePosition.FACE_UP_DEFENSE))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.HAND && room(ctx)
                                    && ctx.specialSummon(ctx.source(), ctx.controller(), BattlePosition.FACE_UP_DEFENSE))
                                ctx.setCardCounter(ctx.source(), "own_summon", 1);
                        }),
                on("overlay", EffectType.TRIGGER).optional().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && ctx.cardCounter(ctx.source(), "own_summon") == 1)
                        .condition(ctx -> !overlayable(ctx).isEmpty())
                        .resolve(ctx -> {
                            var found = overlayable(ctx);
                            if (found.isEmpty()) return;
                            CardInstance x = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            List<List<CardInstance>> sets = galaxySets(ctx, x);
                            List<CardInstance> chosen = new ArrayList<>();
                            while (sets.stream().noneMatch(s -> s.size() == chosen.size())) {
                                var next = sets.stream().flatMap(List::stream).distinct().filter(c -> !chosen.contains(c)).toList();
                                CardInstance pick = ctx.select("ygocraft.select.xyz_material", next, 1, 1).getFirst();
                                chosen.add(pick);
                                sets = sets.stream().filter(s -> s.contains(pick)).toList();
                            }
                            ctx.xyzSummon(x, chosen, ctx.choosePosition(x));
                        }));

        // Galaxy Dragon
        add(r, 9024367L,
                rule("no_direct", RestrictionKind.CANNOT_ATTACK_DIRECTLY, Filters.self()),
                rule("dragons_only", RestrictionKind.ONLY_ATTACKS_MATCHING, (ctx, t) -> t.isFaceUp() && ctx.race(t) == MonsterRace.DRAGON),
                on("power", EffectType.CONTINUOUS).scalingAura(Filters.self(), ctx -> {
                    CardInstance o = opponentInBattle(ctx);
                    return o != null && ctx.state().damageTiming() != null
                            && o.isFaceUp() && ctx.race(o) == MonsterRace.DRAGON ? 1000 : 0;
                }, ctx -> 0),
                on("mark", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (!up(ctx.source()) || !(e instanceof DuelEvent.AttackDeclared || e instanceof DuelEvent.AttackRedirected
                            || e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.BEFORE_CALCULATION)) return;
                    CardInstance o = opponentInBattle(ctx);
                    if (o != null && o.isFaceUp() && ctx.race(o) == MonsterRace.DRAGON)
                        ctx.setCardCounter(ctx.source(), "mute" + o.uid, ctx.state().turnNumber());
                }),
                rule("mute", RestrictionKind.NEGATES_EFFECTS, (ctx, c) -> ctx.state().phase() == Phase.BATTLE
                        && ctx.cardCounter(ctx.source(), "mute" + c.uid) == ctx.state().turnNumber()));

        // ZW - Sleipnir Mail
        add(r, 2648201L,
                rule("unique", RestrictionKind.UNIQUE_FACE_UP, (ctx, c) -> false),
                sleipnirEquip("equip", ZoneType.MONSTER_ZONE),
                sleipnirEquip("equip_hand", ZoneType.HAND).fromHand(),
                on("comeback", EffectType.TRIGGER).optional().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from() == ZoneType.SPELL_TRAP_ZONE
                                    && m.to() == ZoneType.GRAVEYARD)) return false;
                            CardInstance host = ctx.state().card(ctx.equipHolderWhenItLeftTheField(ctx.source()));
                            return host != null && ctx.controllerWhenItLeftTheField(ctx.source()) == ctx.controller()
                                    && (ctx.destroyedOnFieldByOpponentThisTurn(host)
                                    || ctx.wasDestroyedByBattleThisTurn(host));
                        })
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && utopia(c) && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (room(ctx) && ctx.isStillValidTarget(t)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }));

        // Gazer Shark
        add(r, 23536866L,
                on("grave_rise", EffectType.IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && freeZones(ctx) >= 2)
                        .cost(Cost.of(ctx -> ctx.canBanishFromGraveyard(), ctx -> ctx.banish(ctx.source())))
                        .target(new Targeting(2, 2, (ctx, c) -> shark(ctx, c)).withSetRule((ctx, s) -> s.size() == 2
                                && ctx.state().player(ctx.controller()).extraDeck().stream().anyMatch(x -> waterXyzFor(ctx, x, s))))
                        .resolve(ctx -> {
                            List<CardInstance> two = ctx.targets();
                            if (two.stream().anyMatch(c -> !ctx.isStillValidTarget(c)) || freeZones(ctx) < 2) return;
                            List<BattlePosition> positions = two.stream().map(ctx::choosePosition).toList();
                            for (int i = 0; i < 2; i++) {
                                ctx.specialSummon(two.get(i), ctx.controller(), positions.get(i));
                                ctx.negateEffects(two.get(i));
                            }
                            int a = two.get(0).uid, b = two.get(1).uid;
                            ctx.andThen(next -> {
                                List<CardInstance> mats = java.util.stream.Stream.of(a, b).map(u -> next.state().card(u)).toList();
                                if (mats.stream().anyMatch(c -> !up(c))) return;
                                var found = next.state().player(next.controller()).extraDeck().stream()
                                        .filter(x -> x.data.isMonster() && x.data.monster().isXyz()
                                                && x.data.monster().attribute() == Attribute.WATER && next.xyzSummonable(x, mats)).toList();
                                if (found.isEmpty()) return;
                                CardInstance x = next.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                                next.xyzSummon(x, mats, next.choosePosition(x));
                            });
                        }));

        // Lucent, Netherlord of Dark World
        add(r, 34968834L,
                on("return", EffectType.TRIGGER).specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.SentByEffect s && s.uid() == ctx.source().uid && s.from() == ZoneType.HAND
                                && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .resolve(ctx -> {
                            CardInstance me = ctx.source();
                            boolean byOpponent = ctx.triggerEvents().stream().anyMatch(e -> e instanceof DuelEvent.SentByEffect s
                                    && s.uid() == me.uid && s.byPlayer() == ctx.opponent() && me.owner == ctx.controller());
                            if (me.zone() != ZoneType.GRAVEYARD || !room(ctx) || !ctx.canBeSpecialSummoned(me)
                                    || !ctx.specialSummon(me, ctx.controller(), ctx.choosePosition(me)) || !byOpponent) return;
                            List<CardInstance> fiends = ctx.state().player(ctx.controller()).deck().stream()
                                    .filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.FIEND && ctx.canBeSpecialSummoned(c)
                                            && (room(ctx) || ctx.state().player(ctx.opponent()).freeMonsterZone() >= 0)).toList();
                            if (fiends.isEmpty()) return;
                            List<CardInstance> pick = ctx.select("ygocraft.select.special_summon", fiends, 0, 1);
                            if (pick.isEmpty()) return;
                            CardInstance c = pick.getFirst();
                            boolean mine = room(ctx), theirs = ctx.state().player(ctx.opponent()).freeMonsterZone() >= 0;
                            int side = mine && theirs ? ctx.chooseOption(ctx.controller(), "ygocraft.select.side",
                                    List.of("ygocraft.option.my_side", "ygocraft.option.opponent_side")) : mine ? 0 : 1;
                            int p = side == 0 ? ctx.controller() : ctx.opponent();
                            ctx.then();
                            ctx.specialSummon(c, p, ctx.choosePosition(c));
                            ctx.shuffleDeck(ctx.controller());
                        }));
    }

    private static EffectDefinition.Builder sleipnirEquip(String key, ZoneType from) {
        return on(key, EffectType.IGNITION)
                .condition(ctx -> ctx.source().zone() == from && (from == ZoneType.HAND || up(ctx.source())) && aloneOnMySide(ctx)
                        && ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0)
                .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && up(c) && c.controller() == ctx.controller() && utopia(c)))
                .resolve(ctx -> {
                    CardInstance me = ctx.source(), t = ctx.target(0);
                    if (me.zone() != ZoneType.HAND && !up(me)) return;
                    if (!ctx.isStillValidTarget(t) || !up(t) || t.controller() != ctx.controller() || !utopia(t)
                            || !aloneOnMySide(ctx) || !ctx.equipMonster(me, t)) {
                        ctx.sendToGraveyard(me);
                        return;
                    }
                    ctx.adjustEquipBonus(ctx.state().card(me.uid), 1000, 0);
                });
    }

    private static List<CardInstance> heirs(EffectContext ctx) {
        var me = ctx.state().player(ctx.controller());
        return java.util.stream.Stream.concat(me.deck().stream(), me.graveyard().stream())
                .filter(c -> c.data.isMonster() && galaxy(c) && !xyz(c) && ctx.levelAtMost(c, 4)
                        && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_DOWN_DEFENSE)).toList();
    }

    /** Ensembles de vos « Galaxy » face recto (pas de Jeton) avec lesquels {@code x} peut être Invoqué Xyz. */
    private static List<List<CardInstance>> galaxySets(EffectContext ctx, CardInstance x) {
        List<CardInstance> mine = ctx.state().player(ctx.controller()).monsters().stream()
                .filter(c -> c.isFaceUp() && !c.isToken() && galaxy(c)).toList();
        List<List<CardInstance>> out = new ArrayList<>();
        for (int mask = 1; mask < 1 << mine.size(); mask++) {
            int m = mask;
            List<CardInstance> set = java.util.stream.IntStream.range(0, mine.size()).filter(i -> (m >> i & 1) == 1)
                    .mapToObj(mine::get).toList();
            if (ctx.xyzSummonable(x, set)) out.add(set);
        }
        return out;
    }

    private static List<CardInstance> overlayable(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).extraDeck().stream()
                .filter(x -> xyz(x) && galaxy(x) && !galaxySets(ctx, x).isEmpty()).toList();
    }

    private static CardInstance opponentInBattle(EffectContext ctx) {
        CardInstance a = ctx.attacker(), d = ctx.attackTarget();
        return a == ctx.source() ? d : d == ctx.source() ? a : null;
    }

    private static boolean aloneOnMySide(EffectContext ctx) {
        var p = ctx.state().player(ctx.controller());
        return java.util.stream.Stream.concat(p.monsters().stream(), p.spellTraps().stream())
                .noneMatch(c -> c != ctx.source() && c.isFaceUp() && c.data.id() == ctx.source().data.id());
    }

    private static boolean shark(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c != ctx.source() && c.data.isMonster()
                && c.data.id() != ctx.source().data.id() && !xyz(c) && c.data.monster().level() == 5
                && ctx.hasAttribute(c, Attribute.WATER) && ctx.canBeSpecialSummoned(c);
    }

    private static boolean waterXyzFor(EffectContext ctx, CardInstance x, List<CardInstance> mats) {
        return xyz(x) && x.data.monster().attribute() == Attribute.WATER
                && com.ygocraft.engine.summon.MaterialRules.xyz(x.data, mats.stream().map(c -> c.data).toList());
    }

    // ------------------------------------------------------------------ Numbers

    private static void xyzMonsters(CardScriptRegistry r) {
        // Number 62: Galaxy-Eyes Prime Photon Dragon
        add(r, 31801517L,
                on("memory", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (ctx.source().zone() == ZoneType.MONSTER_ZONE)
                        ctx.setCardCounter(ctx.source(), "photon", hasPhoton(ctx.source()) ? 1 : 0);
                }),
                rule("halved", RestrictionKind.HALVE_BATTLE_DAMAGE_DEALT, (ctx, c) -> c == ctx.source() && !hasPhoton(ctx.source())),
                on("ascend", EffectType.QUICK).allowedInDamageStep()
                        .condition(ctx -> ctx.state().damageTiming() == DamageStepTiming.BEFORE_CALCULATION
                                && (ctx.attacker() == ctx.source() || ctx.attackTarget() == ctx.source())
                                && ctx.cardCounter(ctx.source(), "ascend") != battleKey(ctx))
                        .cost(Cost.detachAnd(1, ctx -> true, ctx -> ctx.setCardCounter(ctx.source(), "ascend", battleKey(ctx))))
                        .resolve(ctx -> {
                            if (!up(ctx.source())) return;
                            int ranks = ctx.state().monstersOnField().stream().filter(c -> c.isFaceUp() && xyz(c)).mapToInt(CardInstance::rank).sum();
                            if (ranks > 0) ctx.modifyStatsUntil(ctx.source(), 200 * ranks, 0, EffectContext.Until.END_OF_DAMAGE_CALCULATION);
                        }),
                on("return", EffectType.TRIGGER).optional().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && !d.byBattle() && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.destroyedOnFieldByOpponentThisTurn(ctx.source())
                                && ctx.controllerWhenItLeftTheField(ctx.source()) == ctx.source().owner
                                && ctx.previousCardCounter(ctx.source(), "photon") == 1)
                        .resolve(ctx -> {
                            CardInstance me = ctx.source();
                            if (me.zone() != ZoneType.GRAVEYARD) return;
                            int uid = me.uid, life = me.incarnation(), player = ctx.controller();
                            int[] standbys = {0};
                            ctx.watchEvents(Integer.MAX_VALUE, (c2, e) -> {
                                CardInstance c = c2.state().card(uid);
                                if (c == null || c.zone() != ZoneType.GRAVEYARD || c.incarnation() != life) return true;
                                if (!(e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY
                                        && c2.state().turnPlayer() == player) || ++standbys[0] < 2) return false;
                                c2.applyOutsideChain(x -> {                          // la position se choisit : question hors chaîne
                                    if (x.state().player(player).freeMonsterZone() >= 0 && x.canBeSpecialSummoned(c)
                                            && x.specialSummon(c, player, x.choosePosition(c)))
                                        x.setFinalAtk(c, 2 * x.effectiveAtk(c));
                                });
                                return true;
                            });
                        }));

        // Number C107: Neo Galaxy-Eyes Tachyon Dragon
        add(r, 68396121L,
                on("negate", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            Set<Long> others = ctx.state().allCards().stream()
                                    .filter(c -> c != ctx.source() && c.zone().isOnField() && c.isFaceUp())
                                    .map(c -> (long) c.uid << 32 | c.incarnation()).collect(Collectors.toSet());
                            ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN,
                                    (x, c) -> others.contains((long) c.uid << 32 | c.incarnation()));
                            int opponent = ctx.opponent();
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_ACTIVATED,
                                    (x, c) -> c.controller() == opponent && c.zone().isOnField());
                        }),
                on("triple", EffectType.IGNITION)
                        .condition(ctx -> up(ctx.source()) && ctx.state().phase() == Phase.MAIN1
                                && ctx.source().overlayUnits().stream().anyMatch(u -> u.data.name().equals("Number 107: Galaxy-Eyes Tachyon Dragon"))
                                && ctx.cardCounter(ctx.source(), "triple") != ctx.state().turnNumber())
                        .cost(Cost.choose("ygocraft.select.tribute", ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                                        .filter(c -> c != ctx.source() && ctx.canBeTributed(c)).toList(), 2,
                                (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                        .resolve(ctx -> {
                            if (up(ctx.source())) ctx.setCardCounter(ctx.source(), "triple", ctx.state().turnNumber());
                        }),
                rule("triple_attacks", RestrictionKind.THIRD_ATTACK,
                        (ctx, c) -> c == ctx.source() && ctx.cardCounter(c, "triple") == ctx.state().turnNumber()),
                rule("extra_on_monsters", RestrictionKind.CANNOT_ATTACK_DIRECTLY,
                        (ctx, c) -> c == ctx.source() && ctx.cardCounter(c, "triple") == ctx.state().turnNumber() && c.attacksThisTurn() > 0));

        // Number 42: Galaxy Tomahawk
        add(r, 10389142L,
                on("eagles", EffectType.IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && room(ctx))
                        .cost(Cost.detach(2))
                        .resolve(ctx -> {
                            for (int i = freeZones(ctx); i > 0; i--) {
                                List<CardInstance> before = List.copyOf(ctx.state().player(ctx.controller()).monsters());
                                if (ctx.specialSummonToken(BATTLE_EAGLE, ctx.controller(), BattlePosition.FACE_UP_ATTACK))
                                    ctx.state().player(ctx.controller()).monsters().stream().filter(c -> !before.contains(c)).toList()
                                            .forEach(t -> ctx.destroyAtEndPhaseOfTurn(t, ctx.state().turnNumber()));
                            }
                            ctx.preventBattleDamageThisTurn(ctx.opponent());
                        }));
    }

    private static boolean hasPhoton(CardInstance c) {
        return c.overlayUnits().stream().anyMatch(u -> u.data.name().equals("Galaxy-Eyes Photon Dragon"));
    }

    private static int battleKey(EffectContext ctx) {
        return ctx.attacker() == null ? 0 : ctx.state().turnNumber() * 100000 + ctx.attacker().uid;
    }

    // ------------------------------------------------------------------ Magies et Pièges

    private static void spellsAndTraps(CardScriptRegistry r) {
        // Galactic Charity
        add(r, 20349913L,
                on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().drawsCards()
                        .condition(ctx -> ctx.state().player(ctx.controller()).monsters().stream().anyMatch(c -> c.isFaceUp() && xyz(c) && galaxy(c))
                                && ctx.state().player(ctx.controller()).deck().size() >= 2)
                        .cost(com.ygocraft.cards.rds.RdsScriptsB.DISCARD_1)
                        .resolve(ctx -> {
                            ctx.draw(ctx.controller(), 2);
                            ctx.halveDamageThisTurn(ctx.opponent());
                        }));

        // Tachyon Chaos Hole
        add(r, 59650656L,
                on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep().destroysSpellTraps(ctx -> true)
                        .threatensMonsters(com.ygocraft.engine.effect.EffectParts.MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && lostGalaxy(ctx, d, false))
                        .condition(ctx -> ctx.triggerEvents().stream().anyMatch(e -> e instanceof DuelEvent.CardDestroyed d && lostGalaxy(ctx, d, true))
                                && !theirFaceUp(ctx).isEmpty())
                        .resolve(ctx -> ctx.destroyAndBanishAll(theirFaceUp(ctx))),
                on("grave_recall", EffectType.TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.DRAW
                                && ctx.state().turnPlayer() == ctx.controller() && ctx.normalDrawPending() && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .condition(ctx -> room(ctx) && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .cost(Cost.of(ctx -> ctx.normalDrawPending() && ctx.canBanishFromGraveyard(), ctx -> {
                            ctx.skipNormalDraw();
                            ctx.banish(ctx.source());
                        }))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && xyz(c) && galaxy(c) && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (room(ctx) && ctx.isStillValidTarget(t)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }));

        // Scrap Factory
        add(r, 28388296L,
                on("activate", EffectType.CARD_ACTIVATION),
                on("boost", EffectType.CONTINUOUS).aura(new StatAura((ctx, c) -> up(c) && Filters.isArchetype(c, "Scrap"), 200, 200)),
                on("rebuild", EffectType.TRIGGER).optional().canMissTiming().hardOncePerTurn().specialSummons()
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.CardDestroyed d) || d.byBattle() || !ctx.source().isFaceUp()) return false;
                            CardInstance c = ctx.state().card(d.uid());
                            return c != null && c.zone() == ZoneType.GRAVEYARD && c.data.isMonster() && Filters.isArchetype(c, "Scrap")
                                    && ctx.wasFaceUpWhenItLeftTheField(c);
                        })
                        .condition(ctx -> ctx.source().isFaceUp() && room(ctx) && !scraps(ctx).isEmpty())
                        .resolve(ctx -> {
                            var found = scraps(ctx);
                            if (!ctx.source().isFaceUp() || !room(ctx) || found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Reverse Breaker
        add(r, 94950218L,
                on("activate", EffectType.CARD_ACTIVATION)
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && utopia(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && up(t) && utopia(t)) ctx.equip(ctx.source(), t, 0, 0);
                        }),
                on("break", EffectType.TRIGGER).destroysTargets().destroysSpellTraps(ctx -> true)
                        .restriction(RestrictionKind.OPPONENT_NO_SPELL_TRAP_CARD_RESPONSE, (ctx, c) -> false)
                        .when((ctx, e) -> {
                            CardInstance host = ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().isFaceUp()
                                    ? ctx.equippedMonster(ctx.source()) : null;
                            return host != null && e instanceof DuelEvent.AttackDeclared a && a.attackerUid() == host.uid;
                        })
                        .target(Targeting.exactly(1, (ctx, c) -> (c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE)
                                && c.controller() == ctx.opponent()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }));

        // And the Band Played On
        add(r, 47594939L,
                on("activate", EffectType.CARD_ACTIVATION),
                rule("mine", RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING, (ctx, c) -> played(ctx, ctx.controller(), c)),
                rule("theirs", RestrictionKind.OPPONENT_SPECIAL_SUMMON_BLOCKED, (ctx, c) -> played(ctx, ctx.opponent(), c)));
    }

    /** {@code p} contrôle un monstre face recto du même Niveau (ou Rang, pour un Xyz) que {@code c}. */
    private static boolean played(EffectContext ctx, int p, CardInstance c) {
        if (!c.data.isMonster()) return false;
        boolean x = c.data.monster().isXyz();
        int n = x ? c.data.monster().rank() : ctx.level(c);
        return ctx.state().player(p).monsters().stream().anyMatch(m -> m != c && m.isFaceUp() && !(m.data.monster() == null)
                && m.data.monster().isXyz() == x && (x ? m.rank() : ctx.level(m)) == n);
    }

    /** {@code byOpponent} : la cause (SentByEffect) n'est pas lisible dès CardDestroyed, seulement à l'activation. */
    private static boolean lostGalaxy(EffectContext ctx, DuelEvent.CardDestroyed d, boolean byOpponent) {
        CardInstance c = ctx.state().card(d.uid());
        return c != null && c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && xyz(c) && galaxy(c)
                && ctx.controllerWhenItLeftTheField(c) == ctx.controller() && ctx.wasFaceUpWhenItLeftTheField(c)
                && (d.byBattle() ? ctx.state().turnPlayer() == ctx.opponent() : !byOpponent || ctx.triggerEvents().stream()
                        .anyMatch(e -> e instanceof DuelEvent.SentByEffect s && s.uid() == c.uid && s.byPlayer() == ctx.opponent()));
    }

    private static List<CardInstance> theirFaceUp(EffectContext ctx) {
        var p = ctx.state().player(ctx.opponent());
        List<CardInstance> out = new ArrayList<>(p.monsters());
        out.addAll(p.spellTraps());
        if (p.fieldZone() != null) out.add(p.fieldZone());
        out.removeIf(c -> !c.isFaceUp());
        return out;
    }

    private static List<CardInstance> scraps(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> c.data.isMonster() && Filters.isArchetype(c, "Scrap") && ctx.canBeSpecialSummoned(c)).toList();
    }
}
