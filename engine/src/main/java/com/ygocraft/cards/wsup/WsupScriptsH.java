package com.ygocraft.cards.wsup;

import com.ygocraft.engine.card.MonsterRace;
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
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

import static com.ygocraft.engine.effect.EffectType.*;

/** World Superstars, lot H. */
final class WsupScriptsH {
    private WsupScriptsH() {}

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static boolean up(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static List<CardInstance> mine(EffectContext ctx) { return ctx.state().player(ctx.controller()).monsters(); }

    private static List<CardInstance> deck(EffectContext ctx) { return ctx.state().player(ctx.controller()).deck(); }

    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }

    private static final String TOKEN = "Mecha Phantom Beast Token", BEAST = "Mecha Phantom Beast";

    private static List<CardInstance> tokens(EffectContext ctx) {
        return mine(ctx).stream().filter(c -> c.isToken() && Filters.hasName(c, TOKEN) && ctx.canBeTributed(c)).toList();
    }

    private static List<CardInstance> quickPlays(EffectContext ctx) {
        return deck(ctx).stream().filter(c -> c.data.isSpell() && c.data.spellType() == com.ygocraft.engine.card.SpellType.QUICK_PLAY).toList();
    }

    private static List<CardInstance> heroes(EffectContext ctx) {
        return deck(ctx).stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, "Elemental HERO")
                && !Filters.hasName(c, "Elemental HERO Blazeman") && ctx.canReachGraveyard(c)).toList();
    }

    private static List<CardInstance> polymerizations(EffectContext ctx) {
        return deck(ctx).stream().filter(c -> Filters.hasName(c, "Polymerization")).toList();
    }

    private static boolean ghostrick(CardInstance c) { return Filters.isArchetype(c, "Ghostrick"); }

    private static List<CardInstance> ghostrickSpellTraps(EffectContext ctx) {
        return deck(ctx).stream().filter(c -> ghostrick(c) && !c.data.isMonster()).toList();
    }

    private static List<CardInstance> earthInDeck(EffectContext ctx) {
        return deck(ctx).stream().filter(c -> c.data.isMonster() && c.data.monster().attribute() == com.ygocraft.engine.card.Attribute.EARTH
                && ctx.canBeSpecialSummoned(c)).toList();
    }

    /** Monstre détruit au combat par la source, encore sur la liste de ce tour (sinon null). */
    private static CardInstance killed(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.CardDestroyed d) || !d.byBattle() || d.uid() == ctx.source().uid) return null;
        return ctx.destroyedByBattleThisTurn(ctx.source()).stream().filter(c -> c.uid == d.uid()).findFirst().orElse(null);
    }

    static void register(CardScriptRegistry r) {
        // Mecha Phantom Beast Jaculuslan
        add(r, 26949946L,
                on("hunt", TRIGGER).optional().makesDiscard()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.SYNCHRO)
                        .condition(ctx -> !tokens(ctx).isEmpty() && !ctx.state().player(ctx.opponent()).hand().isEmpty())
                        .cost(Cost.chooseUpTo("ygocraft.select.tribute_cost", WsupScriptsH::tokens,
                                (java.util.function.ToIntFunction<EffectContext>) ctx -> Math.min(tokens(ctx).size(), ctx.state().player(ctx.opponent()).hand().size()),
                                (ctx, chosen) -> {
                                    chosen.forEach(ctx::tribute);
                                    ctx.setCostValue(chosen.size());
                                }))
                        .resolve(ctx -> ctx.discardRandom(ctx.opponent(), ctx.costValue())),
                on("guard_battle", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE,
                        (ctx, c) -> c != ctx.source() && c.controller() == ctx.controller() && monsterUp(c) && Filters.isArchetype(c, BEAST)),
                on("guard_effect", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT,
                        (ctx, c) -> c != ctx.source() && c.controller() == ctx.controller() && monsterUp(c) && Filters.isArchetype(c, BEAST)),
                on("legacy", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> {
                            CardInstance me = ctx.source();
                            return e instanceof DuelEvent.CardDestroyed d && d.uid() == me.uid
                                    && ctx.controllerWhenItLeftTheField(me) == me.owner && ctx.destroyedBy(me) != me.owner;
                        })
                        .condition(ctx -> !quickPlays(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = quickPlays(ctx);
                            if (found.isEmpty()) return;
                            ctx.setFromHand(ctx.select("ygocraft.select.set_card", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Elemental HERO Blazeman (1 effet par tour, les deux confondus : clé commune avant le '#')
        add(r, 63060238L,
                on("blaze#add", TRIGGER).optional().hardOncePerTurn()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() != SummonType.FLIP)
                        .condition(ctx -> !polymerizations(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = polymerizations(ctx);
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
                            ctx.returnToHand(c);
                            ctx.reveal(c);
                            ctx.shuffleDeck(ctx.controller());
                        }),
                on("blaze#send", IGNITION).hardOncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()) && !heroes(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = heroes(ctx);
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.send_graveyard", found, 1, 1).getFirst();
                            ctx.sendToGraveyard(c);
                            ctx.shuffleDeck(ctx.controller());
                            if (c.zone() != ZoneType.GRAVEYARD || !monsterUp(ctx.source())) return;
                            CardInstance me = ctx.source();
                            ctx.changeAttribute(me, c.data.monster().attribute(), true);
                            ctx.setFinalAtkThisTurn(me, Math.max(0, c.data.monster().atk()));
                            ctx.setFinalDefThisTurn(me, Math.max(0, c.data.monster().def()));
                            ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING,
                                    (x, s) -> !(s.data.isMonster() && s.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.FUSION));
                        }));

        // Ghostrick Angel of Mischief
        add(r, 53334641L,
                on("win", CONTINUOUS).winCondition(ctx -> monsterUp(ctx.source()) && ctx.source().overlayUnits().size() == 10),
                on("prank", IGNITION).oncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()) && !ghostrickSpellTraps(ctx).isEmpty())
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            List<CardInstance> found = ghostrickSpellTraps(ctx);
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
                            ctx.returnToHand(c);
                            ctx.reveal(c);
                            ctx.shuffleDeck(ctx.controller());
                        }),
                on("feather", IGNITION).oncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()) && ctx.state().player(ctx.controller()).hand().stream().anyMatch(WsupScriptsH::ghostrick))
                        .resolve(ctx -> {
                            List<CardInstance> found = ctx.state().player(ctx.controller()).hand().stream().filter(WsupScriptsH::ghostrick).toList();
                            if (found.isEmpty() || !monsterUp(ctx.source())) return;
                            ctx.attachMaterial(ctx.select("ygocraft.select.attach_material", found, 1, 1).getFirst(), ctx.source());
                        }));

        // BOXer
        add(r, 61156777L,
                on("count", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> {
                            CardInstance v = killed(ctx, e);
                            return v != null && v.zone() == ZoneType.GRAVEYARD;
                        })
                        .resolve(ctx -> {
                            if (monsterUp(ctx.source())) ctx.setCardCounter(ctx.source(), "shown_counter", ctx.cardCounter(ctx.source(), "shown_counter") + 1);
                        }),
                on("knockout", IGNITION).specialSummons()
                        .condition(ctx -> monsterUp(ctx.source()) && ctx.cardCounter(ctx.source(), "shown_counter") >= 2 && !earthInDeck(ctx).isEmpty())
                        .cost(Cost.sending(Cost.of(ctx -> monsterUp(ctx.source()) && ctx.cardCounter(ctx.source(), "shown_counter") >= 2,
                                ctx -> ctx.sendToGraveyard(ctx.source()))))
                        .resolve(ctx -> {
                            List<CardInstance> found = earthInDeck(ctx);
                            if (!room(ctx) || found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                            ctx.shuffleDeck(ctx.controller());
                        }),
                on("guard", CONTINUOUS).restriction(RestrictionKind.MAY_REMOVE_COUNTER_INSTEAD, (ctx, c) -> c == ctx.source()));

        // Jolt Counter
        add(r, 8316565L, on("activate", CARD_ACTIVATION).allowedInDamageStep().threatensMonsters(EffectParts.MonsterThreat.NEGATED_MONSTER)
                .condition(ctx -> {
                    var l = ctx.respondingTo();
                    return ctx.state().phase() == Phase.BATTLE && l != null
                            && (l.effect().type() == CARD_ACTIVATION || l.source().data.isMonster())
                            && mine(ctx).stream().anyMatch(c -> c.isFaceUp() && Filters.isArchetype(c, "Battlin' Boxer"));
                })
                .resolve(ctx -> { if (ctx.respondingTo() != null) ctx.negateActivation(ctx.respondingTo()); }));

        // Planckton
        add(r, 10282757L, on("activate", CARD_ACTIVATION)
                .resolve(ctx -> {
                    ctx.restrictThisTurn(RestrictionKind.STATS_PLUS_500, (x, c) -> c.data.isMonster() && c.data.monster().isXyz() && c.rank() <= 3);
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK, (x, c) -> c.data.isMonster() && c.data.monster().isXyz() && c.rank() >= 4);
                }));
    }
}
