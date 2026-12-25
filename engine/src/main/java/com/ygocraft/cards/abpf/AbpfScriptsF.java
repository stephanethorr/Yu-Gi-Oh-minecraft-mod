package com.ygocraft.cards.abpf;

import com.ygocraft.cards.crv.CrvScriptsE;
import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mfc.MfcScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.EventListener;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.StatAura;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Absolute Powerforce, lot F : Machines, Unions, Équipements. */
final class AbpfScriptsF {
    private AbpfScriptsF() {}

    static void register(CardScriptRegistry r) {
        cycleCards(r);
        gearCards(r);
    }

    private static void cycleCards(CardScriptRegistry r) {
        // Bicular / Tricular — détruit au combat : Invoque le « cycle » suivant de la main ou du Deck.
        r.register(SimpleScript.of(83392426L, nextCycle("Unicycular")));
        r.register(SimpleScript.of(20797524L, nextCycle("Bicular")));
        // Shreddder — 1 Machine de la main au Cimetière : détruit 1 monstre adverse de Niveau inférieur ou égal.
        r.register(SimpleScript.of(3603242L, EffectDefinition.builder("shred", IGNITION).oncePerTurn().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .condition(ctx -> handMachines(ctx).stream().anyMatch(m -> ctx.state().player(ctx.opponent()).monsters().stream()
                        .anyMatch(t -> t.isFaceUp() && ctx.level(t) >= 1 && ctx.levelAtMost(t, ctx.level(m)))))
                .cost(Cost.chooseSet("ygocraft.select.send_to_graveyard", AbpfScriptsF::handMachines, 1, ctx -> true,
                        (ctx, chosen) -> ctx.state().player(ctx.opponent()).monsters().stream()
                                .anyMatch(t -> t.isFaceUp() && ctx.level(t) >= 1 && ctx.levelAtMost(t, ctx.level(chosen.getFirst()))),
                        (ctx, chosen) -> {
                            ctx.setCostValue(ctx.level(chosen.getFirst()));
                            ctx.sendToGraveyard(chosen.getFirst());
                        }))
                .target(new Targeting(1, 1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent() && c.isFaceUp()
                        && ctx.level(c) >= 1 && ctx.levelAtMost(c, (ctx.costValue() > 0 ? ctx.costValue() : 99)), null, true, null))   // 99 : avant le coût
                .resolve(ctx -> {
                    if (!ctx.targets().isEmpty() && ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0));
                }).build()));
        // Cyber Dragon Zwei — +300 en attaquant un monstre ; montre 1 Magie : devient « Cyber Dragon » (et au Cimetière).
        r.register(SimpleScript.of(5373478L,
                EffectDefinition.builder("charge", CONTINUOUS).scalingAura(Filters.self(),
                        ctx -> ctx.state().damageTiming() != null && ctx.attacker() == ctx.source() && ctx.attackTarget() != null ? 300 : 0,
                        ctx -> 0).build(),
                EffectDefinition.builder("reveal", IGNITION).oncePerTurn()
                        .cost(Cost.choose("ygocraft.select.reveal",
                                ctx -> ctx.state().player(ctx.controller()).hand().stream().filter(c -> c.data.isSpell()).toList(), 1,
                                (ctx, chosen) -> ctx.reveal(chosen.getFirst())))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (self.zone() == ZoneType.MONSTER_ZONE && self.isFaceUp()) ctx.renameThisTurn(self, "Cyber Dragon");
                        }).build()));
        // Oilman — Union Machine ; le monstre équipé qui détruit au combat fait piocher.
        r.register(new SimpleScript(31768112L, MfcScripts.union(Filters.faceUpMonster().and(Filters.race(MonsterRace.MACHINE)), 0, 0,
                false, true, EffectDefinition.builder("fuel", TRIGGER).drawsCards()
                        .when((ctx, e) -> killedBy(ctx, e, ctx.unionHolder(ctx.source())))
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)).build())));
        // Shield Wing — deux fois par tour, pas détruit au combat.
        r.register(SimpleScript.of(28859794L, EffectDefinition.builder("shield", CONTINUOUS)
                .restriction(RestrictionKind.TWICE_PER_TURN_BATTLE_INDESTRUCTIBLE, Filters.self()).build()));
    }

    private static void gearCards(CardScriptRegistry r) {
        // Rocket Pilder — non détruit en attaquant ; l'attaquée perd l'ATK de l'attaquant jusqu'à la End Phase.
        r.register(SimpleScript.of(27863269L,
                MrdScripts.equipActivation(Filters.faceUpMonster(), 0, 0),
                EffectDefinition.builder("armor", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE,
                        (ctx, c) -> c == ctx.equippedMonster(ctx.source()) && ctx.attacker() == c).build(),
                EffectDefinition.builder("aim", CONTINUOUS).onEvent(EventListener.evenIfNegated((ctx, e) -> {
                    if (e instanceof DuelEvent.AttackDeclared a) {
                        CardInstance m = ctx.equippedMonster(ctx.source());
                        ctx.setCardCounter(ctx.source(), "pilder", m != null && a.attackerUid() == m.uid ? Math.max(a.targetUid(), 0) : 0);
                    }
                })).build(),
                EffectDefinition.builder("blast", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.AFTER_CALCULATION
                                && pilderTarget(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance foe = pilderTarget(ctx), m = ctx.equippedMonster(ctx.source());
                            ctx.setCardCounter(ctx.source(), "pilder", 0);
                            if (foe != null && m != null) ctx.modifyStatsUntil(foe, -ctx.effectiveAtk(m), 0, EffectContext.Until.END_OF_TURN);
                        }).build()));
        // Break! Draw! — Machine seulement ; détruit au combat → pioche 1 ; détruite à votre 3e End Phase.
        CardFilter machine = Filters.faceUpMonster().and(Filters.race(MonsterRace.MACHINE));
        r.register(SimpleScript.of(63851864L,
                EffectDefinition.builder("activate", CARD_ACTIVATION).target(Targeting.exactly(1, machine))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                            ctx.equip(ctx.source(), t, 0, 0);
                            int first = ctx.state().turnNumber() + (ctx.state().turnPlayer() == ctx.controller() ? 0 : 1);
                            int inc = ctx.source().incarnation();
                            ctx.atEndPhaseOfTurn(first + 4, c2 -> {
                                if (c2.source().zone() == ZoneType.SPELL_TRAP_ZONE && c2.source().incarnation() == inc) c2.destroy(c2.source());
                            });
                        }).build(),
                LobScripts.equipOnlyTo(Filters.race(MonsterRace.MACHINE)),
                EffectDefinition.builder("break_draw", TRIGGER).drawsCards()
                        .when((ctx, e) -> killedBy(ctx, e, ctx.equippedMonster(ctx.source()))
                                && ctx.state().card(((DuelEvent.CardDestroyed) e).uid()) != null
                                && ctx.state().card(((DuelEvent.CardDestroyed) e).uid()).zone() == ZoneType.GRAVEYARD)
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)).build()));
        // Power Pickaxe — bannit 1 monstre du Cimetière adverse (Niveau ≤ celui du porteur) : +500 ATK jusqu'à la End Phase.
        r.register(SimpleScript.of(90246973L,
                MrdScripts.equipActivation(Filters.faceUpMonster(), 0, 0),
                EffectDefinition.builder("mine", IGNITION).oncePerTurn()
                        .condition(ctx -> ctx.equippedMonster(ctx.source()) != null && ctx.canBanishFromGraveyard())
                        .target(Targeting.exactly(1, (ctx, c) -> {
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            return m != null && c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.opponent() && c.data.isMonster()
                                    && ctx.level(c) >= 1 && ctx.levelAtMost(c, ctx.level(m));
                        }))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0), m = ctx.equippedMonster(ctx.source());
                            if (!ctx.isStillValidTarget(t) || !ctx.canBanishFromGraveyard()) return;
                            ctx.banish(t);
                            if (m != null) ctx.modifyStatsUntil(m, 500, 0, EffectContext.Until.END_OF_TURN);
                        }).build()));
        // Machine Assembly Line — +200 ATK aux Machines ; 2 compteurs par destruction ; s'envoie pour ramener une Machine.
        r.register(SimpleScript.of(25518020L,
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("boost", CONTINUOUS).aura(new StatAura(machine, 200, 0)).build(),
                EffectDefinition.builder("junk", CONTINUOUS).onEvent(EventListener.batch((ctx, events) -> {
                    // shortcut: un Jeton Machine détruit n'est pas compté (la carte n'existe plus)
                    if (events.stream().anyMatch(e -> e instanceof DuelEvent.CardDestroyed d && wreckedMachine(ctx, d.uid(), events)))
                        ctx.setCardCounter(ctx.source(), CrvScriptsE.COUNTER, ctx.cardCounter(ctx.source(), CrvScriptsE.COUNTER) + 2);
                })).build(),
                EffectDefinition.builder("assemble", IGNITION).specialSummons()
                        .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                        .cost(Cost.of(ctx -> ctx.cardCounter(ctx.source(), CrvScriptsE.COUNTER) > 0, ctx -> {
                            ctx.setCostValue(ctx.cardCounter(ctx.source(), CrvScriptsE.COUNTER));
                            ctx.sendToGraveyard(ctx.source());
                        }))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && ctx.race(c) == MonsterRace.MACHINE && ctx.level(c) >= 1
                                && ctx.levelAtMost(c, junk(ctx)) && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                                ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }).build()));
        // Machine King - 3000 B.C. — Piège-Monstre ; pas d'autre Invocation ce tour ; Sacrifie 1 Machine : gagne son ATK.
        MonsterData king = new MonsterData(MonsterFrame.EFFECT, Set.of(), Attribute.EARTH, MonsterRace.MACHINE, 4, 1000, 1000);
        r.register(SimpleScript.of(70406920L,
                EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                        .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0
                                && !ctx.hasSummonedThisTurn(ctx.controller()) && !ctx.state().player(ctx.controller()).normalSummonUsed())
                        .cost(Cost.of(ctx -> true, ctx -> ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SUMMON, CardFilter.ANY)))
                        .resolve(ctx -> ctx.specialSummonAsTrapMonster(king, ctx.choosePosition(ctx.source()))).build(),
                EffectDefinition.builder("devour", IGNITION).oncePerTurn()
                        .condition(ctx -> ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp())
                        .cost(Cost.choose("ygocraft.select.tribute",
                                ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                                        .filter(c -> c != ctx.source() && ctx.race(c) == MonsterRace.MACHINE).toList(), 1, (ctx, chosen) -> {
                                    ctx.setCostValue(Math.max(0, ctx.effectiveAtk(chosen.getFirst())));
                                    ctx.tribute(chosen.getFirst());
                                }))
                        .resolve(ctx -> ctx.modifyStatsUntil(ctx.source(), ctx.costValue(), 0, EffectContext.Until.END_OF_TURN)).build()));
    }

    // ------------------------------------------------------------------ aides

    private static EffectDefinition nextCycle(String name) {
        return EffectDefinition.builder("next", TRIGGER).optional().canMissTiming().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD)
                .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 && !cycleMonsters(ctx, name).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> in = cycleMonsters(ctx, name);
                    if (in.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    CardInstance m = ctx.select("ygocraft.select.special_summon", in, 1, 1).getFirst();
                    boolean deck = m.zone() == ZoneType.DECK;
                    ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
                    if (deck) ctx.shuffleDeck(ctx.controller());
                }).build();
    }

    private static List<CardInstance> cycleMonsters(EffectContext ctx, String name) {
        var p = ctx.state().player(ctx.controller());
        return Stream.concat(p.hand().stream(), p.deck().stream())
                .filter(c -> Filters.hasName(c, name) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> handMachines(EffectContext ctx) {
        return new ArrayList<>(ctx.state().player(ctx.controller()).hand().stream()
                .filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.MACHINE).toList());
    }

    /** {@code killer} vient de détruire au combat un monstre adverse (celui de {@code e}). */
    private static boolean killedBy(EffectContext ctx, DuelEvent e, CardInstance killer) {
        return killer != null && e instanceof DuelEvent.CardDestroyed d && d.byBattle()
                && ctx.destroyedByBattleThisTurn(killer).stream().anyMatch(v -> v.uid == d.uid() && v.owner == ctx.opponent());
    }

    private static CardInstance pilderTarget(EffectContext ctx) {
        int uid = ctx.cardCounter(ctx.source(), "pilder");
        CardInstance foe = uid > 0 ? ctx.state().card(uid) : null;
        return foe != null && foe.zone() == ZoneType.MONSTER_ZONE && foe.isFaceUp() && ctx.equippedMonster(ctx.source()) != null ? foe : null;
    }

    /** Monstre Machine face recto détruit sur le Terrain (pas une Union équipée, ni une carte de la main ou du Deck). */
    private static boolean wreckedMachine(EffectContext ctx, int uid, List<DuelEvent> events) {
        CardInstance c = ctx.state().card(uid);
        return c != null && c.data.isMonster() && c.data.monster().race() == MonsterRace.MACHINE && ctx.wasFaceUpWhenItLeftTheField(c)
                && events.stream().noneMatch(e -> e instanceof DuelEvent.CardMoved m && m.uid() == uid && m.from() != ZoneType.MONSTER_ZONE);
    }

    private static int junk(EffectContext ctx) {
        return ctx.source().zone() == ZoneType.GRAVEYARD ? ctx.previousCardCounter(ctx.source(), CrvScriptsE.COUNTER)
                : ctx.cardCounter(ctx.source(), CrvScriptsE.COUNTER);
    }
}
