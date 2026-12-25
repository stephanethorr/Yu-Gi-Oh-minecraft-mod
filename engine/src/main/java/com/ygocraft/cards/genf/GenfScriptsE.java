package com.ygocraft.cards.genf;

import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;

/** Generation Force, lot E (+ Court of Justice, LC02). */
final class GenfScriptsE {
    private GenfScriptsE() {}

    private static final String LANCER = "sea_lancer";

    static void register(CardScriptRegistry r) {
        // The Great Emperor Penguin
        r.register(SimpleScript.of(6836211L, on("waddle", EffectType.IGNITION).specialSummons()
                .condition(ctx -> up(ctx.source()) && !penguins(ctx).isEmpty())
                .cost(Cost.tributeSelf())
                .resolve(ctx -> {
                    var me = ctx.state().player(ctx.controller());
                    int room = (int) java.util.stream.IntStream.range(0, 5).filter(z -> me.monsterZoneUsable(z)).count();
                    List<CardInstance> found = penguins(ctx);
                    if (room == 0 || found.isEmpty()) return;
                    List<CardInstance> chosen = ctx.select("ygocraft.select.special_summon", found, 1, Math.min(2, room));
                    List<BattlePosition> positions = chosen.stream().map(ctx::choosePosition).toList();
                    for (int i = 0; i < chosen.size(); i++) ctx.specialSummon(chosen.get(i), ctx.controller(), positions.get(i));
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Submersible Carrier Aero Shark
        r.register(SimpleScript.of(5014629L, on("torpedo", EffectType.IGNITION).oncePerTurn().inflictsDamage((ctx, p) -> p == ctx.opponent())
                .condition(ctx -> up(ctx.source()) && banishedMonsters(ctx) > 0)
                .cost(Cost.detach(1))
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 100 * banishedMonsters(ctx))).build()));

        // Leviair the Sea Dragon
        r.register(SimpleScript.of(95992081L, on("salvage", EffectType.IGNITION).oncePerTurn().specialSummons()
                .condition(ctx -> up(ctx.source()) && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                .cost(Cost.detach(1))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.BANISHED && c.isFaceUp() && c.data.isMonster()
                        && ctx.levelAtMost(c, 4) && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> summonTarget(ctx)).build()));

        // Aqua Jet
        r.register(SimpleScript.of(7653207L, on("activate", EffectType.CARD_ACTIVATION)
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && sea(ctx, c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.modifyStats(t, 1000, 0);
                }).build()));

        // Surface
        r.register(SimpleScript.of(33057951L, on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                        && ctx.levelAtMost(c, 3) && sea(ctx, c) && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t)) ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                }).build()));

        // Fish and Kicks
        r.register(SimpleScript.of(32703716L, on("activate", EffectType.CARD_ACTIVATION).threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .condition(ctx -> banishedSea(ctx).size() >= 3)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c != ctx.source()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.banish(ctx.target(0)); }).build()));

        // Poseidon Wave
        r.register(SimpleScript.of(25642998L, on("activate", EffectType.CARD_ACTIVATION).inflictsDamage((ctx, p) -> p == ctx.opponent())
                .condition(MrdScripts::opponentJustAttacked)
                .target(Targeting.exactly(1, (ctx, c) -> c == ctx.attacker()))
                .resolve(ctx -> {
                    if (!ctx.isStillValidTarget(ctx.target(0)) || !ctx.negateAttack()) return;
                    long n = ctx.state().player(ctx.controller()).monsters().stream().filter(c -> c.isFaceUp() && sea(ctx, c)).count();
                    if (n > 0) ctx.inflictDamage(ctx.opponent(), 800 * (int) n);
                }).build()));

        // Oh F!sh!
        r.register(SimpleScript.of(87313164L, on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep().threatensMonsters(MonsterThreat.NEGATED_MONSTER)
                .condition(ctx -> {
                    var link = ctx.respondingTo();
                    return link != null && link.effect().type() != EffectType.CARD_ACTIVATION && link.source().data.isMonster()
                            && ctx.isEffectMonster(link.source());
                })
                .cost(Cost.choose("ygocraft.select.shuffle_into_deck",
                        ctx -> banishedSea(ctx).stream().filter(c -> !c.data.isExtraDeck()).toList(), 1,
                        (ctx, l) -> ctx.shuffleIntoDeckOf(l.getFirst(), ctx.controller())))
                .resolve(ctx -> ctx.negateActivation(ctx.respondingTo())).build()));

        // Sea Lancer
        r.register(SimpleScript.of(22842214L,
                on("net", EffectType.IGNITION)
                        .condition(ctx -> up(ctx.source()) && !ctx.usedWhileFaceUp(LANCER)
                                && ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0)
                        .cost(Cost.of(c -> true, ctx -> ctx.markUsedWhileFaceUp(LANCER)))
                        .target(new Targeting(1, 5, (ctx, c) -> mineBanishedSea(ctx, c))
                                .withSetRule((ctx, s) -> s.size() <= freeSpellZones(ctx)))
                        .resolve(ctx -> {
                            for (CardInstance t : ctx.targets()) {
                                if (!up(ctx.source()) || !ctx.isStillValidTarget(t)) continue;
                                if (ctx.equipMonster(t, ctx.source())) ctx.setCardCounter(t, LANCER, ctx.source().uid + 1);
                            }
                        }).build(),
                on("hooks", EffectType.CONTINUOUS).restriction(RestrictionKind.MAY_DESTROY_INSTEAD, (ctx, c) -> hooked(ctx, c)).build(),
                on("strength", EffectType.CONTINUOUS).scalingAura(Filters.self(),
                        ctx -> ctx.state().allCards().stream().anyMatch(c -> hooked(ctx, c)) ? 1000 : 0, ctx -> 0).build()));

        // Fish and Swaps
        r.register(SimpleScript.of(21507589L, on("activate", EffectType.CARD_ACTIVATION)
                .cost(com.ygocraft.cards.rds.RdsScriptsB.DISCARD_1)
                .target(Targeting.exactly(2, (ctx, c) -> mineBanishedSea(ctx, c)))
                .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).toList().forEach(ctx::returnToHand)).build()));

        // Milla the Temporal Magician
        r.register(SimpleScript.of(33225925L, on("glimpse", EffectType.TRIGGER)
                .restriction(RestrictionKind.NO_SPELL_TRAP_RESPONSE_TO_THIS_EFFECT, (ctx, c) -> false)
                .when((ctx, e) -> normalSummoned(ctx, e))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && !c.isFaceUp() && c.controller() == ctx.opponent()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && !t.isFaceUp()) ctx.selectRevealed("ygocraft.select.look_at", List.of(t), 1, 1);
                }).build()));

        // Skull Kraken
        r.register(SimpleScript.of(98649372L,
                on("grip", EffectType.TRIGGER).optional().destroysTargets()
                        .destroysSpellTraps(ctx -> true)
                        .when((ctx, e) -> normalSummoned(ctx, e))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.isFaceUp() && c.controller() == ctx.opponent()
                                && ctx.isSpellCard(c)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0)) && ctx.target(0).isFaceUp()) ctx.destroy(ctx.target(0)); }).build(),
                on("swim", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .resolve(ctx -> {
                            if (up(ctx.source())) ctx.changePosition(ctx.source(), ctx.source().position().isAttack()
                                    ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK);
                        }).build()));

        // Resonance Device
        r.register(SimpleScript.of(26864586L, on("activate", EffectType.CARD_ACTIVATION)
                .target(Targeting.exactly(2, (ctx, c) -> up(c) && c.controller() == ctx.controller() && c.data.monster().hasLevel())
                        .withSetRule((ctx, s) -> s.size() == 2 && ctx.race(s.get(0)) == ctx.race(s.get(1))
                                && java.util.Arrays.stream(com.ygocraft.engine.card.Attribute.values())
                                .anyMatch(a -> ctx.hasAttribute(s.get(0), a) && ctx.hasAttribute(s.get(1), a))))
                .resolve(ctx -> {
                    List<CardInstance> t = ctx.targets().stream().filter(c -> ctx.isStillValidTarget(c) && c.isFaceUp()).toList();
                    if (t.size() != 2) return;
                    CardInstance changed = ctx.select("ygocraft.select.target", t, 1, 1).getFirst();
                    ctx.setLevelThisTurn(changed, ctx.level(changed == t.get(0) ? t.get(1) : t.get(0)));
                }).build()));

        // Bright Future
        r.register(SimpleScript.of(24707869L, on("activate", EffectType.CARD_ACTIVATION).drawsCards()
                .target(Targeting.exactly(2, (ctx, c) -> c.zone() == ZoneType.BANISHED && c.isFaceUp() && c.owner == ctx.controller()
                        && c.data.isMonster() && ctx.race(c) == MonsterRace.PSYCHIC))
                .resolve(ctx -> {
                    List<CardInstance> t = ctx.targets().stream().filter(ctx::isStillValidTarget).toList();
                    if (t.size() != 2) return;
                    t.forEach(ctx::sendToGraveyard);
                    ctx.then();
                    ctx.draw(ctx.controller(), 1);
                }).build()));

        // Gravelstorm
        r.register(SimpleScript.of(48135190L, on("activate", EffectType.CARD_ACTIVATION)
                .target(Targeting.oneEach((ctx, c) -> spellTrap(ctx, c) && c.controller() == ctx.controller(),
                        (ctx, c) -> spellTrap(ctx, c) && c.controller() == ctx.opponent()))
                .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).toList().forEach(ctx::returnToHand)).build()));

        // Court of Justice (LC02)
        r.register(SimpleScript.of(24449083L,
                on("activate", EffectType.CARD_ACTIVATION).build(),
                on("summon", EffectType.IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().isFaceUp() && littleFairy(ctx)
                                && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 && !fairies(ctx).isEmpty())
                        .resolve(ctx -> {
                            if (!littleFairy(ctx) || ctx.state().player(ctx.controller()).freeMonsterZone() < 0 || fairies(ctx).isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.summon_from_hand", fairies(ctx), 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                        }).build()));
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean sea(EffectContext ctx, CardInstance c) {
        MonsterRace race = ctx.race(c);
        return race == MonsterRace.FISH || race == MonsterRace.SEA_SERPENT || race == MonsterRace.AQUA;
    }

    private static boolean mineBanishedSea(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.BANISHED && c.isFaceUp() && c.owner == ctx.controller() && c.data.isMonster() && sea(ctx, c);
    }

    private static List<CardInstance> banishedSea(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).banished().stream().filter(c -> mineBanishedSea(ctx, c)).toList();
    }

    private static int banishedMonsters(EffectContext ctx) {
        return (int) ctx.state().player(ctx.controller()).banished().stream().filter(c -> c.isFaceUp() && c.data.isMonster()).count();
    }

    private static List<CardInstance> penguins(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, "Penguin")
                && !Filters.hasName(c, "The Great Emperor Penguin") && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static int freeSpellZones(EffectContext ctx) {
        return (int) java.util.stream.IntStream.range(0, 5).filter(z -> ctx.state().player(ctx.controller()).spellTrapZoneUsable(z)).count();
    }

    private static boolean hooked(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.SPELL_TRAP_ZONE && ctx.cardCounter(c, LANCER) == ctx.source().uid + 1
                && ctx.equippedMonster(c) == ctx.source();
    }

    private static void summonTarget(EffectContext ctx) {
        CardInstance t = ctx.target(0);
        if (ctx.isStillValidTarget(t) && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
            ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
    }

    private static boolean normalSummoned(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE);
    }

    private static boolean spellTrap(EffectContext ctx, CardInstance c) {
        return c != ctx.source() && (c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE);
    }

    private static boolean littleFairy(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream()
                .anyMatch(c -> c.isFaceUp() && ctx.race(c) == MonsterRace.FAIRY && c.data.monster().hasLevel() && ctx.level(c) == 1);
    }

    private static List<CardInstance> fairies(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream()
                .filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.FAIRY && ctx.canBeSpecialSummoned(c)).toList();
    }
}
