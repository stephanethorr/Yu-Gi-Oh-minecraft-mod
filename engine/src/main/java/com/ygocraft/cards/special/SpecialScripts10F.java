package com.ygocraft.cards.special;

import com.ygocraft.cards.mfc.MfcScripts;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.SummonProcedure;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.FLIP;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Produits spéciaux et booster Duel Terminal de janvier à mai 2010, lot F : Machina, Genesis Dragon, Shunoros, Gauntlet Warrior. */
final class SpecialScripts10F {
    private SpecialScripts10F() {}

    static void register(CardScriptRegistry r) {
        warriorAndJump(r);
        machina(r);
    }

    private static void warriorAndJump(CardScriptRegistry r) {
        // Gauntlet Warrior — Tribute this card ; chaque Guerrier que vous contrôlez +500/+500 jusqu'à la fin du prochain
        // Damage Step où il attaque ou est attaqué.
        r.register(SimpleScript.of(79337169L, EffectDefinition.builder("boost", QUICK).allowedInDamageStep()
                .condition(ctx -> ctx.damageNotYetCalculated()
                        && ctx.state().player(ctx.controller()).monsters().stream().anyMatch(c -> c != ctx.source() && warrior(ctx, c)))
                .cost(Cost.tributeSelf())
                .resolve(ctx -> ctx.state().player(ctx.controller()).monsters().stream().filter(c -> warrior(ctx, c)).toList()
                        .forEach(c -> ctx.modifyStatsUntil(c, 500, 500, EffectContext.Until.END_OF_NEXT_BATTLE))).build()));
        // Genesis Dragon — 1 Dragon de la main au Cimetière pour en reprendre 1 ; quitte le Terrain : tous les Dragons au Deck.
        r.register(SimpleScript.of(31038159L,
                EffectDefinition.builder("recover", IGNITION).oncePerTurn()
                        .condition(ctx -> !dragons(ctx).isEmpty())
                        .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_graveyard",
                                ctx -> mine(ctx, ZoneType.HAND).stream().filter(c -> dragon(ctx, c)).toList(), 1, (ctx, chosen) -> {
                                    ctx.setCostValue(chosen.getFirst().uid);
                                    ctx.sendToGraveyard(chosen.getFirst());
                                })))
                        .resolve(ctx -> {
                            List<CardInstance> back = dragons(ctx).stream().filter(c -> c.uid != ctx.costValue()).toList();
                            if (!back.isEmpty()) ctx.returnToHand(ctx.select("ygocraft.select.add_to_hand", back, 1, 1).getFirst());
                        }).build(),
                EffectDefinition.builder("return", TRIGGER).optional().canMissTiming()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && m.to() == ZoneType.GRAVEYARD)
                        .condition(ctx -> !dragons(ctx).isEmpty())
                        .resolve(ctx -> {
                            List.copyOf(dragons(ctx)).forEach(ctx::sendToDeckBottom);
                            ctx.shuffleDeck(ctx.controller());
                        }).build()));
        // Orichalcos Shunoros — jamais Normal ; un de vos Monstres Normaux détruit au combat : Invocation depuis la main.
        // +1000 ATK par monstre adverse ; les Monstres Normaux de Niveau 4 face recto ne sont pas détruits par des effets.
        r.register(SimpleScript.of(7634581L,
                EffectDefinition.builder("never_normal", CONTINUOUS).cannotNormalSummon().build(),
                EffectDefinition.builder("arrive", TRIGGER).optional().fromHand().specialSummons()
                        .when((ctx, e) -> ctx.source().zone() == ZoneType.HAND && e instanceof DuelEvent.CardDestroyed d && d.byBattle()
                                && ctx.battleLossesThisTurn().stream().anyMatch(c -> c.uid == d.uid() && c.isNormalMonster()))
                        .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.HAND)
                                ctx.specialSummonProperly(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                        }).build(),
                EffectDefinition.builder("atk", CONTINUOUS).scalingAura(Filters.self(),
                        ctx -> 1000 * ctx.state().player(ctx.opponent()).monsters().size(), ctx -> 0).build(),
                EffectDefinition.builder("protect", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT,
                        (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && c.isNormalMonster() && ctx.level(c) == 4).build()));
    }

    // ------------------------------------------------------------------ Machina (SDMM)

    private static final long COVINGTON = 22666164L;
    private static final List<String> TRIO = List.of("Machina Soldier", "Machina Sniper", "Machina Defender");

    private static void machina(CardScriptRegistry r) {
        CardFilter machine = (ctx, c) -> c.data.isMonster() && ctx.race(c) == MonsterRace.MACHINE;
        CardFilter anyMachine = Filters.faceUpMonster().and(Filters.race(MonsterRace.MACHINE));
        // Machina Fortress — Invocation en défaussant des Machines (Niveaux ≥ 8, elle-même comprise), depuis la main ou le
        // Cimetière ; détruite au combat : détruit 1 carte adverse ; ciblée par un monstre adverse : regarde la main, défausse 1.
        r.register(SimpleScript.of(5556499L,
                EffectDefinition.builder("assemble", CONTINUOUS).procedure(SummonProcedure.discardingLevels(8, machine)).build(),
                own("discards", RestrictionKind.PROCEDURE_DISCARDS),
                own("checked", RestrictionKind.PROCEDURE_CHECKS_CHOSEN),
                own("from_gy", RestrictionKind.PROCEDURE_ALSO_FROM_GRAVEYARD),
                own("look", RestrictionKind.LOOKS_AT_HAND_WHEN_TARGETED),
                EffectDefinition.builder("wreck", TRIGGER).threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .destroysSpellTraps(ctx -> true)
                        .when(SpecialScripts10F::destroyedByBattleIntoGrave)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build()));
        // Machina Gearframe — Union ; Invoquée Normalement : ajoute 1 autre « Machina » du Deck à la main.
        List<EffectDefinition> gear = new ArrayList<>(MfcScripts.union(anyMachine, 0, 0, false, false));
        gear.add(EffectDefinition.builder("search", TRIGGER).optional().canMissTiming()
                .when((ctx, e) -> normalSummonedSelf(ctx, e))
                .condition(ctx -> !gearTargets(ctx).isEmpty())
                .resolve(ctx -> search(ctx, gearTargets(ctx))).build());
        r.register(new SimpleScript(42940404L, gear));
        // Machina Peacekeeper — Union ; détruit sur le Terrain : ajoute 1 monstre Union du Deck à la main.
        List<EffectDefinition> keeper = new ArrayList<>(MfcScripts.union(anyMachine, 0, 0, false, false));
        keeper.add(EffectDefinition.builder("search", TRIGGER).optional().canMissTiming()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                        && ctx.destroyedOnFieldThisTurn(ctx.source()))
                .condition(ctx -> !unions(ctx).isEmpty())
                .resolve(ctx -> search(ctx, unions(ctx))).build());
        r.register(new SimpleScript(78349103L, keeper));
        // Scrap Recycler — Invoqué : 1 Machine du Deck au Cimetière ; 1 fois par tour, remet 2 Machines TERRE Niveau 4 → pioche 1.
        r.register(SimpleScript.of(4334811L,
                EffectDefinition.builder("dump", TRIGGER).optional().canMissTiming()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() != SummonType.FLIP)
                        .condition(ctx -> mine(ctx, ZoneType.DECK).stream().anyMatch(c -> machine.test(ctx, c)))
                        .resolve(ctx -> {
                            List<CardInstance> in = mine(ctx, ZoneType.DECK).stream().filter(c -> machine.test(ctx, c)).toList();
                            if (in.isEmpty()) return;
                            ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_graveyard", in, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }).build(),
                EffectDefinition.builder("recycle", IGNITION).oncePerTurn().drawsCards()
                        .cost(Cost.choose("ygocraft.select.shuffle_into_deck",
                                ctx -> mine(ctx, ZoneType.GRAVEYARD).stream().filter(c -> machine.test(ctx, c) && ctx.level(c) == 4
                                        && c.data.monster().attribute() == com.ygocraft.engine.card.Attribute.EARTH).toList(), 2,
                                (ctx, chosen) -> {
                                    chosen.forEach(ctx::sendToDeckBottom);
                                    ctx.shuffleDeck(ctx.controller());
                                }))
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)).build()));
        // Commander Covington — envoie Soldier, Sniper et Defender face recto : Invoque Machina Force de la main ou du Deck.
        r.register(SimpleScript.of(COVINGTON, EffectDefinition.builder("combine", IGNITION).specialSummons()
                .condition(ctx -> !forces(ctx).isEmpty())
                .cost(Cost.sending(Cost.chooseSet("ygocraft.select.send_to_graveyard",
                        ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                                .filter(c -> c.isFaceUp() && TRIO.stream().anyMatch(n -> Filters.hasName(c, n))).toList(),
                        3, ctx -> TRIO.stream().allMatch(n -> ctx.state().player(ctx.controller()).monsters().stream()
                                .anyMatch(c -> c.isFaceUp() && Filters.hasName(c, n))),
                        (ctx, chosen) -> TRIO.stream().allMatch(n -> chosen.stream().anyMatch(c -> Filters.hasName(c, n))),
                        (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard))))
                .resolve(ctx -> {
                    List<CardInstance> in = forces(ctx);
                    if (in.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    CardInstance m = ctx.select("ygocraft.select.special_summon", in, 1, 1).getFirst();
                    boolean deck = m.zone() == ZoneType.DECK;
                    ctx.specialSummonProperly(m, ctx.controller(), ctx.choosePosition(m));
                    if (deck) ctx.shuffleDeck(ctx.controller());
                }).build()));
        // Machina Soldier — Invoqué Normalement seul : Invoque 1 « Machina » (pas un Soldier) de la main.
        r.register(SimpleScript.of(60999392L, EffectDefinition.builder("call", TRIGGER).optional().canMissTiming().specialSummons()
                .when((ctx, e) -> normalSummonedSelf(ctx, e) && ctx.state().player(ctx.controller()).monsters().size() == 1)
                .condition(ctx -> !soldierTargets(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> in = soldierTargets(ctx);
                    if (in.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    CardInstance m = ctx.select("ygocraft.select.special_summon", in, 1, 1).getFirst();
                    ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
                }).build()));
        // Machina Sniper — on ne peut attaquer les monstres « Machina » qu'en visant un Sniper.
        r.register(SimpleScript.of(23782705L, EffectDefinition.builder("cover", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_ATTACKED,
                (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && Filters.isArchetype(c, "Machina")
                        && !Filters.hasName(c, "Machina Sniper")).build()));
        // Machina Defender — FLIP : ajoute Commander Covington du Deck à la main.
        r.register(SimpleScript.of(96384007L, EffectDefinition.builder("flip", FLIP)
                .resolve(ctx -> {
                    List<CardInstance> in = mine(ctx, ZoneType.DECK).stream().filter(c -> c.data.id() == COVINGTON).toList();
                    if (!in.isEmpty()) search(ctx, in);
                }).build()));
        // Machina Force — seulement par Covington ; 1000 LP par attaque ; se renvoie au Cimetière pour faire revenir le trio.
        r.register(SimpleScript.of(58054262L,
                EffectDefinition.builder("never_normal", CONTINUOUS).cannotNormalSummon().build(),
                own("proper", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY),
                EffectDefinition.builder("toll", CONTINUOUS)
                        .attackCost(ctx -> ctx.state().player(ctx.controller()).lifePoints() >= 1000, ctx -> ctx.payLifePoints(1000)).build(),
                EffectDefinition.builder("split", IGNITION).specialSummons()
                        .condition(ctx -> ctx.state().player(ctx.controller()).monsters().size() <= 3)     // lui parti : 3 places
                        .cost(Cost.sending(Cost.of(ctx -> ctx.source().zone() == ZoneType.MONSTER_ZONE, ctx -> ctx.sendToGraveyard(ctx.source()))))
                        .target(Targeting.exactly(3, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && TRIO.stream().anyMatch(n -> Filters.hasName(c, n)) && ctx.canBeSpecialSummoned(c))
                                .withSetRule((ctx, s) -> TRIO.stream().allMatch(n -> s.stream().anyMatch(c -> Filters.hasName(c, n)))))
                        .resolve(ctx -> {
                            List<CardInstance> back = ctx.targets().stream().filter(ctx::isStillValidTarget).toList();
                            List<BattlePosition> at = back.stream().map(ctx::choosePosition).toList();
                            for (int i = 0; i < back.size(); i++) ctx.specialSummon(back.get(i), ctx.controller(), at.get(i));
                        }).build()));
        // Machina Armored Unit — 1 fois par tour, Machine détruite au combat vers votre Cimetière : Invoque du Deck une Machine
        // de même Attribut et d'ATK inférieure.
        r.register(SimpleScript.of(31828916L,
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("replace", TRIGGER).optional().canMissTiming().oncePerTurn().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && fallenMachine(ctx, d.uid()) != null)
                        .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 && !replacements(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> in = replacements(ctx);
                            if (in.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                            CardInstance m = ctx.select("ygocraft.select.special_summon", in, 1, 1).getFirst();
                            ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
                            ctx.shuffleDeck(ctx.controller());
                        }).build()));
    }

    // ------------------------------------------------------------------ aides

    private static EffectDefinition own(String key, RestrictionKind kind) {
        return EffectDefinition.builder(key, CONTINUOUS).restriction(kind, Filters.self()).build();
    }

    private static List<CardInstance> mine(EffectContext ctx, ZoneType zone) {
        var p = ctx.state().player(ctx.controller());
        return zone == ZoneType.DECK ? p.deck() : zone == ZoneType.HAND ? p.hand() : p.graveyard();
    }

    private static boolean warrior(EffectContext ctx, CardInstance c) { return c.isFaceUp() && ctx.race(c) == MonsterRace.WARRIOR; }

    private static boolean dragon(EffectContext ctx, CardInstance c) { return c.data.isMonster() && ctx.race(c) == MonsterRace.DRAGON; }

    private static List<CardInstance> dragons(EffectContext ctx) {
        return mine(ctx, ZoneType.GRAVEYARD).stream().filter(c -> dragon(ctx, c)).toList();
    }

    private static boolean normalSummonedSelf(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE);
    }

    private static boolean destroyedByBattleIntoGrave(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                && ctx.source().zone() == ZoneType.GRAVEYARD;
    }

    private static void search(EffectContext ctx, List<CardInstance> in) {
        if (in.isEmpty()) return;                                // parties entre l'activation et la résolution
        ctx.returnToHand(ctx.select("ygocraft.select.add_to_hand", in, 1, 1).getFirst());
        ctx.shuffleDeck(ctx.controller());
    }

    private static List<CardInstance> gearTargets(EffectContext ctx) {
        return mine(ctx, ZoneType.DECK).stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, "Machina")
                && !Filters.hasName(c, "Machina Gearframe")).toList();
    }

    private static List<CardInstance> unions(EffectContext ctx) {
        return mine(ctx, ZoneType.DECK).stream().filter(c -> c.data.isMonster()
                && c.data.monster().has(com.ygocraft.engine.card.MonsterAbility.UNION)).toList();
    }

    private static List<CardInstance> forces(EffectContext ctx) {
        var p = ctx.state().player(ctx.controller());
        return java.util.stream.Stream.concat(p.hand().stream(), p.deck().stream()).filter(c -> Filters.hasName(c, "Machina Force")).toList();
    }

    private static List<CardInstance> soldierTargets(EffectContext ctx) {
        return mine(ctx, ZoneType.HAND).stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, "Machina")
                && !Filters.hasName(c, "Machina Soldier") && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static CardInstance fallenMachine(EffectContext ctx, int uid) {
        CardInstance c = ctx.state().card(uid);
        return c != null && c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                && c.data.monster().race() == MonsterRace.MACHINE ? c : null;
    }

    private static List<CardInstance> replacements(EffectContext ctx) {
        List<CardInstance> fallen = ctx.triggerEvents().stream()
                .map(e -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() ? fallenMachine(ctx, d.uid()) : null)
                .filter(java.util.Objects::nonNull).toList();
        return mine(ctx, ZoneType.DECK).stream().filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.MACHINE
                && ctx.canBeSpecialSummoned(c) && fallen.stream().anyMatch(v -> v.data.monster().attribute() == c.data.monster().attribute()
                && c.data.monster().atk() < v.data.monster().atk())).toList();
    }
}
