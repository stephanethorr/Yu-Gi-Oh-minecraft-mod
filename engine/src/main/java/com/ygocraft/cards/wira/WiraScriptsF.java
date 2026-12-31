package com.ygocraft.cards.wira;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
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
import java.util.Arrays;
import java.util.List;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Wing Raiders, lot F : Super Quant. */
final class WiraScriptsF {
    private WiraScriptsF() {}

    private static final String QUANT = "Super Quant";          // tout l'archétype
    private static final String QUANTUM = "Super Quantum";      // les trois Rangers (Layers)
    private static final String BEAST = "Super Quantal Mech Beast";
    private static final String KING = "Super Quantal Mech King Great Magnus";

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) {
        return on(key, CONTINUOUS).restriction(kind, f);
    }

    private static void card(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static boolean quant(CardInstance c) { return Filters.isArchetype(c, QUANT); }

    private static boolean layer(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, QUANTUM); }

    private static boolean beastXyz(CardInstance c) {
        return c.data.isMonster() && c.data.monster().isXyz() && Filters.isArchetype(c, BEAST);
    }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean fieldUp(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    private static boolean mine(EffectContext ctx, CardInstance c) { return c.controller() == ctx.controller(); }

    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }

    private static boolean summonedSelf(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                && (s.type().usesNormalSummon() || s.type().isSpecial()) && s.type() != SummonType.FLIP;
    }

    private static boolean sentToGrave(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD
                && ctx.source().zone() == ZoneType.GRAVEYARD;
    }

    private static List<String> names(List<CardInstance> cards) {
        return cards.stream().map(c -> c.data.name()).distinct().toList();
    }

    /** Choisit {@code n} cartes de noms différents, une par une (les questions passent avant toute modification). */
    private static List<CardInstance> pickDifferent(EffectContext ctx, String prompt, List<CardInstance> from, int n) {
        List<CardInstance> picked = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            List<CardInstance> left = from.stream()
                    .filter(c -> picked.stream().noneMatch(p -> p.data.name().equals(c.data.name()))).toList();
            picked.add(ctx.select(prompt, left, 1, 1).getFirst());
        }
        return picked;
    }

    static void register(CardScriptRegistry r) {
        layers(r);
        beasts(r);
        backrow(r);
    }

    private static void layers(CardScriptRegistry r) {
        // Super Quantum Red Layer
        card(r, 59975920L,
                on("procedure", CONTINUOUS).handSpecialSummon(ctx -> ctx.state().player(ctx.controller()).monsters().isEmpty()),
                on("red_recall", TRIGGER).optional().canMissTiming().hardOncePerTurn()
                        .when(WiraScriptsF::summonedSelf)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && quant(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.returnToHand(t);
                        }),
                on("red_relay", TRIGGER).optional().allowedInDamageStep().hardOncePerTurn().specialSummons()
                        .when(WiraScriptsF::sentToGrave)
                        .condition(ctx -> room(ctx))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && quant(c) && !Filters.hasName(c, "Super Quantum Red Layer")
                                && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !room(ctx)) return;
                            if (ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t))) ctx.forbidActivation(t);
                        }));

        // Super Quantum Green Layer
        card(r, 85374678L,
                on("green_call", TRIGGER).optional().canMissTiming().hardOncePerTurn().specialSummons()
                        .when(WiraScriptsF::summonedSelf)
                        .condition(ctx -> room(ctx) && !quantInHand(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = quantInHand(ctx);
                            if (!room(ctx) || found.isEmpty()) return;
                            CardInstance m = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
                        }),
                on("green_draw", TRIGGER).optional().allowedInDamageStep().hardOncePerTurn().drawsCards()
                        .when(WiraScriptsF::sentToGrave)
                        .cost(Cost.choose("ygocraft.select.discard_cost",
                                ctx -> ctx.state().player(ctx.controller()).hand().stream().filter(WiraScriptsF::quant).toList(), 1,
                                (ctx, l) -> l.forEach(ctx::discard)))
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)));

        // Super Quantum Blue Layer
        card(r, 12369277L,
                on("blue_search", TRIGGER).optional().canMissTiming().hardOncePerTurn()
                        .when(WiraScriptsF::summonedSelf)
                        .condition(ctx -> !quantInDeck(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = quantInDeck(ctx);
                            if (found.isEmpty()) return;
                            ctx.returnToHand(ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }),
                on("blue_recycle", TRIGGER).optional().allowedInDamageStep().hardOncePerTurn()
                        .when(WiraScriptsF::sentToGrave)
                        .target(Targeting.upTo(3, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && quant(c)))
                        .resolve(ctx -> {
                            List<CardInstance> back = ctx.targets().stream().filter(ctx::isStillValidTarget).toList();
                            back.forEach(c -> ctx.shuffleIntoDeckOf(c, c.owner));
                        }));

        // Super Quantal Fairy Alphan
        card(r, 58753372L,
                on("alphan_level", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && mine(ctx, c) && quant(c) && !isXyz(c)
                                && ctx.state().player(ctx.controller()).monsters().stream()
                                .anyMatch(o -> up(o) && !isXyz(o) && ctx.level(o) != ctx.level(c))))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t)) return;
                            int level = ctx.level(t);
                            for (CardInstance m : ctx.state().player(ctx.controller()).monsters()) {
                                if (m == t || !up(m) || isXyz(m) || ctx.level(m) == level) continue;
                                ctx.setCardCounter(m, EffectContext.LEVEL_COUNTER,
                                        ctx.cardCounter(m, EffectContext.LEVEL_COUNTER) + level - ctx.level(m));
                            }
                        }),
                on("alphan_reveal", IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && names(deckQuantMonsters(ctx).stream()
                                .filter(ctx::canBeSpecialSummoned).toList()).size() >= 3)
                        .cost(Cost.tributeSelf())
                        .resolve(ctx -> {
                            List<CardInstance> pool = deckQuantMonsters(ctx);
                            if (names(pool).size() < 3) return;
                            List<CardInstance> shown = pickDifferent(ctx, "ygocraft.select.special_summon", pool, 3);
                            CardInstance chosen = shown.get(ctx.randomIndex(3));
                            BattlePosition position = room(ctx) && ctx.canBeSpecialSummoned(chosen) ? ctx.choosePosition(chosen) : null;
                            shown.forEach(ctx::reveal);
                            boolean summoned = position != null && ctx.specialSummon(chosen, ctx.controller(), position);
                            for (CardInstance c : shown) if (!summoned || c != chosen) ctx.sendToGraveyard(c);
                            ctx.shuffleDeck(ctx.controller());
                        }));
    }

    private static boolean isXyz(CardInstance c) { return c.data.isMonster() && c.data.monster().isXyz(); }

    private static List<CardInstance> quantInHand(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream()
                .filter(c -> c.data.isMonster() && quant(c) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> quantInDeck(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> quant(c) && !Filters.hasName(c, "Super Quantum Blue Layer") && ctx.addable(c)).toList();
    }

    private static List<CardInstance> deckQuantMonsters(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> c.data.isMonster() && quant(c)).toList();
    }

    private static boolean hasMaterial(EffectContext ctx, String name) {
        return ctx.source().overlayUnits().stream().anyMatch(c -> Filters.hasName(c, name));
    }

    /** Les trois Bêtes : attaque interdite sans Matériel, effet (Rapide avec son Ranger), attache d'un Ranger. */
    private static void beast(CardScriptRegistry r, long id, String key, String ranger,
                              java.util.function.BiFunction<String, EffectType, EffectDefinition.Builder> effect) {
        card(r, id,
                rule("unarmed", RestrictionKind.CANNOT_ATTACK, (ctx, c) -> c == ctx.source() && c.overlayUnits().isEmpty()),
                effect.apply(key, IGNITION).condition(ctx -> ready(ctx) && !hasMaterial(ctx, ranger)),
                effect.apply(key + "_quick", QUICK).condition(ctx -> ready(ctx) && hasMaterial(ctx, ranger)),
                on(key + "_attach", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && !attachable(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = attachable(ctx);
                            if (!up(ctx.source()) || found.isEmpty()) return;
                            ctx.attachMaterial(ctx.select("ygocraft.select.attach_material", found, 1, 1).getFirst(), ctx.source());
                        }));
    }

    private static boolean ready(EffectContext ctx) { return up(ctx.source()) && !ctx.usedThisTurn("beast"); }

    private static List<CardInstance> attachable(EffectContext ctx) {
        var p = ctx.state().player(ctx.controller());
        return java.util.stream.Stream.concat(p.hand().stream(), p.monsters().stream().filter(c -> c.isFaceUp() && !c.isToken()))
                .filter(WiraScriptsF::layer).toList();
    }

    private static Cost detachForBeast() { return Cost.detachAnd(1, ctx -> true, ctx -> ctx.markUsedThisTurn("beast")); }

    private static void beasts(CardScriptRegistry r) {
        // Super Quantal Mech Beast Grampulse
        beast(r, 85252081L, "gram", "Super Quantum Blue Layer", (key, type) -> on(key, type).destroysTargets().destroysSpellTraps(ctx -> true)
                .cost(detachForBeast())
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.zone() != ZoneType.MONSTER_ZONE))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }));

        // Super Quantal Mech Beast Aeroboros
        beast(r, 11646785L, "aero", "Super Quantum Green Layer", (key, type) -> on(key, type)
                .cost(detachForBeast())
                .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && up(c) && !c.isToken()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && up(t)) ctx.changePosition(t, BattlePosition.FACE_DOWN_DEFENSE);
                }));

        // Super Quantal Mech Beast Magnaliger
        beast(r, 57031794L, "liger", "Super Quantum Red Layer", (key, type) -> on(key, type).destroysTargets().destroysSpellTraps(ctx -> true)
                .threatensMonsters(com.ygocraft.engine.effect.EffectParts.MonsterThreat.TARGETED_MONSTER)
                .cost(detachForBeast())
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }));

        // Super Quantal Mech King Great Magnus
        card(r, 84025439L,
                on("magnus_fall", TRIGGER).optional().allowedInDamageStep().specialSummons()
                        .when(WiraScriptsF::sentToGrave)
                        .condition(ctx -> ctx.freeMonsterZoneCodes().size() >= 3 && names(graveBeasts(ctx)).size() >= 3)
                        .resolve(ctx -> {
                            List<CardInstance> found = graveBeasts(ctx);
                            if (ctx.freeMonsterZoneCodes().size() < 3 || names(found).size() < 3) return;
                            List<CardInstance> back = pickDifferent(ctx, "ygocraft.select.special_summon", found, 3);
                            List<BattlePosition> positions = back.stream().map(ctx::choosePosition).toList();
                            for (int i = 0; i < 3; i++) ctx.specialSummon(back.get(i), ctx.controller(), positions.get(i));
                        }),
                on("magnus_shuffle", QUICK).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && kinds(ctx) >= 2
                                && (ctx.state().phase() == com.ygocraft.engine.phase.Phase.MAIN1
                                || ctx.state().phase() == com.ygocraft.engine.phase.Phase.MAIN2)
                                && !onField(ctx).isEmpty())
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            List<CardInstance> found = onField(ctx);
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.target", found, 1, 1).getFirst();
                            ctx.shuffleIntoDeckOf(c, c.owner);
                        }),
                rule("magnus_immune", RestrictionKind.UNAFFECTED_BY_OTHER_CARDS_EXCEPT, (ctx, by) -> quant(by))
                        .condition(ctx -> kinds(ctx) >= 4),
                on("magnus_lock", CONTINUOUS).restriction(RestrictionKind.OPPONENT_CANNOT_ADD_FROM_DECK, (ctx, c) -> false)
                        .condition(ctx -> kinds(ctx) >= 6));
    }

    private static int kinds(EffectContext ctx) { return names(ctx.source().overlayUnits()).size(); }

    private static List<CardInstance> graveBeasts(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).graveyard().stream()
                .filter(c -> c != ctx.source() && beastXyz(c) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> onField(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.zone().isOnField()).toList();
    }

    private static void backrow(CardScriptRegistry r) {
        // Super Quantal Mech Ship Magnacarrier
        card(r, 10424147L,
                on("activate", CARD_ACTIVATION),
                on("carrier_dock", IGNITION).specialSummons()
                        .condition(ctx -> fieldUp(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> ctx.state().player(ctx.controller()).hand(), 1,
                                (ctx, l) -> l.forEach(ctx::discard)))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && mine(ctx, c) && layer(c) && !c.isToken()
                                && !extraBeasts(ctx, c).isEmpty()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!fieldUp(ctx.source()) || !ctx.isStillValidTarget(t) || !up(t) || !mine(ctx, t)) return;
                            List<CardInstance> found = extraBeasts(ctx, t);
                            if (found.isEmpty()) return;
                            CardInstance x = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.xyzSummonOnMonster(x, t, ctx.choosePosition(x));
                        }),
                on("carrier_combine", IGNITION).specialSummons()
                        .condition(ctx -> fieldUp(ctx.source()) && !extraKing(ctx).isEmpty())
                        .cost(Cost.sending(Cost.of(ctx -> fieldUp(ctx.source()), ctx -> ctx.sendToGraveyard(ctx.source()))))
                        .target(Targeting.exactly(3, (ctx, c) -> (up(c) && mine(ctx, c) || c.zone() == ZoneType.GRAVEYARD
                                && c.owner == ctx.controller()) && beastXyz(c))
                                .withSetRule((ctx, set) -> names(set).size() == 3))
                        .resolve(ctx -> {
                            List<CardInstance> king = extraKing(ctx);
                            if (king.isEmpty()) return;
                            CardInstance magnus = king.getFirst();
                            if (!ctx.specialSummonFromExtra(magnus, ctx.choosePosition(magnus))) return;
                            for (CardInstance beast : ctx.targets().stream().filter(ctx::isStillValidTarget).toList()) {
                                List<CardInstance> units = List.copyOf(beast.overlayUnits());
                                for (CardInstance u : units) ctx.attachMaterial(u, magnus);
                                ctx.attachMaterial(beast, magnus);
                            }
                        }));

        // Super Quantal Mech Sword - Magnaslayer
        CardFilter quantXyz = (ctx, c) -> up(c) && isXyz(c) && quant(c) && mine(ctx, c);
        card(r, 47819246L,
                on("activate", CARD_ACTIVATION).allowedInDamageStep()
                        .condition(ctx -> ctx.state().damageTiming() == null || ctx.state().damageTiming().ordinal()
                                < com.ygocraft.engine.phase.DamageStepTiming.CALCULATION.ordinal())
                        .target(Targeting.exactly(1, quantXyz))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && quantXyz.test(ctx, t)) ctx.equip(ctx.source(), t, 0, 0);
                        }),
                rule("slayer_only", RestrictionKind.DESTROYED_UNLESS, (ctx, c) -> {
                    CardInstance m = ctx.equippedMonster(ctx.source());
                    return m == null || quantXyz.test(ctx, m);
                }),
                on("slayer_atk", CONTINUOUS).scalingAura((ctx, c) -> c == ctx.equippedMonster(ctx.source()),
                        ctx -> {
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            return m == null || !isXyz(m) ? 0 : 100 * m.data.monster().rank();
                        }, ctx -> 0),
                rule("slayer_pierce", RestrictionKind.PIERCING, (ctx, c) -> c == ctx.equippedMonster(ctx.source())),
                on("slayer_triple", QUICK)
                        .condition(ctx -> fieldUp(ctx.source()) && ctx.state().turnPlayer() == ctx.controller()
                                && ctx.state().phase() == com.ygocraft.engine.phase.Phase.BATTLE
                                && ctx.state().damageTiming() == null && ctx.equippedMonster(ctx.source()) != null)
                        .cost(Cost.sending(Cost.of(ctx -> fieldUp(ctx.source()) && ctx.equippedMonster(ctx.source()) != null,
                                ctx -> {
                                    ctx.setCostValue(ctx.equippedMonster(ctx.source()).uid);
                                    ctx.sendToGraveyard(ctx.source());
                                })))
                        .resolve(ctx -> {
                            CardInstance m = ctx.state().card(ctx.costValue());
                            if (m != null && up(m)) ctx.allowAttacks(m, 3);
                        }));
    }

    private static List<CardInstance> extraBeasts(EffectContext ctx, CardInstance base) {
        return ctx.state().player(ctx.controller()).extraDeck().stream()
                .filter(c -> beastXyz(c) && ctx.hasAttribute(c, ctx.attribute(base))).toList();
    }

    private static List<CardInstance> extraKing(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).extraDeck().stream()
                .filter(c -> Filters.hasName(c, KING) && ctx.canBeSpecialSummonedFromExtra(c)).toList();
    }
}
