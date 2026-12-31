package com.ygocraft.cards.bosh;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.EventListener;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Breakers of Shadow (et SDMP, YZ08, J1601, DOCS SE, BOSH SP), lot H. */
final class BoshScriptsH {
    private BoshScriptsH() {}

    private static final String ACTIVATED = "bosh_scale_turn", DYSTOPIA = "bosh_dystopia",
            AEGAION_ATK = "bosh_aegaion_atk", HARMATTAN_LEVELS = "bosh_harmattan";
    

    static void register(CardScriptRegistry r) {
        performapals(r);
        others(r);
    }

    // ------------------------------------------------------------------ aides

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void card(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static PlayerState foe(EffectContext ctx) { return ctx.state().player(ctx.opponent()); }

    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean onFieldUp(CardInstance c) { return c.zone().isOnField() && c.zone() != ZoneType.OVERLAY && c.isFaceUp(); }

    private static boolean room(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    private static boolean inPendulum(EffectContext ctx) { return me(ctx).pendulumScales().contains(ctx.source()); }

    private static boolean pal(CardInstance c) { return Filters.isArchetype(c, "Performapal"); }

    private static boolean magician(CardInstance c) { return Filters.isArchetype(c, "Magician"); }

    private static boolean oddEyes(CardInstance c) { return Filters.isArchetype(c, "Odd-Eyes"); }

    private static boolean pendulumMonster(CardInstance c) { return c.data.isMonster() && c.data.monster().isPendulum(); }

    private static Cost discardSelf() {
        return Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND && !ctx.isRuleActive(RestrictionKind.NO_DISCARD_COSTS),
                ctx -> ctx.discard(ctx.source()));
    }

    private static Cost sendSelf() {
        return Cost.sending(Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND, ctx -> ctx.sendToGraveyard(ctx.source())));
    }

    private static void addFromDeck(EffectContext ctx, List<CardInstance> pool) {
        if (pool.isEmpty()) return;
        CardInstance c = ctx.select("ygocraft.select.add_to_hand", pool, 1, 1).getFirst();
        ctx.returnToHand(c);
        ctx.reveal(c);
        ctx.shuffleDeck(ctx.controller());
    }

    /** « This card's Pendulum Scale becomes 4 » tant que l'autre zone n'a pas de « Performapal ». */
    private static EffectDefinition.Builder scaleBecomes4WithoutPal() {
        return on("pend_scale4", EffectType.CONTINUOUS).condition(ctx -> me(ctx).pendulumScales().stream()
                .noneMatch(c -> c != ctx.source() && pal(c)));
    }

    /** « Reduce the Levels of monsters in your hand with that name by 1 for the rest of this turn (even after Summoned/Set). » */
    private static void lowerHandLevels(EffectContext ctx, String name) {
        Map<Integer, Integer> hand = new HashMap<>();
        for (CardInstance c : me(ctx).hand())
            if (c.data.isMonster() && Filters.nameOf(c).equals(name)) hand.put(c.uid, c.incarnation());
        int turn = ctx.state().turnNumber();
        ctx.restrictThisTurn(RestrictionKind.LEVEL_MINUS_ONE, (c2, c) -> {
            Integer life = hand.get(c.uid);
            return life != null && (c.zone() == ZoneType.HAND && c.incarnation() == life
                    || c.zone() == ZoneType.MONSTER_ZONE && c2.arrivedFrom(c) == ZoneType.HAND && c.turnPlaced() == turn);
        });
    }

    private static List<CardInstance> revealable(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> c != ctx.source() && c.data.isMonster() && (pal(c) || oddEyes(c))
                && ctx.level(c) >= 2).toList();
    }

    private static void revealAndLower(EffectContext ctx) {
        List<CardInstance> pool = revealable(ctx);
        if (pool.isEmpty()) return;
        CardInstance c = ctx.select("ygocraft.select.reveal", pool, 1, 1).getFirst();
        ctx.reveal(c);
        lowerHandLevels(ctx, Filters.nameOf(c));
    }

    private static boolean summonedNormally(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE);
    }

    // ------------------------------------------------------------------ Pendules et Performapal

    private static void performapals(CardScriptRegistry r) {
        // Wisdom-Eye Magician
        card(r, 72714461L,
                on("pend_wisdom", EffectType.IGNITION).destroysTargets()
                        .condition(ctx -> inPendulum(ctx) && me(ctx).pendulumScales().stream()
                                .anyMatch(c -> c != ctx.source() && (magician(c) || pal(c))) && !magicians(ctx).isEmpty())
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (!inPendulum(ctx)) return;
                            ctx.destroy(self);
                            if (me(ctx).pendulumScales().contains(self)) return;
                            List<CardInstance> pool = magicians(ctx);
                            if (pool.isEmpty()) return;
                            ctx.placeInPendulumZone(ctx.select("ygocraft.select.pendulum_zone", pool, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }),
                on("wisdom_scale", EffectType.IGNITION).fromHand()
                        .cost(discardSelf())
                        .target(Targeting.exactly(1, (ctx, c) -> me(ctx).pendulumScales().contains(c)
                                && ctx.pendulumScale(c) != c.printedCard().monster().pendulumScale()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && me(ctx).pendulumScales().contains(t))
                                ctx.setPendulumScaleThisTurn(t, t.printedCard().monster().pendulumScale(), false);
                        }));

        // Performapal Skullcrobat Joker
        card(r, 40318957L,
                on("pend_lock_unnegatable", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.CONTROLLER_CANNOT_PENDULUM_SUMMON_MATCHING,
                                (ctx, c) -> !(pal(c) || magician(c) && pendulumMonster(c) || oddEyes(c))),
                on("joker", EffectType.TRIGGER).optional().canMissTiming()
                        .when(BoshScriptsH::summonedNormally)
                        .condition(ctx -> !jokerTargets(ctx).isEmpty())
                        .resolve(ctx -> addFromDeck(ctx, jokerTargets(ctx))));

        // Performapal Monkeyboard : « activée ce tour » = maillon d'activation d'Échelle (pas un placement par effet).
        card(r, 17330916L,
                scaleBecomes4WithoutPal(),
                on("pend_flag", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.ChainLinkAdded l && l.uid() == ctx.source().uid && l.effectKey().equals("pendulum_scale"))
                        ctx.setCardCounter(ctx.source(), ACTIVATED, ctx.state().turnNumber());
                }),
                on("pend_monkey_search", EffectType.IGNITION).hardOncePerTurn()
                        .condition(ctx -> inPendulum(ctx) && ctx.cardCounter(ctx.source(), ACTIVATED) == ctx.state().turnNumber()
                                && !lowPals(ctx).isEmpty())
                        .resolve(ctx -> { if (inPendulum(ctx)) addFromDeck(ctx, lowPals(ctx)); }),
                on("monkey", EffectType.IGNITION).fromHand()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && !revealable(ctx).isEmpty())
                        .cost(discardSelf())
                        .resolve(BoshScriptsH::revealAndLower));

        // Performapal Guitartle
        card(r, 53724621L,
                on("pend_guitar", EffectType.TRIGGER).optional().hardOncePerTurn().drawsCards()
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.ChainLinkAdded l) || !l.effectKey().equals("pendulum_scale")
                                    || l.player() != ctx.controller() || l.uid() == ctx.source().uid || !inPendulum(ctx)) return false;
                            CardInstance c = ctx.state().card(l.uid());
                            return c != null && pal(c);
                        })
                        .condition(BoshScriptsH::inPendulum)
                        .resolve(ctx -> { if (inPendulum(ctx)) ctx.draw(ctx.controller(), 1); }),
                on("guitar", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> me(ctx).pendulumScales().contains(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && me(ctx).pendulumScales().contains(t)) ctx.shiftPendulumScaleThisTurn(t, 2);
                        }));

        // Performapal Bit Bite Turtle
        card(r, 89113320L,
                on("pend_bite", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> inPendulum(ctx) && !revealable(ctx).isEmpty())
                        .resolve(BoshScriptsH::revealAndLower),
                on("turtle_bite", EffectType.TRIGGER).optional().allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid && d.byBattle()
                                && killer(ctx) != null)
                        .cost(Cost.of(ctx -> killer(ctx) != null, ctx -> ctx.setCostValue(killer(ctx).uid)))
                        .resolve(ctx -> {
                            CardInstance c = ctx.state().card(ctx.costValue());
                            if (c != null && c.zone() == ZoneType.MONSTER_ZONE) ctx.destroy(c);
                        }));

        // Performapal Rain Goat
        card(r, 16617334L,
                on("rain_damage", EffectType.QUICK).fromHand().allowedInDamageStep()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && ctx.respondingTo() != null
                                && ctx.wouldInflictDamage(ctx.respondingTo(), ctx.controller()))
                        .cost(discardSelf())
                        .resolve(ctx -> { if (ctx.respondingTo() != null) ctx.negateDamage(ctx.respondingTo(), ctx.controller()); }),
                on("rain_guard", EffectType.QUICK).fromHand()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && ctx.state().phase().isMain())
                        .cost(discardSelf())
                        .target(Targeting.exactly(1, (ctx, c) -> onFieldUp(c) && c.controller() == ctx.controller() && (pal(c) || oddEyes(c))))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !onFieldUp(t)) return;
                            int uid = t.uid, life = t.incarnation();
                            for (RestrictionKind k : List.of(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT))
                                ctx.restrictThisTurn(k, (c2, c) -> c.uid == uid && c.incarnation() == life);
                        }));

        // Performapal Trump Girl
        card(r, 42002073L,
                on("trump_fuse", EffectType.IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> monsterUp(ctx.source()) && !LobScripts.fusionsIncluding(ctx, ctx.source()).isEmpty())
                        .resolve(ctx -> { if (monsterUp(ctx.source())) LobScripts.fuseIncluding(ctx, ctx.source()); }),
                on("trump_revive", EffectType.TRIGGER).optional().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.leftFromPendulumZone(ctx.source()))
                        .condition(BoshScriptsH::room)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && c.data.monster().frame() == MonsterFrame.FUSION
                                && ctx.race(c) == MonsterRace.DRAGON && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !room(ctx) || !ctx.canBeSpecialSummoned(t)) return;
                            if (ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t)))
                                ctx.destroyAtEndPhaseOfTurn(t, ctx.state().turnNumber());
                        }));

        // Performance Hurricane
        card(r, 46066477L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn()
                .condition(ctx -> palCount(ctx) > 0)
                .target(Targeting.copying(ctx -> Targeting.upTo(Math.max(1, palCount(ctx)),
                        (x, c) -> c.zone().isOnField() && c.zone() != ZoneType.OVERLAY && c.controller() == x.opponent())))
                .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).toList().forEach(ctx::returnToHand)));
    }

    private static int palCount(EffectContext ctx) {
        return (int) me(ctx).monsters().stream().filter(c -> c.isFaceUp() && pal(c)).count();
    }

    private static List<CardInstance> magicians(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> magician(c) && pendulumMonster(c) && c.data.id() != ctx.source().data.id()).toList();
    }

    private static List<CardInstance> jokerTargets(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && c.data.id() != ctx.source().data.id()
                && (pal(c) || magician(c) && pendulumMonster(c) || oddEyes(c)) && ctx.addable(c)).toList();
    }

    private static List<CardInstance> lowPals(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && pal(c) && ctx.levelAtMost(c, 4) && ctx.addable(c)).toList();
    }

    /** L'autre monstre du combat de cette carte, encore sur le Terrain. */
    private static CardInstance killer(EffectContext ctx) {
        CardInstance a = ctx.attacker(), t = ctx.attackTarget();
        CardInstance other = a == ctx.source() ? t : t == ctx.source() ? a : null;
        return other != null && other.zone() == ZoneType.MONSTER_ZONE ? other : null;
    }

    // ------------------------------------------------------------------ les autres

    private static void others(CardScriptRegistry r) {
        // Solo the Melodious Songstress
        card(r, 14763299L,
                on("procedure", EffectType.CONTINUOUS).handSpecialSummon(ctx -> me(ctx).monsters().isEmpty() && !foe(ctx).monsters().isEmpty()),
                on("solo_call", EffectType.TRIGGER).optional().canMissTiming().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid && d.byBattle()
                                && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .condition(ctx -> room(ctx) && !otherMelodious(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> pool = otherMelodious(ctx);
                            if (!room(ctx) || pool.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", pool, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Score the Melodious Diva
        card(r, 41767843L, on("score", EffectType.QUICK).fromHand().allowedInDamageStep()
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND
                        && ctx.state().damageTiming() == DamageStepTiming.BEFORE_CALCULATION && scoreVictim(ctx) != null)
                .cost(sendSelf())
                .resolve(ctx -> {
                    CardInstance c = scoreVictim(ctx);
                    if (c == null) return;
                    ctx.setFinalAtkThisTurn(c, 0);
                    ctx.setFinalDefThisTurn(c, 0);
                }));

        // Number S39: Utopia the Lightning
        card(r, 56832966L,
                on("no_material", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_XYZ_MATERIAL, Filters.self()),
                on("battle_lock", EffectType.CONTINUOUS).restriction(RestrictionKind.MUTES_OPPONENT_WHILE_BATTLING, Filters.self()),
                on("lightning", EffectType.QUICK).allowedInDamageStep()
                        .condition(ctx -> {
                            CardInstance self = ctx.source();
                            CardInstance other = killer(ctx);
                            return monsterUp(self) && ctx.state().damageTiming() == DamageStepTiming.BEFORE_CALCULATION
                                    && other != null && other.controller() == ctx.opponent()
                                    && self.overlayUnits().stream().anyMatch(u -> u.data.isMonster() && u.data.monster().isXyz()
                                            && Filters.isArchetype(u, "Utopia"))
                                    && ctx.state().chain().links().stream()
                                            .noneMatch(l -> l.source() == self && l.effect().key().equals("lightning"));
                        })
                        .cost(Cost.detach(2))
                        .resolve(ctx -> { if (monsterUp(ctx.source())) ctx.setFinalAtkForDamageCalculation(ctx.source(), 5000); }));

        // Aegaion the Sea Castrum
        card(r, 10678778L,
                on("aegaion_reset", EffectType.CONTINUOUS).onEvent(EventListener.evenIfNegated((ctx, e) -> {
                    if (ctx.effectsNegated(ctx.source())) ctx.dropOwnFinalStats(ctx.cardCounter(ctx.source(), AEGAION_ATK));
                })),
                on("aegaion_banish", EffectType.QUICK).hardOncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()) && ctx.canBanish() && !hiddenExtra(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> pool = hiddenExtra(ctx);
                            if (pool.isEmpty()) return;
                            CardInstance c = pool.get(ctx.randomIndex(pool.size()));
                            ctx.banish(c);
                            if (c.zone() != ZoneType.BANISHED || !monsterUp(ctx.source())) return;
                            int atk = Math.max(0, c.data.monster().atk());
                            ctx.setCardCounter(ctx.source(), AEGAION_ATK, atk);
                            ctx.setFinalAtk(ctx.source(), atk);
                        }),
                on("aegaion_return", EffectType.QUICK).hardOncePerTurn().destroysTargets()
                        .threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .condition(ctx -> monsterUp(ctx.source()))
                        .cost(Cost.detach(1))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.BANISHED && c.isFaceUp() && c.owner == ctx.opponent()
                                && extraType(c) != null && !sameType(ctx, extraType(c)).isEmpty()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t)) return;
                            MonsterFrame type = extraType(t);
                            ctx.shuffleIntoDeckOf(t, t.owner);
                            if (t.zone() != ZoneType.EXTRA_DECK) return;
                            List<CardInstance> pool = sameType(ctx, type);
                            if (!pool.isEmpty()) ctx.destroy(ctx.select("ygocraft.select.destroy", pool, 1, 1).getFirst());
                        }));

        // Red-Eyes Retro Dragon
        card(r, 53485634L,
                on("retro", EffectType.TRIGGER).optional().allowedInDamageStep().fromHand().specialSummons()
                        .when((ctx, e) -> ctx.source().zone() == ZoneType.HAND && e instanceof DuelEvent.CardDestroyed d
                                && fallenRedEyes(ctx, d))
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && freeZones(ctx) >= 2
                                && ctx.canBeSpecialSummoned(ctx.source(), BattlePosition.FACE_UP_DEFENSE))
                        .resolve(ctx -> {
                            List<CardInstance> fallen = ctx.triggerEvents().stream()
                                    .filter(e -> e instanceof DuelEvent.CardDestroyed d && fallenRedEyes(ctx, d))
                                    .map(e -> ctx.state().card(((DuelEvent.CardDestroyed) e).uid())).filter(Objects::nonNull).distinct().toList();
                            CardInstance self = ctx.source();
                            if (self.zone() != ZoneType.HAND || !room(ctx) || !ctx.canBeSpecialSummoned(self, BattlePosition.FACE_UP_DEFENSE)
                                    || !ctx.specialSummon(self, ctx.controller(), BattlePosition.FACE_UP_DEFENSE)) return;
                            List<CardInstance> back = fallen.stream().filter(c -> c.zone() == ZoneType.GRAVEYARD
                                    && ctx.canBeSpecialSummoned(c, ctx.positionWhenItLeft(c))).toList();
                            int free = freeZones(ctx);
                            if (back.size() > free) back = free == 0 ? List.of()
                                    : ctx.select("ygocraft.select.special_summon", back, free, free);
                            for (CardInstance c : back) ctx.specialSummon(c, ctx.controller(), ctx.positionWhenItLeft(c));
                        }),
                on("retro_summon", EffectType.IGNITION)
                        .condition(ctx -> monsterUp(ctx.source()) && !ctx.usedOncePerDuel(retroKey(ctx)))
                        .cost(Cost.tributeSelf())
                        .resolve(ctx -> {
                            if (ctx.usedOncePerDuel(retroKey(ctx))) return;
                            ctx.markUsedOncePerDuel(retroKey(ctx));
                            ctx.allowExtraNormalSummon(c -> Filters.isArchetype(c, "Red-Eyes"));
                        }));

        // Dystopia the Despondent
        com.ygocraft.engine.effect.EffectParts.CardFilter levelOne = (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller()
                && ctx.level(c) == 1;
        card(r, 52085072L,
                on("only", EffectType.CONTINUOUS).restriction(RestrictionKind.SPECIAL_SUMMONED_ONLY_BY, (ctx, by) -> false),
                on("from_grave", EffectType.CONTINUOUS).restriction(RestrictionKind.PROCEDURE_ALSO_FROM_GRAVEYARD, Filters.self()),
                on("procedure", EffectType.CONTINUOUS).sendingEachProcedure(levelOne, levelOne, levelOne, levelOne),
                on("no_attack", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_ATTACK,
                        (ctx, c) -> c != ctx.source() && c.controller() == ctx.controller()),
                on("rearm", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.AttackDeclared) ctx.setCardCounter(ctx.source(), DYSTOPIA, 0);
                }),
                on("despair", EffectType.QUICK)
                        .condition(ctx -> monsterUp(ctx.source()) && ctx.state().damageTiming() == null
                                && ctx.state().battleStep() == BattleStep.BATTLE
                                && (ctx.attacker() == ctx.source() || ctx.attackTarget() == ctx.source())
                                && ctx.cardCounter(ctx.source(), DYSTOPIA) == 0 && !levelOneGrave(ctx).isEmpty())
                        .cost(Cost.banishing(Cost.choose("ygocraft.select.banish_cost", BoshScriptsH::levelOneGrave, 1, (ctx, l) -> {
                            ctx.setCardCounter(ctx.source(), DYSTOPIA, 1);
                            ctx.banish(l.getFirst());
                        })))
                        .resolve(ctx -> { if (monsterUp(ctx.source())) ctx.shieldForThisBattle(ctx.source()); }));

        // Hi-Speedroid Hagoita
        card(r, 21516908L,
                on("hago_level", EffectType.QUICK)
                        .condition(ctx -> monsterUp(ctx.source()) && ctx.state().allCards().stream()
                                .anyMatch(c -> c != ctx.source() && monsterUp(c) && ctx.level(c) > 0))
                        .cost(Cost.tributeSelf())
                        .resolve(ctx -> ctx.state().allCards().stream().filter(c -> monsterUp(c) && ctx.level(c) > 0).toList()
                                .forEach(c -> ctx.changeLevelThisTurn(c, 1))),
                on("grave_hago", EffectType.IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && room(ctx) && ctx.canBeSpecialSummoned(ctx.source())
                                && me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && Filters.isArchetype(c, "Speedroid")
                                        && c.data.monster().isTuner()))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (self.zone() != ZoneType.GRAVEYARD) return;
                            if (room(ctx) && ctx.canBeSpecialSummoned(self))
                                ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self));
                            ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING,
                                    (x, c) -> !x.hasAttribute(c, Attribute.WIND));
                        }));

        // Engraver of the Mark
        card(r, 50078320L,
                on("engrave", EffectType.QUICK).fromHand().allowedInDamageStep()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && ctx.respondingTo() != null
                                && ctx.respondingTo().controller() == ctx.opponent()
                                && ctx.declaredCardNameOptions(ctx.respondingTo()).size() > 1)
                        .cost(sendSelf())
                        .resolve(ctx -> {
                            var link = ctx.respondingTo();
                            List<String> options = ctx.declaredCardNameOptions(link);
                            if (options.size() < 2) return;
                            String old = options.get(ctx.costValueOf(link));
                            List<String> others = options.stream().filter(k -> !k.equals(old)).toList();
                            int i = ctx.chooseOption(ctx.controller(), "ygocraft.select.declare_name", others);
                            ctx.redeclareCardName(link, options.indexOf(others.get(i)));
                        }),
                on("mark", EffectType.QUICK).oncePerTurn().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .condition(ctx -> monsterUp(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> onFieldUp(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.destroyAtEndPhaseOfTurn(t, ctx.state().turnNumber() + 1);
                        }));

        // Blackwing - Harmattan the Dust
        card(r, 77152542L,
                on("procedure", EffectType.CONTINUOUS).handSpecialSummon(ctx -> !ctx.usedOncePerDuel(harmattanWay(ctx))
                        && me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && Filters.isArchetype(c, "Blackwing")
                        && c.data.id() != ctx.source().data.id())),
                on("way", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && ctx.summonedByOwnProcedure(ctx.source()))
                        ctx.markUsedOncePerDuel(harmattanWay(ctx));
                }),
                on("harmattan_reset", EffectType.CONTINUOUS).onEvent(EventListener.evenIfNegated((ctx, e) -> {
                    int added = ctx.cardCounter(ctx.source(), HARMATTAN_LEVELS);
                    if (added == 0 || !ctx.effectsNegated(ctx.source())) return;
                    ctx.setCardCounter(ctx.source(), HARMATTAN_LEVELS, 0);
                    ctx.setCardCounter(ctx.source(), EffectContext.LEVEL_COUNTER,
                            ctx.cardCounter(ctx.source(), EffectContext.LEVEL_COUNTER) - added);
                })),
                on("harmattan", EffectType.TRIGGER).optional().canMissTiming().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && s.type() != SummonType.FLIP)
                        .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && monsterUp(c) && c.controller() == ctx.controller()
                                && Filters.isArchetype(c, "Blackwing") && ctx.level(c) > 0))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source(), t = ctx.target(0);
                            if (!monsterUp(self) || !ctx.isStillValidTarget(t) || !monsterUp(t)) return;
                            int gain = ctx.level(t);
                            ctx.setCardCounter(self, HARMATTAN_LEVELS, ctx.cardCounter(self, HARMATTAN_LEVELS) + gain);
                            ctx.setCardCounter(self, EffectContext.LEVEL_COUNTER, ctx.cardCounter(self, EffectContext.LEVEL_COUNTER) + gain);
                        }));

        // Mistaken Accusation
        card(r, 89883517L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn()
                .condition(ctx -> cards(ctx, ctx.controller()) < cards(ctx, ctx.opponent()))
                .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && onFieldUp(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && onFieldUp(t)) ctx.lockCardNameForDuelExcept(Filters.nameOf(t), t);
                }));

        // Steel Cavalry of Dinon
        card(r, 2396042L, on("steel", EffectType.TRIGGER).allowedInDamageStep()
                .when((ctx, e) -> {
                    if (!(e instanceof DuelEvent.PhaseChanged p) || p.timing() != DamageStepTiming.START) return false;
                    CardInstance other = killer(ctx);
                    return monsterUp(ctx.source()) && other != null && other.isFaceUp() && pendulumMonster(other);
                })
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (!monsterUp(self)) return;
                    int atk = ctx.effectiveAtk(self), def = ctx.effectiveDef(self);
                    ctx.setFinalAtkUntilDamageStepEnds(self, atk / 2);
                    ctx.setFinalDefUntilDamageStepEnds(self, def / 2);
                }));
    }

    private static int cards(EffectContext ctx, int player) {
        return ctx.state().player(player).hand().size() + (int) ctx.state().allCards().stream()
                .filter(c -> c.zone().isOnField() && c.zone() != ZoneType.OVERLAY && c.controller() == player).count();
    }

    private static List<CardInstance> otherMelodious(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, "Melodious")
                && c.data.id() != ctx.source().data.id() && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static CardInstance scoreVictim(EffectContext ctx) {
        CardInstance a = ctx.attacker(), t = ctx.attackTarget();
        if (a == null || t == null) return null;
        CardInstance mine = a.controller() == ctx.controller() ? a : t, theirs = mine == a ? t : a;
        return monsterUp(mine) && monsterUp(theirs) && theirs.controller() != mine.controller() && Filters.isArchetype(mine, "Melodious")
                && (ctx.effectiveAtk(theirs) > 0 || ctx.effectiveDef(theirs) > 0) ? theirs : null;
    }

    private static List<CardInstance> hiddenExtra(EffectContext ctx) {
        return foe(ctx).extraDeck().stream().filter(c -> !c.isFaceUp()).toList();
    }

    private static MonsterFrame extraType(CardInstance c) {
        if (!c.data.isMonster()) return null;
        MonsterFrame f = c.data.monster().frame();
        return f == MonsterFrame.FUSION || f == MonsterFrame.SYNCHRO || f == MonsterFrame.XYZ ? f : null;
    }

    private static List<CardInstance> sameType(EffectContext ctx, MonsterFrame type) {
        return foe(ctx).monsters().stream().filter(c -> c.isFaceUp() && extraType(c) == type).toList();
    }

    private static int freeZones(EffectContext ctx) { return ctx.freeMonsterZoneCodes().size(); }

    private static boolean fallenRedEyes(EffectContext ctx, DuelEvent.CardDestroyed d) {
        CardInstance c = ctx.state().card(d.uid());
        if (c == null || c.zone() != ZoneType.GRAVEYARD || c.owner != ctx.controller() || !c.data.isMonster()
                || !Filters.isArchetype(c, "Red-Eyes") || ctx.controllerWhenItLeftTheField(c) != ctx.controller()) return false;
        BattlePosition pos = ctx.positionWhenItLeft(c);
        int level = ctx.levelWhenItLeft(c);
        return pos != null && pos.isFaceUp() && level > 0 && level <= 7 && ctx.levelAtMost(c, 7)
                && ctx.destroyedBy(c) == ctx.opponent() && (!d.byBattle() || ctx.state().turnPlayer() == ctx.opponent());
    }

    private static String retroKey(EffectContext ctx) { return "retro:" + ctx.state().turnNumber() + ":" + ctx.controller(); }

    /** Monstres de Niveau 1 à bannir du Cimetière (du Terrain sous Spirit Elimination). */
    private static List<CardInstance> levelOneGrave(EffectContext ctx) {
        return ctx.banishableGraveyardMonsters((x, c) -> c.data.isMonster() && x.level(c) == 1);
    }

    private static String harmattanWay(EffectContext ctx) { return "harmattan:" + ctx.controller() + ":" + ctx.state().turnNumber(); }
}
