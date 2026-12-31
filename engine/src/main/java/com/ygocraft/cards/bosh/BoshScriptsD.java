package com.ygocraft.cards.bosh;

import static com.ygocraft.cards.core.CoreScriptsG.jump;
import static com.ygocraft.cards.core.CoreScriptsG.kaijuCost;
import static com.ygocraft.cards.core.CoreScriptsG.kaijuCounters;
import static com.ygocraft.cards.core.CoreScriptsG.kaijuProcedure;
import static com.ygocraft.cards.core.CoreScriptsG.onlyOneKaiju;
import static com.ygocraft.cards.core.CoreScriptsG.wreck;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/** Breakers of Shadow, lot D : Shiranui, Kozmo, Kaiju et cartes diverses (dont SDMP et YGLD). */
final class BoshScriptsD {
    private BoshScriptsD() {}

    private static final String SHIRANUI = "Shiranui", KOZMO = "Kozmo", KAIJU = "Kaiju";

    static void register(CardScriptRegistry r) {
        shiranui(r);
        kozmo(r);
        kaiju(r);
        others(r);
    }

    // ------------------------------------------------------------------ Shiranui

    private static void shiranui(CardScriptRegistry r) {
        // Shiranui Spectralsword — Cimetière : bannissez-la avec 1 Zombie non-Syntoniseur, Invoquez 1 Synchro Zombie (Niveaux additionnés).
        add(r, 36630403L, on("grave_spectral", IGNITION).hardOncePerTurn().specialSummons()
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard()
                        && !ctx.sentToGraveyardThisTurn(ctx.source()))
                .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                        && c.data.isMonster() && zombie(ctx, c) && !ctx.isTuner(c) && ctx.level(c) > 0
                        && !synchros(ctx, ctx.level(c) + ctx.level(ctx.source())).isEmpty()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0), self = ctx.source();
                    if (self.zone() != ZoneType.GRAVEYARD || !ctx.isStillValidTarget(t) || !ctx.canBanishFromGraveyard()) return;
                    List<CardInstance> found = synchros(ctx, ctx.level(t) + ctx.level(self));
                    CardInstance s = found.isEmpty() ? null : ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    BattlePosition pos = s == null ? null : ctx.choosePosition(s);
                    ctx.banish(self);
                    ctx.banish(t);
                    if (s != null && self.zone() == ZoneType.BANISHED && t.zone() == ZoneType.BANISHED) ctx.specialSummonFromExtra(s, pos);
                }));

        // Shiranui Smith
        add(r, 62038047L,
                on("smith_search", TRIGGER).optional().hardOncePerTurn()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.type() == SummonType.SYNCHRO
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.zoneWhenItLeftTheField(ctx.source()) == ZoneType.MONSTER_ZONE
                                && ctx.state().card(s.uid()) != null
                                && ctx.synchroMaterialsInGraveyard(ctx.state().card(s.uid())).contains(ctx.source()))
                        .condition(ctx -> !smithCards(ctx).isEmpty())
                        .resolve(ctx -> search(ctx, smithCards(ctx))),
                banished("smith_guard").resolve(ctx -> ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE,
                        (c2, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == c2.controller() && c2.race(c) == MonsterRace.ZOMBIE)));

        // Shiranui Spiritmaster
        add(r, 99423156L,
                on("master_call", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().usesNormalSummon()
                                && s.type() != SummonType.SET)
                        .condition(ctx -> room(ctx) && !masterCalls(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = masterCalls(ctx);
                            if (found.isEmpty() || !room(ctx)) return;
                            CardInstance m = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            if (ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m))) ctx.banishWhenItLeaves(ctx.state().card(m.uid));
                        }),
                banished("master_break").hardOncePerTurn().destroysTargets().destroysSpellTraps(ctx -> true)
                        .threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.isFaceUp() && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.destroy(t);
                        }));

        // Shiranui Samurai — +600 ATK et, après le calcul des dommages, bannit le monstre qui l'a combattu (jusqu'à la fin du tour).
        add(r, 35818851L,
                on("samurai_boost", QUICK).hardOncePerTurn().allowedInDamageStep()
                        .condition(ctx -> up(ctx.source()) && ctx.damageNotYetCalculated() && ctx.canBanishFromGraveyard())
                        .cost(Cost.banishing(Cost.choose("ygocraft.select.banish_cost", ctx -> me(ctx).graveyard().stream()
                                .filter(c -> c.data.isMonster() && zombie(ctx, c)).toList(), 1, (ctx, l) -> ctx.banish(l.getFirst()))))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (!up(self)) return;
                            ctx.modifyStatsUntil(self, 600, 0, EffectContext.Until.END_OF_TURN);
                            ctx.setCardCounter(self, "samurai", ctx.state().turnNumber());
                            if (ctx.state().battleStep() == BattleStep.DAMAGE) rememberFoe(ctx);
                        }),
                on("samurai_battled", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.PhaseChanged p) || p.step() != BattleStep.DAMAGE || p.timing() == null
                            || !up(ctx.source()) || ctx.cardCounter(ctx.source(), "samurai") != ctx.state().turnNumber()) return;
                    if (ctx.damageNotYetCalculated()) rememberFoe(ctx);
                    else if (p.timing() == DamageStepTiming.DESTRUCTION_PENDING || p.timing() == DamageStepTiming.AFTER_CALCULATION) {
                        int uid = ctx.cardCounter(ctx.source(), "samurai_foe") - 1;
                        ctx.setCardCounter(ctx.source(), "samurai_foe", 0);
                        CardInstance foe = uid < 0 ? null : ctx.state().card(uid);
                        if (foe != null && foe.zone() == ZoneType.MONSTER_ZONE && ctx.canBanish()) ctx.banish(foe);
                    }
                }),
                banished("samurai_recover").hardOncePerTurn()
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && shiranui(c) && !Filters.hasName(c, "Shiranui Samurai")))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.returnToHand(t);
                        }));

        // Shiranui Samuraisaga
        add(r, 57288064L,
                oncePerTurnSummon(),
                on("samuraisaga", QUICK).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> myBanishedZombie(ctx, c) && !defendable(ctx, atk(c)).isEmpty()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t)) return;
                            int limit = atk(t);
                            ctx.shuffleIntoDeckOf(t, t.owner);
                            CardInstance now = ctx.state().card(t.uid);
                            if (now != null && now.zone() == ZoneType.BANISHED) return;
                            defendable(ctx, limit).forEach(m -> ctx.changePosition(m, BattlePosition.FACE_UP_DEFENSE));
                        }),
                banished("saga_weaken")
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && up(t)) ctx.modifyStats(t, -500, 0);
                        }));

        // Shiranui Shogunsaga
        add(r, 83283063L,
                oncePerTurnSummon(),
                on("shogun_boost", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial())
                        .condition(ctx -> ctx.canBanishFromGraveyard())
                        .cost(Cost.banishing(Cost.choose("ygocraft.select.banish_cost", ctx -> me(ctx).graveyard().stream()
                                .filter(c -> c.data.isMonster() && zombie(ctx, c) && atk(c) > 0).toList(), 1, (ctx, l) -> {
                            ctx.setCostValue(atk(l.getFirst()));
                            ctx.banish(l.getFirst());
                        })))
                        .resolve(ctx -> {
                            if (up(ctx.source())) ctx.modifyStatsUntil(ctx.source(), ctx.costValue(), 0, EffectContext.Until.END_OF_TURN);
                        }),
                on("shogun_return", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.zoneWhenItLeftTheField(ctx.source()) == ZoneType.MONSTER_ZONE)
                        .target(Targeting.exactly(1, (ctx, c) -> myBanishedZombie(ctx, c) && c.data.monster().def() == 0))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.sendToGraveyard(t);
                        }));

        // Shiranui Style Synthesis
        add(r, 40005099L,
                on("activate", CARD_ACTIVATION).hardOncePerTurn(),
                synthesis("synth_revive").specialSummons()
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && zombie(ctx, c) && c.data.monster().def() == 0 && ctx.canBeSpecialSummoned(c))
                                .chosenAfterCost())
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (fieldSpell(ctx.source()) && ctx.isStillValidTarget(t) && room(ctx))
                                ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }),
                synthesis("synth_return")
                        .target(Targeting.exactly(1, (ctx, c) -> myBanishedZombie(ctx, c) && c.data.monster().def() == 0).chosenAfterCost())
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (fieldSpell(ctx.source()) && ctx.isStillValidTarget(t)) ctx.sendToGraveyard(t);
                        }));

        // Shiranui Style Swallow's Slash
        add(r, 4333086L, on("activate", CARD_ACTIVATION).hardOncePerTurn().destroysTargets().destroysSpellTraps(ctx -> true)
                .threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .condition(ctx -> ctx.canBanish() && !deckShiranui(ctx).isEmpty())
                .cost(Cost.choose("ygocraft.select.tribute", ctx -> me(ctx).monsters().stream()
                        .filter(m -> zombie(ctx, m) && leftToTarget(ctx, m) >= 2).toList(), 1, (ctx, l) -> ctx.tribute(l.getFirst())))
                .target(new Targeting(2, 2, (ctx, c) -> c.zone().isOnField() && c != ctx.source()).chosenAfterCost())
                .resolve(ctx -> {
                    List<CardInstance> t = ctx.targets().stream().filter(ctx::isStillValidTarget).toList();
                    if (t.isEmpty()) return;
                    List<Integer> before = t.stream().map(CardInstance::incarnation).toList();
                    ctx.destroyAll(t);
                    boolean destroyed = java.util.stream.IntStream.range(0, t.size())
                            .anyMatch(i -> !t.get(i).zone().isOnField() || t.get(i).incarnation() != before.get(i));
                    List<CardInstance> found = deckShiranui(ctx);
                    if (!destroyed || found.isEmpty() || !ctx.canBanish()) return;
                    CardInstance pick = ctx.select("ygocraft.select.banish_from_deck", found, 1, 1).getFirst();
                    ctx.then();
                    ctx.banish(pick);
                }));
    }

    /** « If this card is banished: You can … » (face recto). */
    private static EffectDefinition.Builder banished(String key) {
        return on(key, TRIGGER).optional().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.BANISHED
                        && ctx.source().zone() == ZoneType.BANISHED && ctx.source().isFaceUp());
    }

    private static EffectDefinition.Builder oncePerTurnSummon() {
        return rule("once", RestrictionKind.SPECIAL_SUMMON_ONCE_PER_TURN_BY_NAME, (ctx, c) -> false);
    }

    /** « Once per turn, if you control no monsters: send 1 card from your hand to the GY, then… » (1 des 2 effets par tour). */
    private static EffectDefinition.Builder synthesis(String key) {
        return on(key, IGNITION)
                .condition(ctx -> fieldSpell(ctx.source()) && me(ctx).monsters().isEmpty() && !ctx.usedThisTurn("synth"))
                .cost(Cost.sending(Cost.choose("ygocraft.select.send_cost", ctx -> me(ctx).hand(), 1, (ctx, l) -> {
                    ctx.markUsedThisTurn("synth");
                    ctx.sendToGraveyard(l.getFirst());
                })));
    }

    private static void rememberFoe(EffectContext ctx) {
        CardInstance foe = ctx.attacker() == ctx.source() ? ctx.attackTarget()
                : ctx.attackTarget() == ctx.source() ? ctx.attacker() : null;
        if (foe != null) ctx.setCardCounter(ctx.source(), "samurai_foe", foe.uid + 1);
    }

    private static List<CardInstance> synchros(EffectContext ctx, int level) {
        return me(ctx).extraDeck().stream().filter(c -> c.data.isMonster() && c.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.SYNCHRO && zombie(ctx, c)
                && c.data.monster().level() == level && ctx.canBeSpecialSummonedFromExtra(c)).toList();
    }

    private static List<CardInstance> smithCards(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> shiranui(c) && !Filters.hasName(c, "Shiranui Smith")).toList();
    }

    private static List<CardInstance> masterCalls(EffectContext ctx) {
        List<CardInstance> all = new ArrayList<>(me(ctx).hand());
        all.addAll(me(ctx).graveyard());
        return all.stream().filter(c -> c.data.isMonster() && shiranui(c) && !Filters.hasName(c, "Shiranui Spiritmaster")
                && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static boolean myBanishedZombie(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.BANISHED && c.owner == ctx.controller() && c.isFaceUp() && c.data.isMonster() && zombie(ctx, c);
    }

    /** Monstres adverses en Position d'Attaque dont l'ATK est au plus {@code limit}. */
    private static List<CardInstance> defendable(EffectContext ctx, int limit) {
        return ctx.state().player(ctx.opponent()).monsters().stream()
                .filter(c -> c.position() == BattlePosition.FACE_UP_ATTACK && ctx.effectiveAtk(c) <= limit).toList();
    }

    private static int atk(CardInstance c) { return c.data.isMonster() ? Math.max(0, c.data.monster().atk()) : 0; }

    /** Cartes du Terrain ciblables si {@code tribute} est Sacrifié (ses Équipements partent avec lui). */
    private static long leftToTarget(EffectContext ctx, CardInstance tribute) {
        return ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c != ctx.source() && c != tribute
                && ctx.equippedMonster(c) != tribute).count();
    }

    private static List<CardInstance> deckShiranui(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && shiranui(c)).toList();
    }

    // ------------------------------------------------------------------ Kozmo

    private static void kozmo(CardScriptRegistry r) {
        // Kozmo Tincan
        add(r, 64280356L, jump("tin_jump", 2),
                on("tin_reveal", TRIGGER).optional().oncePerTurn()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && p.step() == null
                                && p.timing() == null && up(ctx.source()))
                        .condition(ctx -> kozmoNames(ctx) >= 3)
                        .cost(Cost.payLp(500))
                        .resolve(ctx -> {
                            if (kozmoNames(ctx) < 3) return;
                            List<CardInstance> shown = new ArrayList<>();
                            for (int i = 0; i < 3; i++) {
                                var names = shown.stream().map(c -> c.data.name()).collect(Collectors.toSet());
                                List<CardInstance> pool = me(ctx).deck().stream()
                                        .filter(c -> Filters.isArchetype(c, KOZMO) && !names.contains(c.data.name())).toList();
                                shown.add(ctx.select("ygocraft.select.reveal", pool, 1, 1).getFirst());
                            }
                            shown.forEach(ctx::reveal);
                            CardInstance picked = ctx.randomOf(shown);
                            ctx.returnToHand(picked);
                            shown.stream().filter(c -> c != picked).forEach(ctx::sendToGraveyard);
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Kozmo Soartroopers
        add(r, 1274455L, jump("soar_jump", 4),
                on("soar_revive", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && room(ctx))
                        .cost(Cost.payLp(1000))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && ctx.race(c) == MonsterRace.PSYCHIC && Filters.isArchetype(c, KOZMO)
                                && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && room(ctx)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }));

        // Kozmo Delta Shuttle
        add(r, 37679169L,
                on("delta_shrink", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.sending(Cost.choose("ygocraft.select.send_cost", ctx -> me(ctx).deck().stream()
                                .filter(c -> c.data.isMonster() && Filters.isArchetype(c, KOZMO)).toList(), 1, (ctx, l) -> {
                            ctx.setCostValue(l.getFirst().data.monster().level());
                            ctx.sendToGraveyard(l.getFirst());
                        })))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            int n = ctx.costValue() * 100;
                            if (ctx.isStillValidTarget(t) && up(t)) ctx.modifyStats(t, -n, -n);
                        }),
                wreck("grave_delta", 4));

        // Kozmo Dark Eclipser
        add(r, 64063868L,
                rule("veil", RestrictionKind.CANNOT_BE_TARGETED_BY_OPPONENT, Filters.self()),
                on("eclipse_negate", QUICK).allowedInDamageStep()
                        .condition(ctx -> up(ctx.source()) && MrdScripts.cardActivationBelow(ctx, false, true) && ctx.canBanishFromGraveyard())
                        .cost(Cost.banishing(Cost.choose("ygocraft.select.banish_cost", ctx -> me(ctx).graveyard().stream()
                                .filter(c -> c.data.isMonster() && Filters.isArchetype(c, KOZMO)).toList(), 1, (ctx, l) -> ctx.banish(l.getFirst()))))
                        .resolve(ctx -> ctx.negateActivation(ctx.respondingTo())),
                on("grave_eclipse", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard() && !eclipseCards(ctx).isEmpty())
                        .cost(Cost.banishing(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD, ctx -> ctx.banish(ctx.source()))))
                        .resolve(ctx -> search(ctx, eclipseCards(ctx))));

        // Kozmojo
        add(r, 90452877L, on("activate", CARD_ACTIVATION).hardOncePerTurn().destroysTargets()
                .threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .condition(ctx -> ctx.canBanish() && !opponentBanishable(ctx).isEmpty())
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && Filters.isArchetype(c, KOZMO)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    int life = t.incarnation();
                    ctx.destroy(t);
                    if (t.zone() == ZoneType.MONSTER_ZONE && t.incarnation() == life) return;
                    List<CardInstance> found = opponentBanishable(ctx);
                    if (!found.isEmpty() && ctx.canBanish())
                        ctx.banish(ctx.select("ygocraft.select.banish_opponent_card", found, 1, 1).getFirst());
                }));
    }

    private static long kozmoNames(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> Filters.isArchetype(c, KOZMO)).map(c -> c.data.name()).distinct().count();
    }

    private static List<CardInstance> eclipseCards(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, KOZMO) && c.data.monster().level() <= 8).toList();
    }

    private static List<CardInstance> opponentBanishable(EffectContext ctx) {
        PlayerState foe = ctx.state().player(ctx.opponent());
        List<CardInstance> all = new ArrayList<>(ctx.state().allCards().stream()
                .filter(c -> c.zone().isOnField() && c.controller() == ctx.opponent()).toList());
        all.addAll(foe.graveyard());
        return all;
    }

    // ------------------------------------------------------------------ Kaiju

    private static void kaiju(CardScriptRegistry r) {
        // Gadarla, the Mystery Dust Kaiju
        add(r, 36956512L, kaijuProcedure(), onlyOneKaiju(),
                on("gadarla_halve", QUICK).oncePerTurn().allowedInDamageStep()
                        .condition(ctx -> up(ctx.source()) && ctx.damageNotYetCalculated() && kaijuCounters(ctx) >= 3
                                && !otherFaceUp(ctx).isEmpty())
                        .cost(kaijuCost(3, ctx -> { }))
                        .resolve(ctx -> otherFaceUp(ctx).forEach(m -> {
                            boolean link = m.data.monster().isLink();
                            int atk = ctx.effectiveAtk(m), def = link ? 0 : ctx.effectiveDef(m);
                            ctx.setFinalAtk(m, (atk + 1) / 2);
                            if (!link) ctx.setFinalDef(m, (def + 1) / 2);
                        })));

        // Jizukiru, the Star Destroying Kaiju
        add(r, 63941210L, kaijuProcedure(), onlyOneKaiju(),
                on("jizukiru_negate", QUICK).allowedInDamageStep().destroysSpellTraps(ctx -> true).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .condition(ctx -> up(ctx.source()) && ctx.respondingTo() != null && ctx.respondingTo().targetUids().size() == 1
                                && kaijuCounters(ctx) >= 3)
                        .cost(kaijuCost(3, ctx -> { }))
                        .resolve(ctx -> {
                            var link = ctx.respondingTo();
                            if (link == null || !ctx.negateEffect(link)) return;
                            List<CardInstance> field = ctx.state().allCards().stream().filter(c -> c.zone().isOnField()).toList();
                            List<CardInstance> pick = ctx.select("ygocraft.select.destroy_optional", field, 0, 1);
                            if (!pick.isEmpty()) ctx.destroy(pick.getFirst());
                        }));

        // Interrupted Kaiju Slumber
        add(r, 99330325L,
                on("activate", CARD_ACTIVATION).hardOncePerTurn().specialSummons().destroysSpellTraps(ctx -> false)
                        .threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .condition(ctx -> !ctx.state().monstersOnField().isEmpty() && kaijuPair(ctx))
                        .resolve(ctx -> {
                            ctx.destroyAll(List.copyOf(ctx.state().monstersOnField()));
                            if (!kaijuPair(ctx) || !room(ctx) || !ctx.state().player(ctx.opponent()).roomForMonster(0)) return;
                            List<CardInstance> mineChoices = kaijuFor(ctx, ctx.controller()).stream()
                                    .filter(c -> kaijuFor(ctx, ctx.opponent()).stream().anyMatch(o -> !o.data.name().equals(c.data.name()))).toList();
                            CardInstance mine = ctx.select("ygocraft.select.special_summon", mineChoices, 1, 1).getFirst();
                            CardInstance theirs = ctx.select("ygocraft.select.special_summon", kaijuFor(ctx, ctx.opponent()).stream()
                                    .filter(o -> !o.data.name().equals(mine.data.name())).toList(), 1, 1).getFirst();
                            ctx.then();
                            if (ctx.specialSummon(mine, ctx.controller(), BattlePosition.FACE_UP_ATTACK)) slumber(ctx, mine.uid);
                            if (ctx.specialSummon(theirs, ctx.opponent(), BattlePosition.FACE_UP_ATTACK)) slumber(ctx, theirs.uid);
                        }),
                on("grave_slumber", IGNITION)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !ctx.sentToGraveyardThisTurn(ctx.source())
                                && ctx.canBanishFromGraveyard() && !deckKaiju(ctx).isEmpty())
                        .cost(Cost.banishing(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD, ctx -> ctx.banish(ctx.source()))))
                        .resolve(ctx -> search(ctx, deckKaiju(ctx))));
    }

    private static List<CardInstance> otherFaceUp(EffectContext ctx) {
        return ctx.state().monstersOnField().stream().filter(c -> c != ctx.source() && c.isFaceUp()).toList();
    }

    private static List<CardInstance> deckKaiju(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, KAIJU)).toList();
    }

    private static List<CardInstance> kaijuFor(EffectContext ctx, int player) {
        return deckKaiju(ctx).stream().filter(c -> ctx.canBeSpecialSummonedBy(c, player, BattlePosition.FACE_UP_ATTACK)).toList();
    }

    private static boolean kaijuPair(EffectContext ctx) {
        return kaijuFor(ctx, ctx.controller()).stream()
                .anyMatch(a -> kaijuFor(ctx, ctx.opponent()).stream().anyMatch(b -> !a.data.name().equals(b.data.name())));
    }

    /** « They cannot change their battle positions, and must attack, if able » : tant que ce monstre-là reste. */
    private static void slumber(EffectContext ctx, int uid) {
        CardInstance m = ctx.state().card(uid);
        int life = m.incarnation();
        CardFilter it = (c2, c) -> c.uid == uid && c.incarnation() == life;
        ctx.restrictUntilEndOfTurn(RestrictionKind.CANNOT_CHANGE_POSITION, it, Integer.MAX_VALUE);
        ctx.restrictUntilEndOfTurn(RestrictionKind.MUST_ATTACK, it, Integer.MAX_VALUE);
    }

    // ------------------------------------------------------------------ divers

    private static void others(CardScriptRegistry r) {
        // Dragonpit Magician (SDMP). « Magician » = 魔術師 : Tuning Magician (マジシャン) n'en est pas.
        add(r, 51531505L, on("pend_pit", IGNITION).oncePerTurn().destroysTargets().destroysSpellTraps(ctx -> true)
                .condition(ctx -> me(ctx).pendulumScales().contains(ctx.source()) && me(ctx).pendulumScales().stream()
                        .anyMatch(c -> c != ctx.source() && Filters.isArchetype(c, "Magician") && !Filters.hasName(c, "Tuning Magician")))
                .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> me(ctx).hand().stream().filter(CardInstance::isPendulumCard).toList(),
                        1, (ctx, l) -> ctx.discard(l.getFirst())))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.zone() != ZoneType.MONSTER_ZONE))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (me(ctx).pendulumScales().contains(ctx.source()) && ctx.isStillValidTarget(t)) ctx.destroy(t);
                }));

        // Guiding Ariadne
        add(r, 98301564L,
                rule("pend_ariadne", RestrictionKind.ACTIVATION_COSTS_WAIVED, (ctx, c) -> c.controller() == ctx.controller()
                        && c.data.isTrap() && c.data.trapType() == com.ygocraft.engine.card.TrapType.COUNTER),
                on("ariadne_search", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid)
                        .condition(ctx -> ctx.source().zone() != ZoneType.DECK && counterTraps(ctx).size() >= 3)
                        .resolve(ctx -> {
                            if (counterTraps(ctx).size() < 3) return;
                            List<CardInstance> shown = ctx.select("ygocraft.select.reveal_cards", counterTraps(ctx), 3, 3);
                            shown.forEach(ctx::reveal);
                            CardInstance pick = ctx.selectRevealed(ctx.opponent(), "ygocraft.select.add_to_hand", shown, 1, 1).getFirst();
                            ctx.returnToHand(pick);
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Dragon's Bind
        add(r, 16278116L,
                on("activate", CARD_ACTIVATION)
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller()
                                && ctx.race(c) == MonsterRace.DRAGON && ctx.effectiveAtk(c) <= 2500 && !c.data.monster().isLink() && ctx.effectiveDef(c) <= 2500))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && up(t) && ctx.source().zone().isOnField()) {
                                ctx.setCardCounter(ctx.source(), "bound", t.uid);
                                ctx.setCardCounter(ctx.source(), "bound_inc", t.incarnation() + 1);
                            }
                        }),
                rule("bind_lock", RestrictionKind.SPECIAL_SUMMON_BLOCKED, (ctx, c) -> {
                    CardInstance m = boundMonster(ctx);
                    return m != null && c.data.isMonster() && c.data.monster().atk() >= 0 && c.data.monster().atk() <= ctx.originalAtk(m);
                }),
                on("bind_break", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.CardMoved mv && mv.from().isOnField() && !mv.to().isOnField()
                            && mv.uid() == ctx.cardCounter(ctx.source(), "bound") && ctx.cardCounter(ctx.source(), "bound_inc") > 0
                            && ctx.source().zone().isOnField() && ctx.source().isFaceUp()) ctx.destroy(ctx.source());
                }));

        // Electromagnetic Turtle (YGLD)
        add(r, 34710660L, on("grave_turtle", QUICK)
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.state().turnPlayer() == ctx.opponent()
                        && ctx.state().phase() == Phase.BATTLE && !ctx.usedOncePerDuel("turtle") && ctx.canBanishFromGraveyard())
                .cost(Cost.banishing(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !ctx.usedOncePerDuel("turtle"), ctx -> {
                    ctx.markUsedOncePerDuel("turtle");
                    ctx.banish(ctx.source());
                })))
                .resolve(EffectContext::endBattlePhase));
    }

    private static CardInstance boundMonster(EffectContext ctx) {
        if (!ctx.source().zone().isOnField() || !ctx.source().isFaceUp()) return null;
        CardInstance m = ctx.state().card(ctx.cardCounter(ctx.source(), "bound"));
        return m != null && m.zone() == ZoneType.MONSTER_ZONE && m.incarnation() + 1 == ctx.cardCounter(ctx.source(), "bound_inc") ? m : null;
    }

    private static List<CardInstance> counterTraps(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isTrap() && c.data.trapType() == com.ygocraft.engine.card.TrapType.COUNTER).toList();
    }

    // ------------------------------------------------------------------ outils

    private static void search(EffectContext ctx, List<CardInstance> found) {
        if (found.isEmpty()) return;
        CardInstance pick = ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
        ctx.reveal(pick);
        ctx.returnToHand(pick);
        ctx.shuffleDeck(ctx.controller());
    }

    private static boolean shiranui(CardInstance c) { return Filters.isArchetype(c, SHIRANUI); }

    private static boolean zombie(EffectContext ctx, CardInstance c) { return c.data.isMonster() && ctx.race(c) == MonsterRace.ZOMBIE; }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean room(EffectContext ctx) { return me(ctx).roomForMonster(0); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean fieldSpell(CardInstance c) { return c.zone() == ZoneType.FIELD_ZONE && c.isFaceUp(); }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) {
        return on(key, CONTINUOUS).restriction(kind, f);
    }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }
}
