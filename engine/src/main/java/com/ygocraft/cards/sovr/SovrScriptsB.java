package com.ygocraft.cards.sovr;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.card.Attribute;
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
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.cards.rgbt.RgbtScriptsD.upkeep;
import static com.ygocraft.cards.rgbt.RgbtScriptsD.upkeepRace;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Stardust Overdrive (et HA01, SDWS, SOVR SP), lot B. */
final class SovrScriptsB {
    private static final String KOAKI = "Koa'ki Meiru";
    private static final String CORE = "Iron Core of Koa'ki Meiru";

    private SovrScriptsB() {}

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean koaki(CardInstance c) { return Filters.isArchetype(c, KOAKI); }

    private static List<CardInstance> cores(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> Filters.hasName(c, CORE)).toList();
    }

    private static boolean onField(CardInstance c) { return c.zone().isOnField(); }

    static void register(CardScriptRegistry r) {
        // Koa'ki Meiru Beetle
        add(r, 39037517L, upkeepRace(MonsterRace.INSECT),
                on("pin", TRIGGER).when((ctx, e) -> monsterUp(ctx.source()) && lightDarkAttacker(ctx, e) != null)
                        .resolve(ctx -> {
                            for (DuelEvent e : ctx.triggerEvents()) {
                                CardInstance c = lightDarkAttacker(ctx, e);
                                if (c != null) ctx.changePosition(c, BattlePosition.FACE_UP_DEFENSE);
                            }
                        }));

        // Koa'ki Meiru Sea Panther
        add(r, 74576482L, upkeep("ygocraft.option.koaki_reveal", c -> c.data.isMonster() && c.data.monster().attribute() == Attribute.WATER),
                on("recall", IGNITION).oncePerTurn().condition(ctx -> monsterUp(ctx.source()))
                        .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_graveyard", SovrScriptsB::cores, 1, (ctx, l) -> ctx.sendToGraveyard(l.getFirst()))))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && ctx.isSpellCard(c)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.sendToDeckTop(ctx.target(0)); }));

        // Koa'ki Meiru Rooklord
        add(r, 10060427L, upkeepRace(MonsterRace.WARRIOR),
                on("one_tribute", CONTINUOUS).restriction(RestrictionKind.MAY_TRIBUTE_ONE_IF, (ctx, c) -> koaki(c)),
                on("purge", TRIGGER).optional().destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .destroysSpellTraps(ctx -> true)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE))
                        .cost(Cost.choose("ygocraft.select.banish_graveyard",
                                ctx -> !ctx.canBanishFromGraveyard() ? List.of() : me(ctx).graveyard().stream().filter(SovrScriptsB::koaki).toList(),
                                1, (ctx, l) -> ctx.banish(l.getFirst())))
                        .target(new Targeting(1, 2, (ctx, c) -> onField(c) && c.controller() == ctx.opponent()))
                        .resolve(ctx -> ctx.destroyAll(ctx.targets().stream().filter(ctx::isStillValidTarget).toList())));

        // Iron Core Armor
        CardFilter koakiUp = Filters.faceUpMonster().and((ctx, c) -> koaki(c));
        r.register(new SimpleScript(20457551L, List.of(MrdScripts.equipActivation(koakiUp, 0, 0), LobScripts.equipOnlyTo(koakiUp),
                on("sap", CONTINUOUS).scalingAura((ctx, c) -> {
                    CardInstance m = ctx.equippedMonster(ctx.source()), a = ctx.attacker(), t = ctx.attackTarget();
                    return ctx.state().damageTiming() == DamageStepTiming.CALCULATION && m != null && a != null && t != null
                            && (a == m && c == t || t == m && c == a);
                }, ctx -> {
                    CardInstance m = ctx.equippedMonster(ctx.source());
                    return m == null ? 0 : -100 * ctx.level(m);
                }, ctx -> 0).build(),
                on("instead", CONTINUOUS).restriction(RestrictionKind.OPTIONAL_DESTROYED_INSTEAD,
                        (ctx, c) -> ctx.state().phase() == Phase.END && c == ctx.equippedMonster(ctx.source())).build())));

        // Nega-Ton Corepanel
        add(r, 55117418L, on("activate", CARD_ACTIVATION).threatensMonsters(MonsterThreat.NEGATED_MONSTER)
                .condition(ctx -> {
                    var l = ctx.respondingTo();
                    return l != null && l.source().data.isMonster() && l.effect().type() != CARD_ACTIVATION
                            && me(ctx).monsters().stream().anyMatch(m -> m.isFaceUp() && koaki(m))
                            && me(ctx).graveyard().stream().anyMatch(c -> Filters.hasName(c, CORE));
                })
                .resolve(ctx -> { if (ctx.respondingTo() != null) ctx.negateActivation(ctx.respondingTo()); }));

        // Koa'ki Meiru Maximus
        add(r, 65026212L,
                on("procedure", CONTINUOUS).banishingProcedure(1, (ctx, c) -> Filters.hasName(c, CORE)),
                on("from_hand", CONTINUOUS).restriction(RestrictionKind.PROCEDURE_BANISHES_FROM_HAND, Filters.self()),
                on("only", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, Filters.self()),
                on("upkeep", TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END
                                && ctx.state().turnPlayer() == ctx.controller() && monsterUp(ctx.source()))
                        .resolve(ctx -> {
                            if (!monsterUp(ctx.source())) return;
                            List<CardInstance> food = me(ctx).hand().stream()
                                    .filter(c -> Filters.hasName(c, CORE) || c.data.isMonster() && koaki(c)).toList();
                            List<CardInstance> sent = food.isEmpty() ? food : ctx.select("ygocraft.select.koaki_maximus", food, 0, 1);
                            if (sent.isEmpty()) ctx.destroy(ctx.source());
                            else ctx.sendToGraveyard(sent.getFirst());
                        }),
                on("crush", IGNITION).oncePerTurn().destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .destroysSpellTraps(ctx -> true)
                        .condition(ctx -> monsterUp(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> onField(c) && c.controller() == ctx.opponent()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }));

        // Stardust Xiaolong
        add(r, 68543408L,
                on("grave_follow", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> ctx.source().zone() == ZoneType.GRAVEYARD && e instanceof DuelEvent.Summoned s
                                && s.type() == SummonType.SYNCHRO && s.player() == ctx.controller()
                                && ctx.state().card(s.uid()) != null && Filters.hasName(ctx.state().card(s.uid()), "Stardust Dragon"))
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.GRAVEYARD)
                                ctx.specialSummon(ctx.source(), ctx.controller(), BattlePosition.FACE_UP_ATTACK);
                        }),
                on("sturdy", CONTINUOUS).restriction(RestrictionKind.ONCE_PER_TURN_BATTLE_INDESTRUCTIBLE, Filters.self()));

        // Shutendoji : « once per turn » commun aux deux effets.
        add(r, 65422840L,
                on("feast", IGNITION).drawsCards()
                        .condition(ctx -> monsterUp(ctx.source()) && !ctx.usedThisTurn("shuten") && !me(ctx).deck().isEmpty())
                        .cost(Cost.choose("ygocraft.select.banish_graveyard",
                                ctx -> ctx.banishableGraveyardMonsters((c2, c) -> ctx.race(c) == MonsterRace.ZOMBIE), 2, (ctx, l) -> {
                                    ctx.markUsedThisTurn("shuten");
                                    l.forEach(ctx::banish);
                                }))
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)),
                on("return", IGNITION)
                        .condition(ctx -> monsterUp(ctx.source()) && !ctx.usedThisTurn("shuten"))
                        .cost(Cost.of(ctx -> !ctx.usedThisTurn("shuten"), ctx -> ctx.markUsedThisTurn("shuten")))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.BANISHED && c.owner == ctx.controller()
                                && c.isFaceUp() && c.data.isMonster() && ctx.race(c) == MonsterRace.ZOMBIE))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.sendToDeckTop(ctx.target(0)); }));

        // Blizzard Warrior
        add(r, 96565487L, on("scry", TRIGGER).allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() != ctx.source().uid
                        && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == d.uid() && c.owner == ctx.opponent()))
                .resolve(ctx -> {
                    List<CardInstance> deck = ctx.state().player(ctx.opponent()).deck();
                    if (deck.isEmpty()) return;
                    CardInstance top = deck.getFirst();
                    if (!ctx.selectRevealed("ygocraft.select.deck_bottom_peek", List.of(top), 0, 1).isEmpty()) ctx.sendToDeckBottom(top);
                }));

        // Featherizer
        add(r, 32271987L, on("molt", TRIGGER).optional().drawsCards().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD)
                .condition(ctx -> !geminis(ctx).isEmpty() && me(ctx).deck().size() >= 2)
                .resolve(ctx -> {
                    List<CardInstance> found = geminis(ctx);
                    if (found.isEmpty()) return;
                    ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_graveyard", found, 1, 1).getFirst());
                    ctx.shuffleDeck(ctx.controller());
                    ctx.draw(ctx.controller(), 1);
                }));

        // Metabo-Shark
        add(r, 37792478L, on("diet", TRIGGER).optional()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                        && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE))
                .target(Targeting.exactly(2, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                        && c.data.isMonster() && ctx.race(c) == MonsterRace.FISH))
                .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).toList()
                        .forEach(c -> ctx.shuffleIntoDeckOf(c, c.owner))));

        // Energy Bravery
        add(r, 72631243L, on("guard", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT,
                (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller() && c.isGemini() && !c.isDormantGemini()));

        // Gemini Spark
        add(r, 33846209L, on("activate", CARD_ACTIVATION).drawsCards().destroysTargets()
                .threatensMonsters(MonsterThreat.TARGETED_MONSTER).destroysSpellTraps(ctx -> true)
                .cost(Cost.choose("ygocraft.select.tribute", ctx -> me(ctx).monsters().stream()
                        .filter(m -> m.isFaceUp() && m.isGemini() && ctx.level(m) == 4).toList(), 1, (ctx, l) -> ctx.tribute(l.getFirst())))
                .target(Targeting.exactly(1, (ctx, c) -> onField(c) && c != ctx.source()).chosenAfterCost())
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && ctx.destroy(t)) ctx.draw(ctx.controller(), 1);
                }));

        // Commander Gottoms, Swordmaster
        add(r, 53388413L, on("banner", CONTINUOUS).scalingAura((ctx, c) -> monsterUp(c) && c.controller() == ctx.controller()
                && Filters.isArchetype(c, "Saber"), ctx -> 400, ctx -> 0));
    }

    private static CardInstance lightDarkAttacker(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.Summoned s) || !s.type().isSpecial()) return null;
        CardInstance c = ctx.state().card(s.uid());
        return c != null && monsterUp(c) && c.position().isAttack()
                && (ctx.hasAttribute(c, Attribute.LIGHT) || ctx.hasAttribute(c, Attribute.DARK)) ? c : null;
    }

    private static List<CardInstance> geminis(EffectContext ctx) {
        return me(ctx).deck().stream().filter(CardInstance::isGemini).toList();
    }
}
