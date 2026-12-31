package com.ygocraft.cards.docs;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.EventListener;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/** Dimension of Chaos, lot D. */
final class DocsScriptsD {
    private DocsScriptsD() {}

    private static final String RAPTOR = "Raidraptor", WING = "Blackwing", RUM = "Rank-Up-Magic";

    static void register(CardScriptRegistry r) {
        // Raidraptor - Wild Vulture
        card(r, 8785161L, on("vulture", EffectType.IGNITION).specialSummons()
                .condition(ctx -> up(ctx.source()) && ctx.normalOrSpecialSummonedThisTurn(ctx.source())
                        && freeZones(ctx) + (ctx.source().sequence() < 5 ? 1 : 0) >= 2 && !firsts(ctx).isEmpty())
                .cost(Cost.tributeSelf())
                .resolve(ctx -> {
                    List<CardInstance> first = firsts(ctx);
                    if (first.isEmpty() || freeZones(ctx) < 2) return;
                    CardInstance a = ctx.select("ygocraft.select.special_summon", first, 1, 1).getFirst();
                    CardInstance b = ctx.select("ygocraft.select.special_summon",
                            raptors(ctx).stream().filter(x -> x != a && ctx.level(x) == 6 - ctx.level(a)).toList(), 1, 1).getFirst();
                    ctx.specialSummonTogether(List.of(a, b), ctx.controller(), List.of(ctx.choosePosition(a), ctx.choosePosition(b)));
                }));

        // Raidraptor - Skull Eagle
        card(r, 45184165L,
                on("grave_eagle", EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from() == ZoneType.OVERLAY
                                && m.to() == ZoneType.GRAVEYARD && ctx.sentAsCostBy(ctx.source()) != null
                                && ctx.sentAsCostBy(ctx.source()).isMonster() && ctx.sentAsCostBy(ctx.source()).monster().isXyz())
                        .condition(ctx -> ctx.canBanishFromGraveyard())
                        .cost(Cost.banishing(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD, ctx -> ctx.banish(ctx.source()))))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c != ctx.source() && Filters.isArchetype(c, RAPTOR)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }),
                on("xyz_gain_eagle", EffectType.TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.XYZ)
                        .resolve(ctx -> { if (up(ctx.source())) ctx.modifyStats(ctx.source(), 300, 0); }));

        // Assault Blackwing - Kunai the Drizzle
        card(r, 70456282L,
                on("procedure", EffectType.CONTINUOUS).handSpecialSummon((ctx, mats) -> mats.size() == 1
                        && mats.getFirst().zone() == ZoneType.MONSTER_ZONE && mats.getFirst().controller() == ctx.controller()
                        && Filters.isArchetype(mats.getFirst(), WING) && ctx.canBeTributed(mats.getFirst())),
                on("tuner", EffectType.CONTINUOUS).onEvent(EventListener.evenIfNegated((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && ctx.summonedByOwnProcedure(ctx.source()))
                        ctx.setCardCounter(ctx.source(), EffectContext.TUNER_COUNTER, 1);
                })),
                on("drizzle", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.declaring("ygocraft.select.level_declare",
                                ctx -> IntStream.rangeClosed(1, 8).mapToObj(i -> "ygocraft.option.level_" + i).toList()))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && c.data.isMonster()
                                && c.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.SYNCHRO && ctx.level(c) > 0))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && up(t)) ctx.setLevelThisTurn(t, ctx.costValue() + 1);
                        }));

        // Assault Blackwing - Raikiri the Rain Shower
        card(r, 16051717L,
                on("tuner", EffectType.CONTINUOUS).onEvent(EventListener.evenIfNegated((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.SYNCHRO
                            && ctx.synchroMaterialCards(ctx.source()).stream().anyMatch(m -> Filters.isArchetype(m, WING)))
                        ctx.setCardCounter(ctx.source(), EffectContext.TUNER_COUNTER, 1);
                })),
                on("raikiri", EffectType.IGNITION).oncePerTurn().destroysTargets().destroysSpellTraps(ctx -> true)
                        .threatensMonsters(com.ygocraft.engine.effect.EffectParts.MonsterThreat.TARGETED_MONSTER)
                        .condition(ctx -> up(ctx.source()) && wings(ctx) > 0 && ctx.state().allCards().stream().anyMatch(c -> c.zone().isOnField()
                                && c.zone() != ZoneType.OVERLAY && c.controller() == ctx.opponent()))
                        .target(Targeting.copying(ctx -> Targeting.upTo(Math.max(1, wings(ctx)),
                                (c2, c) -> c.zone().isOnField() && c.zone() != ZoneType.OVERLAY && c.controller() == c2.opponent())))
                        .resolve(ctx -> ctx.destroyAll(ctx.targets().stream().filter(ctx::isStillValidTarget).toList())));

        // Raidraptor - Fiend Eagle
        card(r, 52323874L, on("fiend", EffectType.IGNITION).hardOncePerTurn()
                .inflictsDamage((ctx, p) -> p == ctx.opponent())
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.detach(1))
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent() && ctx.wasSpecialSummoned(c)
                        && ctx.originalAtk(c) > 0))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && up(t)) ctx.inflictDamage(ctx.opponent(), Math.max(0, ctx.originalAtk(t)));
                }));

        // Rank-Up-Magic Raid Force
        card(r, 41201386L,
                on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && c.data.isMonster()
                                && c.data.monster().isXyz() && !c.isToken() && !upgrades(ctx, c).isEmpty()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t) || t.controller() != ctx.controller()) return;
                            List<CardInstance> found = upgrades(ctx, t);
                            if (found.isEmpty()) return;
                            CardInstance x = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.rankUpSummon(x, t, ctx.choosePosition(x));
                        }),
                on("grave_force", EffectType.IGNITION)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard() && ctx.canBanish())
                        .cost(Cost.banishing(Cost.choose("ygocraft.select.banish_cost", ctx -> ctx.state().player(ctx.controller()).hand()
                                .stream().filter(c -> Filters.isArchetype(c, RAPTOR)).toList(), 1, (ctx, l) -> {
                            ctx.banish(l.getFirst());
                            ctx.banish(ctx.source());
                        })))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isSpell() && Filters.isArchetype(c, RUM) && !Filters.hasName(c, "Rank-Up-Magic Raid Force")))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }));

        // Raptor's Ultimate Mace
        r.register(new SimpleScript(87609391L, List.of(
                LobScripts.equipOnlyTo((ctx, c) -> Filters.isArchetype(c, RAPTOR)),
                on("activate", EffectType.CARD_ACTIVATION)
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && Filters.isArchetype(c, RAPTOR)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && up(t)) ctx.equip(ctx.source(), t, 1000, 0);
                        }).build(),
                on("mace", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> {
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            if (m == null || !(e instanceof DuelEvent.AttackDeclared a) || a.targetUid() != m.uid) return false;
                            CardInstance atk = ctx.state().card(a.attackerUid());
                            return atk != null && ctx.effectiveAtk(atk) > ctx.effectiveAtk(m);
                        })
                        .condition(ctx -> !rums(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = rums(ctx);
                            if (ctx.source().zone() != ZoneType.SPELL_TRAP_ZONE || found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
                            ctx.returnToHand(c);
                            ctx.reveal(c);
                            ctx.shuffleDeck(ctx.controller());
                            if (c.zone() == ZoneType.HAND && ctx.attacker() != null) ctx.preventBattleDamage(ctx.controller());
                        }).build())));

        // Painful Decision
        card(r, 1033312L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn()
                .condition(ctx -> !normals(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = normals(ctx);
                    if (found.isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.send_to_graveyard", found, 1, 1).getFirst();
                    String name = Filters.nameOf(c);
                    ctx.sendToGraveyard(c);
                    if (c.zone() != ZoneType.GRAVEYARD) return;
                    List<CardInstance> twins = ctx.state().player(ctx.controller()).deck().stream()
                            .filter(d -> Filters.hasName(d, name)).toList();
                    if (twins.isEmpty()) return;
                    CardInstance t = ctx.select("ygocraft.select.add_to_hand", twins, 1, 1).getFirst();
                    ctx.returnToHand(t);
                    ctx.reveal(t);
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Psychic Blade
        card(r, 75539614L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn()
                .cost(Cost.declaring(Cost.of(ctx -> ctx.state().player(ctx.controller()).lifePoints() >= 100,
                                ctx -> ctx.payLifePoints(100 * (ctx.costValue() + 1))),
                        "ygocraft.select.lp_amount", ctx -> IntStream.rangeClosed(1, 2000 / 100)
                                .filter(i -> ctx.state().player(ctx.controller()).lifePoints() >= i * 100)
                                .mapToObj(i -> "ygocraft.option.lp" + i).toList()))
                .target(Targeting.exactly(1, (ctx, c) -> up(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    int n = 100 * (ctx.costValue() + 1);
                    if (ctx.isStillValidTarget(t) && up(t)) ctx.equip(ctx.source(), t, n, n);
                }));
    }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static long freeZones(EffectContext ctx) {
        return 5 - ctx.state().player(ctx.controller()).monsters().stream().filter(m -> m.sequence() < 5).count();
    }

    private static List<CardInstance> raptors(EffectContext ctx) {
        var me = ctx.state().player(ctx.controller());
        return Stream.concat(me.hand().stream(), me.graveyard().stream())
                .filter(c -> c.data.isMonster() && Filters.isArchetype(c, RAPTOR) && ctx.level(c) > 0 && c != ctx.source()
                        && ctx.canBeSpecialSummoned(c)).toList();
    }

    /** « Raidraptor » qui ont un partenaire pour un total de Niveaux de 6. */
    private static List<CardInstance> firsts(EffectContext ctx) {
        List<CardInstance> all = raptors(ctx);
        return all.stream().filter(a -> all.stream().anyMatch(b -> b != a && ctx.level(a) + ctx.level(b) == 6)).toList();
    }

    private static int wings(EffectContext ctx) {
        return (int) ctx.state().player(ctx.controller()).monsters().stream()
                .filter(c -> c != ctx.source() && c.isFaceUp() && Filters.isArchetype(c, WING)).count();
    }

    private static List<CardInstance> upgrades(EffectContext ctx, CardInstance base) {
        return ctx.state().player(ctx.controller()).extraDeck().stream()
                .filter(x -> x.data.isMonster() && x.data.monster().isXyz() && Filters.isArchetype(x, RAPTOR)
                        && x.rank() == base.rank() + 1 && ctx.rankUpSummonable(x, base)).toList();
    }

    private static List<CardInstance> rums(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> c.data.isSpell() && Filters.isArchetype(c, RUM)).toList();
    }

    private static List<CardInstance> normals(EffectContext ctx) {
        var deck = ctx.state().player(ctx.controller()).deck();
        return deck.stream().filter(c -> c.data.isMonster() && c.data.isNormalMonster() && ctx.levelAtMost(c, 4)
                && deck.stream().anyMatch(d -> d != c && Filters.hasName(d, Filters.nameOf(c)))).toList();
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void card(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Stream.of(effects).map(EffectDefinition.Builder::build).toList()));
    }
}
