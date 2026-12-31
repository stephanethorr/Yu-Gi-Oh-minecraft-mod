package com.ygocraft.cards.hsrd;

import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.Attribute;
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
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** High-Speed Riders, lot G (avec les cartes du Starter « Synchron Extreme » SDSE). */
final class HsrdScriptsG {
    private HsrdScriptsG() {}

    static final CardData SYNCHRON_TOKEN = CardData.monster(62125439L, "Synchron Token",
            new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.EARTH, MonsterRace.MACHINE, 2, 1000, 0), "");

    static void register(CardScriptRegistry r) {
        jetSynchron(r);
        rushWarrior(r);
        synchronCarrier(r);
        scrapFist(r);
        starlightJunktion(r);
        scrapIronStatue(r);
        stardustWarrior(r);
        jetWarrior(r);
        accelSynchron(r);
        goyoPredator(r);
        synchroCracker(r);
    }

    // ------------------------------------------------------------------ aides

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void card(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean is(CardInstance c, String archetype) { return Filters.isArchetype(c, archetype); }

    private static List<CardInstance> hand(EffectContext ctx) { return ctx.state().player(ctx.controller()).hand(); }

    private static List<CardInstance> grave(EffectContext ctx) { return ctx.state().player(ctx.controller()).graveyard(); }

    private static List<CardInstance> deck(EffectContext ctx) { return ctx.state().player(ctx.controller()).deck(); }

    private static List<CardInstance> monsters(EffectContext ctx) { return ctx.state().player(ctx.controller()).monsters(); }

    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).roomForMonster(0); }

    /** « If this card is sent to the GY as Synchro Material ». */
    private static boolean usedForSynchro(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.Summoned s) || s.type() != SummonType.SYNCHRO || ctx.source().zone() != ZoneType.GRAVEYARD) return false;
        CardInstance m = ctx.state().card(s.uid());
        return m != null && ctx.synchroMaterialsInGraveyard(m).contains(ctx.source());
    }

    /** « Special Summon this card, but banish it when it leaves the field ». */
    private static void summonSelfBanished(EffectContext ctx, BattlePosition position) {
        CardInstance self = ctx.source();
        if (self.zone() == ZoneType.GRAVEYARD && ctx.specialSummon(self, ctx.controller(), position == null ? ctx.choosePosition(self) : position))
            ctx.banishWhenItLeaves(self);
    }

    // ------------------------------------------------------------------ Jet Synchron

    private static void jetSynchron(CardScriptRegistry r) {
        card(r, 9742784L,
                on("jet#search", TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                        .when(HsrdScriptsG::usedForSynchro)
                        .condition(ctx -> junkMonsters(ctx).findAny().isPresent())
                        .resolve(ctx -> {
                            List<CardInstance> found = junkMonsters(ctx).toList();
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst();
                            ctx.returnToHand(c);
                            ctx.reveal(c);
                            ctx.shuffleDeck(ctx.controller());
                        }),
                on("grave_jet#summon", IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                        .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_graveyard", HsrdScriptsG::hand, 1,
                                (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard))))
                        .resolve(ctx -> summonSelfBanished(ctx, null)));
    }

    private static java.util.stream.Stream<CardInstance> junkMonsters(EffectContext ctx) {
        return deck(ctx).stream().filter(c -> c.data.isMonster() && is(c, "Junk") && ctx.addable(c));
    }

    // ------------------------------------------------------------------ Rush Warrior

    private static void rushWarrior(CardScriptRegistry r) {
        CardFilter synchron = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                && is(c, "Synchron");
        card(r, 36736723L,
                on("rush#boost", QUICK).fromHand().hardOncePerTurn().allowedInDamageStep()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND
                                && ctx.state().damageTiming() == DamageStepTiming.BEFORE_CALCULATION && rushBattler(ctx) != null)
                        .cost(Cost.sending(Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND, ctx -> ctx.sendToGraveyard(ctx.source()))))
                        .resolve(ctx -> {
                            CardInstance m = rushBattler(ctx);
                            if (m != null) ctx.modifyStatsUntil(m, ctx.effectiveAtk(m), 0, EffectContext.Until.END_OF_DAMAGE_CALCULATION);
                        }),
                on("grave_rush#add", IGNITION).hardOncePerTurn()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD)
                        .cost(Cost.banishing(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard(),
                                ctx -> ctx.banish(ctx.source()))))
                        .target(Targeting.exactly(1, synchron.and((ctx, c) -> c != ctx.source())))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.zone() == ZoneType.GRAVEYARD) ctx.returnToHand(t);
                        }));
    }

    /** Votre « Warrior » Synchro en combat avec un monstre adverse, ou null. */
    private static CardInstance rushBattler(EffectContext ctx) {
        CardInstance a = ctx.attacker(), t = ctx.attackTarget();
        if (a == null || t == null) return null;
        CardInstance mine = a.controller() == ctx.controller() ? a : t;
        CardInstance other = mine == a ? t : a;
        return mine.controller() == ctx.controller() && other.controller() == ctx.opponent() && up(mine) && other.zone() == ZoneType.MONSTER_ZONE
                && is(mine, "Warrior") && mine.data.monster().frame() == MonsterFrame.SYNCHRO ? mine : null;
    }

    // ------------------------------------------------------------------ Synchron Carrier

    private static void synchronCarrier(CardScriptRegistry r) {
        card(r, 62125438L,
                on("extra", CONTINUOUS).restriction(RestrictionKind.EXTRA_NORMAL_SUMMON, (ctx, c) -> is(c, "Synchron")),
                on("carrier", TRIGGER).optional().hardOncePerTurn().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.Summoned s) || s.type() != SummonType.SYNCHRO || !up(ctx.source())) return false;
                            CardInstance m = ctx.state().card(s.uid());
                            if (m == null) return false;
                            var race = ctx.race(m);
                            return (race == MonsterRace.WARRIOR || race == MonsterRace.MACHINE)
                                    && ctx.synchroMaterialsInGraveyard(m).stream().anyMatch(c -> c != ctx.source()
                                    && c.owner == ctx.controller() && is(c, "Synchron"));
                        })
                        .condition(ctx -> up(ctx.source()) && room(ctx))
                        .resolve(ctx -> {
                            if (!room(ctx)) return;
                            int pos = ctx.chooseOption(ctx.controller(), "ygocraft.select.position",
                                    List.of("ygocraft.option.attack", "ygocraft.option.defense"));
                            ctx.specialSummonToken(SYNCHRON_TOKEN, ctx.controller(),
                                    pos == 1 ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK);
                        }));
    }

    // ------------------------------------------------------------------ Scrap Fist

    private static void scrapFist(CardScriptRegistry r) {
        card(r, 8529136L, on("fist", CARD_ACTIVATION)
                .condition(ctx -> ctx.canStillEnterBattlePhase() || ctx.state().phase() == Phase.BATTLE)
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && Filters.hasName(c, "Junk Warrior")))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !up(t)) return;
                    int uid = t.uid, life = t.incarnation(), me = ctx.controller();
                    CardFilter fist = (c2, c) -> c.uid == uid && c.incarnation() == life && c.controller() == me;
                    for (RestrictionKind k : List.of(RestrictionKind.PIERCING, RestrictionKind.DOUBLE_DAMAGE_IN_MONSTER_BATTLES,
                            RestrictionKind.DESTROYS_BATTLE_OPPONENTS))
                        ctx.restrictThisTurn(k, fist);
                    // « cannot be destroyed by battle » : seulement contre un monstre adverse, comme le reste
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, fist.and((c2, c) -> fightsOpponent(c2, c)));
                    ctx.restrictThisTurn(RestrictionKind.MUTES_OPPONENT_WHILE_BATTLING, fist.and((c2, c) -> fightsOpponent(c2, c)));
                }));
    }

    private static boolean fightsOpponent(EffectContext ctx, CardInstance c) {
        CardInstance a = ctx.attacker(), t = ctx.attackTarget();
        return a != null && t != null && (a == c && t.controller() != c.controller() || t == c && a.controller() != c.controller());
    }

    // ------------------------------------------------------------------ Starlight Junktion

    private static void starlightJunktion(CardScriptRegistry r) {
        card(r, 1003840L,
                on("activate", CARD_ACTIVATION),
                on("junktion#tribute", IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> ctx.source().isFaceUp() && !tunersToTribute(ctx).isEmpty())
                        .cost(Cost.choose("ygocraft.select.tribute", HsrdScriptsG::tunersToTribute, 1, (ctx, chosen) -> {
                            ctx.setCostValue(ctx.level(chosen.getFirst()));
                            ctx.tribute(chosen.getFirst());
                        }))
                        .resolve(ctx -> {
                            if (!ctx.source().isFaceUp() || ctx.source().zone() != ZoneType.FIELD_ZONE || !room(ctx)) return;
                            List<CardInstance> found = synchronsOtherThan(ctx, ctx.costValue());
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                            ctx.shuffleDeck(ctx.controller());
                        }),
                on("junktion#shuffle", TRIGGER).hardOncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.Summoned s) || s.player() != ctx.controller() || !s.type().isSpecial()
                                    || ctx.state().turnPlayer() == ctx.controller() || !ctx.source().isFaceUp()
                                    || ctx.source().zone() != ZoneType.FIELD_ZONE) return false;
                            CardInstance m = ctx.state().card(s.uid());
                            return m != null && m.data.isMonster() && m.data.monster().frame() == MonsterFrame.SYNCHRO
                                    && ctx.recentEvents().stream().anyMatch(x -> x instanceof DuelEvent.CardMoved mv && mv.uid() == s.uid()
                                    && mv.from() == ZoneType.EXTRA_DECK);
                        })
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField()))
                        .resolve(ctx -> {
                            if (ctx.source().zone() != ZoneType.FIELD_ZONE || !ctx.source().isFaceUp()) return;
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.shuffleIntoDeckOf(t, t.owner);
                        }));
    }

    /** « Synchron » du Deck d'un Niveau différent de {@code level}. */
    private static List<CardInstance> synchronsOtherThan(EffectContext ctx, int level) {
        return deck(ctx).stream().filter(c -> c.data.isMonster() && is(c, "Synchron") && ctx.level(c) != level
                && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> tunersToTribute(EffectContext ctx) {
        return monsters(ctx).stream().filter(c -> c.data.monster().isTuner() && ctx.level(c) > 0 && ctx.canBeTributed(c)
                && !synchronsOtherThan(ctx, ctx.level(c)).isEmpty()).toList();
    }

    // ------------------------------------------------------------------ Scrap-Iron Statue

    private static void scrapIronStatue(CardScriptRegistry r) {
        CardFilter junk = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster() && is(c, "Junk")
                && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE);
        card(r, 48497555L,
                on("activate", CARD_ACTIVATION).hardOncePerTurn()
                        .destroysSpellTraps(ctx -> true)
                        .condition(HsrdScriptsG::faceUpSpellTrapEffect)
                        .resolve(ctx -> {
                            var link = ctx.respondingTo();
                            if (link != null && link.source().zone().isOnField()) ctx.destroy(link.source());
                            if (ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE) ctx.setAgain(ctx.source());
                        }),
                on("grave_statue", TRIGGER).optional().hardOncePerTurn().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD
                                && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .condition(HsrdScriptsG::room)
                        .target(Targeting.exactly(1, junk))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && room(ctx)) ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                        }));
    }

    private static boolean faceUpSpellTrapEffect(EffectContext ctx) {
        var link = ctx.respondingTo();
        if (link == null || link.controller() != ctx.opponent() || link.effect().type() == CARD_ACTIVATION) return false;
        CardInstance c = link.source();
        // toute carte des Zones Magie/Piège (Pendule et Équipement compris) ou Terrain
        return (c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE) && c.isFaceUp() && c.controller() == ctx.opponent();
    }

    // ------------------------------------------------------------------ Stardust Warrior

    private static String warriorKey(EffectContext ctx) { return "stardustwarrior:" + ctx.source().uid + ":" + ctx.state().turnNumber(); }

    private static List<CardInstance> opponentSpecialSummoning(EffectContext ctx) {
        if (ctx.respondingTo() != null) return List.of();
        return ctx.beingSummoned().stream().filter(m -> m.controller() == ctx.opponent() && ctx.recentEvents().stream()
                .anyMatch(e -> e instanceof DuelEvent.Summoned s && s.uid() == m.uid && s.type().isSpecial())).toList();
    }

    private static List<CardInstance> warriorSynchros(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).extraDeck().stream().filter(c -> c.data.isMonster()
                && c.data.monster().frame() == MonsterFrame.SYNCHRO && is(c, "Warrior") && ctx.levelAtMost(c, 8)
                && ctx.canBeSpecialSummonedFromExtra(c)).toList();
    }

    private static void stardustWarrior(CardScriptRegistry r) {
        card(r, 74892653L,
                on("sw_negate", QUICK).threatensMonsters(EffectParts.MonsterThreat.NEGATED_MONSTER)
                        .condition(ctx -> up(ctx.source()) && !opponentSpecialSummoning(ctx).isEmpty())
                        .cost(Cost.tributeSelf())
                        .resolve(ctx -> {
                            opponentSpecialSummoning(ctx).forEach(ctx::negateSummon);
                            ctx.markUsedOncePerDuel(warriorKey(ctx));
                        }),
                on("grave_sw", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.usedOncePerDuel(warriorKey(ctx)))
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.GRAVEYARD && room(ctx))
                                ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                        }),
                on("sw_fallen", TRIGGER).optional().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> {
                            CardInstance self = ctx.source();
                            if (e instanceof DuelEvent.CardDestroyed d) return d.uid() == self.uid && d.byBattle();
                            return e instanceof DuelEvent.CardMoved m && m.uid() == self.uid && m.from() == ZoneType.MONSTER_ZONE
                                    && ctx.wasFaceUpWhenItLeftTheField(self) && ctx.controllerWhenItLeftTheField(self) == ctx.controller()
                                    && ctx.removedByOpponentEffect(self);
                        })
                        .condition(ctx -> !warriorSynchros(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = warriorSynchros(ctx);
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummonTreatedAsSynchro(c, ctx.choosePosition(c));
                        }));
    }

    // ------------------------------------------------------------------ Jet Warrior

    private static void jetWarrior(CardScriptRegistry r) {
        card(r, 286392L,
                on("jetw#bounce", TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.SYNCHRO)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.returnToHand(t);
                        }),
                on("grave_jetw#revive", IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !smallTributes(ctx).isEmpty()
                                && ctx.canBeSpecialSummoned(ctx.source(), BattlePosition.FACE_UP_DEFENSE))
                        .cost(Cost.choose("ygocraft.select.tribute", HsrdScriptsG::smallTributes, 1,
                                (ctx, chosen) -> ctx.tribute(chosen.getFirst())))
                        .resolve(ctx -> summonSelfBanished(ctx, BattlePosition.FACE_UP_DEFENSE)));
    }

    /** Monstres Sacrifiables de Niveau 2 ou moins (Sacrifice d'un des vôtres : une zone se libère). */
    private static List<CardInstance> smallTributes(EffectContext ctx) {
        return monsters(ctx).stream().filter(c -> c.data.monster().hasLevel() && ctx.levelAtMost(c, 2) && ctx.canBeTributed(c)
                && ctx.state().player(ctx.controller()).roomForMonster(1)).toList();
    }

    // ------------------------------------------------------------------ Accel Synchron

    private static List<CardInstance> synchronsToSend(EffectContext ctx) {
        return deck(ctx).stream().filter(c -> c.data.isMonster() && is(c, "Synchron") && c.data.monster().hasLevel()).toList();
    }

    private static List<CardInstance> synchronsBelow(EffectContext ctx) {
        return synchronsToSend(ctx).stream().filter(c -> ctx.level(c) < ctx.level(ctx.source())).toList();
    }

    private static EffectDefinition.Builder accelLevel(String key, int sign, java.util.function.Function<EffectContext, List<CardInstance>> pool) {
        return on(key, IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()) && !pool.apply(ctx).isEmpty())
                .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_graveyard", pool, 1, (ctx, chosen) -> {
                    ctx.setCostValue(ctx.level(chosen.getFirst()));
                    ctx.sendToGraveyard(chosen.getFirst());
                    ctx.shuffleDeck(ctx.controller());
                })))
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (up(self)) ctx.setCardCounter(self, EffectContext.LEVEL_COUNTER,
                            ctx.cardCounter(self, EffectContext.LEVEL_COUNTER) + sign * ctx.costValue());
                });
    }

    private static void accelSynchron(CardScriptRegistry r) {
        card(r, 37675907L,
                on("once_synchro", CONTINUOUS).restriction(RestrictionKind.SYNCHRO_SUMMON_ONCE_PER_TURN_BY_NAME, Filters.self()),
                accelLevel("accel#up", 1, HsrdScriptsG::synchronsToSend),
                accelLevel("accel#down", -1, HsrdScriptsG::synchronsBelow),
                com.ygocraft.cards.stbl.StblScriptsG.quickSynchro("accel_quick"));
    }

    // ------------------------------------------------------------------ Goyo Predator

    private static CardInstance victim(EffectContext ctx) {
        List<CardInstance> all = ctx.destroyedByBattleThisTurn(ctx.source());
        CardInstance v = all.isEmpty() ? null : all.getLast();
        return v != null && v.zone() == ZoneType.GRAVEYARD && ctx.controllerWhenItLeftTheField(v) == ctx.opponent() ? v : null;
    }

    private static void goyoPredator(CardScriptRegistry r) {
        card(r, 98637386L, on("goyo", TRIGGER).optional().hardOncePerTurn().specialSummons().allowedInDamageStep()
                .when((ctx, e) -> {
                    if (!(e instanceof DuelEvent.CardDestroyed d) || !d.byBattle()) return false;
                    CardInstance v = victim(ctx);
                    return v != null && v.uid == d.uid();
                })
                .condition(ctx -> victim(ctx) != null && room(ctx) && ctx.canBeSpecialSummoned(victim(ctx)))
                .resolve(ctx -> {
                    CardInstance v = victim(ctx);
                    if (v == null || !room(ctx) || !ctx.specialSummon(v, ctx.controller(), ctx.choosePosition(v))) return;
                    int uid = v.uid, life = v.incarnation();
                    ctx.restrictUntilEndOfTurn(RestrictionKind.HALVE_BATTLE_DAMAGE_DEALT, (c2, c) -> c.uid == uid && c.incarnation() == life,
                            Integer.MAX_VALUE);
                }));
    }

    // ------------------------------------------------------------------ Synchro Cracker

    private static List<CardInstance> weakerThan(EffectContext ctx, int originalAtk) {
        int atk = Math.max(0, originalAtk);
        return ctx.state().player(ctx.opponent()).monsters().stream().filter(c -> c.isFaceUp() && ctx.effectiveAtk(c) <= atk).toList();
    }

    private static void synchroCracker(CardScriptRegistry r) {
        card(r, 41097056L, on("cracker", CARD_ACTIVATION)
                .threatensMonsters(EffectParts.MonsterThreat.ANY_MONSTER)
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller()
                        && c.data.monster().frame() == MonsterFrame.SYNCHRO && !weakerThan(ctx, ctx.originalAtk(c)).isEmpty()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    int uid = t.uid, atk = ctx.originalAtk(t);
                    ctx.shuffleIntoDeckOf(t, t.owner);
                    CardInstance gone = ctx.state().card(uid);
                    if (gone == null || gone.zone() != ZoneType.EXTRA_DECK) return;
                    ctx.destroyAll(weakerThan(ctx, atk));
                }));
    }
}
