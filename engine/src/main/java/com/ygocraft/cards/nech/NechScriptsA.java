package com.ygocraft.cards.nech;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.StatAura;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.summon.SummonType;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** The New Challengers, lot A. */
final class NechScriptsA {
    private NechScriptsA() {}

    private static final String NORMAL_SUMMONED = "nech_normal_summoned";

    static void register(CardScriptRegistry r) {
        performapals(r);
        melodious(r);
        others(r);
    }

    // ------------------------------------------------------------------ aides

    private static EffectDefinition.Builder on(String key, EffectType type) {
        return EffectDefinition.builder(key, type);
    }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter affected) {
        return on(key, EffectType.CONTINUOUS).restriction(kind, affected);
    }

    private static void card(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Stream.of(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static boolean up(CardInstance c) { return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean pendulum(CardInstance c) { return c.data.isMonster() && c.data.monster().isPendulum(); }

    private static boolean freeZone(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }

    private static List<CardInstance> hand(EffectContext ctx) { return ctx.state().player(ctx.controller()).hand(); }

    private static List<CardInstance> deck(EffectContext ctx) { return ctx.state().player(ctx.controller()).deck(); }

    private static List<CardInstance> grave(EffectContext ctx) { return ctx.state().player(ctx.controller()).graveyard(); }

    private static List<CardInstance> monsters(EffectContext ctx, int p) { return ctx.state().player(p).monsters(); }

    private static boolean is(CardInstance c, String archetype) { return Filters.isArchetype(c, archetype); }

    private static List<CardInstance> scales(EffectContext ctx) {
        return Stream.concat(ctx.state().player(0).pendulumScales().stream(), ctx.state().player(1).pendulumScales().stream()).toList();
    }

    /** « When this card is Normal Summoned » (Sacrifice compris). */
    private static boolean normalSummoned(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE);
    }

    /** Retient le tour de l'Invocation Normale (« if this card was Normal Summoned this turn »). */
    private static EffectDefinition.Builder rememberNormalSummon() {
        return on("summon_turn", EffectType.CONTINUOUS).onEvent(EffectParts.EventListener.evenIfNegated((ctx, e) -> {
            if (normalSummoned(ctx, e)) ctx.setCardCounter(ctx.source(), NORMAL_SUMMONED, ctx.state().turnNumber());
        }));
    }

    private static boolean wasNormalSummonedThisTurn(EffectContext ctx) {
        return ctx.cardCounter(ctx.source(), NORMAL_SUMMONED) == ctx.state().turnNumber();
    }

    private static void specialSummonOne(EffectContext ctx, List<CardInstance> found) {
        if (found.isEmpty() || !freeZone(ctx)) return;
        CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
        boolean fromDeck = c.zone() == ZoneType.DECK;
        ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
        if (fromDeck) ctx.shuffleDeck(ctx.controller());
    }

    // ------------------------------------------------------------------ « Performapal » et Rescue Hamster

    private static void performapals(CardScriptRegistry r) {
        // Performapal Cheermole
        card(r, 17857780L,
                on("pend_mole", EffectType.CONTINUOUS).scalingAura((ctx, c) -> up(c) && c.controller() == ctx.controller()
                        && pendulum(c), ctx -> 300, ctx -> 0),
                on("mole_shift", EffectType.IGNITION).hardOncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && ctx.effectiveAtk(c) != ctx.originalAtk(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t)) return;
                            int diff = ctx.effectiveAtk(t) - ctx.originalAtk(t);
                            if (diff != 0) ctx.modifyStats(t, diff > 0 ? 1000 : -1000, 0);
                        }));

        // Performapal Trampolynx
        card(r, 43241495L,
                on("pend_lynx", EffectType.TRIGGER).optional().hardOncePerTurn()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.type() == SummonType.PENDULUM
                                && s.player() == ctx.controller() && ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().isFaceUp())
                        .target(Targeting.exactly(1, (ctx, c) -> scales(ctx).contains(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.isStillValidTarget(t)) ctx.returnToHand(t);
                        }),
                on("lynx_bounce", EffectType.TRIGGER).optional()
                        .when(NechScriptsA::normalSummoned)
                        .target(Targeting.exactly(1, (ctx, c) -> scales(ctx).contains(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.returnToHand(t);
                        }));

        // Performapal Revival
        card(r, 5672432L, on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep().specialSummons()
                .condition(ctx -> freeZone(ctx) && !revivals(ctx).isEmpty() && ctx.recentEvents().stream().anyMatch(e -> {
                    if (!(e instanceof DuelEvent.CardDestroyed d)) return false;
                    CardInstance c = ctx.state().card(d.uid());
                    return c != null && ctx.zoneWhenItLeftTheField(c) == ZoneType.MONSTER_ZONE
                            && ctx.controllerWhenItLeftTheField(c) == ctx.controller();
                }))
                .resolve(ctx -> specialSummonOne(ctx, revivals(ctx))));

        // Rescue Hamster
        card(r, 50485594L,
                on("pend_recover", EffectType.IGNITION)
                        .condition(ctx -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().isFaceUp() && !pairs(ctx).isEmpty()
                                && !ctx.usedOncePerDuel("nech_hamster"))
                        .cost(Cost.of(ctx -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE, ctx -> {
                            ctx.markUsedOncePerDuel("nech_hamster");
                            ctx.banish(ctx.source());
                        }))
                        .resolve(ctx -> {
                            List<CardInstance> found = pairs(ctx);
                            if (found.isEmpty()) return;
                            CardInstance first = ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
                            CardInstance second = found.stream().filter(c -> c != first && c.data.name().equals(first.data.name())).findFirst().orElse(null);
                            if (second == null) return;
                            ctx.returnToHand(first);
                            ctx.returnToHand(second);
                        }),
                rememberNormalSummon(),
                on("litter", EffectType.IGNITION).specialSummons()
                        .condition(ctx -> up(ctx.source()) && wasNormalSummonedThisTurn(ctx) && ctx.canBeTributed(ctx.source())
                                && !litters(ctx).isEmpty() && freeZonesAfterTribute(ctx) >= 2)
                        .cost(Cost.tributeSelf())
                        .resolve(ctx -> {
                            List<CardInstance> models = litters(ctx);
                            if (models.isEmpty() || freeZones(ctx) < 2) return;
                            String name = ctx.select("ygocraft.select.same_name_model", models, 1, 1).getFirst().data.name();
                            List<CardInstance> two = named(ctx, name).subList(0, 2);
                            List<BattlePosition> pos = two.stream().map(ctx::choosePosition).toList();
                            List<CardInstance> done = new ArrayList<>();
                            for (int i = 0; i < 2; i++) {
                                CardInstance c = two.get(i);
                                int uid = c.uid;
                                if (ctx.specialSummon(c, ctx.controller(), pos.get(i))) done.add(ctx.state().card(uid));
                            }
                            for (CardInstance c : done) {
                                ctx.negateEffects(c);
                                ctx.destroyAtEndPhaseOfTurn(c, ctx.state().turnNumber());
                            }
                            ctx.shuffleDeck(ctx.controller());
                        }));
    }

    private static int freeZones(EffectContext ctx) {
        var ps = ctx.state().player(ctx.controller());
        return (int) java.util.stream.IntStream.range(0, 5).filter(ps::monsterZoneUsable).count();
    }

    private static int freeZonesAfterTribute(EffectContext ctx) { return freeZones(ctx) + 1; }

    private static List<CardInstance> revivals(EffectContext ctx) {
        return Stream.concat(hand(ctx).stream(), grave(ctx).stream())
                .filter(c -> c.data.isMonster() && is(c, "Performapal") && ctx.canBeSpecialSummoned(c)).toList();
    }

    /** Cartes Pendule face recto de l'Extra Deck ayant au moins un double. */
    private static List<CardInstance> pairs(EffectContext ctx) {
        List<CardInstance> up = ctx.state().player(ctx.controller()).extraDeck().stream()
                .filter(c -> c.isFaceUp() && pendulum(c)).toList();
        return up.stream().filter(c -> up.stream().anyMatch(o -> o != c && o.data.name().equals(c.data.name()))).toList();
    }

    private static List<CardInstance> named(EffectContext ctx, String name) {
        return deck(ctx).stream().filter(c -> c.data.name().equals(name) && ctx.canBeSpecialSummoned(c)).toList();
    }

    /** Pendules face recto de Niveau 5 ou moins de l'Extra Deck dont le Deck a 2 monstres du même nom. */
    private static List<CardInstance> litters(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).extraDeck().stream()
                .filter(c -> c.isFaceUp() && pendulum(c) && c.data.monster().level() <= 5 && named(ctx, c.data.name()).size() >= 2)
                .toList();
    }

    // ------------------------------------------------------------------ « Melodious »

    private static boolean melodiousMonster(CardInstance c) { return c.data.isMonster() && is(c, "Melodious"); }

    private static String canonWay(EffectContext ctx) { return "nech_canon:" + ctx.state().turnNumber(); }

    private static void melodious(CardScriptRegistry r) {
        // Canon the Melodious Diva
        card(r, 16021142L,
                on("procedure", EffectType.CONTINUOUS).handSpecialSummon(ctx -> !ctx.usedOncePerDuel(canonWay(ctx))
                        && monsters(ctx, ctx.controller()).stream().anyMatch(c -> c.isFaceUp() && melodiousMonster(c))),
                on("way", EffectType.CONTINUOUS).onEvent(EffectParts.EventListener.evenIfNegated((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && ctx.summonedByOwnProcedure(ctx.source()))
                        ctx.markUsedOncePerDuel(canonWay(ctx));
                })),
                on("canon_turn", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && melodiousMonster(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && up(t)) ctx.changePosition(t,
                                    t.position().isAttack() ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK);
                        }));

        // Serenade the Melodious Diva
        card(r, 42029847L,
                rule("double", RestrictionKind.DOUBLE_TRIBUTE, (ctx, summoned) -> ctx.race(summoned) == MonsterRace.FAIRY),
                on("encore", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.Summoned s) || s.uid() != ctx.source().uid || !s.type().isSpecial()
                            || !up(ctx.source())) return;
                    String once = "nech_serenade:" + ctx.state().turnNumber();
                    if (ctx.usedOncePerDuel(once)) return;
                    ctx.markUsedOncePerDuel(once);
                    ctx.allowExtraNormalSummon(c -> melodiousMonster(c));
                }));

        // Elegy the Melodious Diva
        card(r, 79514956L,
                rule("shield", RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, (ctx, c) -> up(c) && c.controller() == ctx.controller()
                        && melodiousMonster(c) && ctx.wasSpecialSummoned(c)),
                on("choir", EffectType.CONTINUOUS).aura(new StatAura((ctx, c) -> up(c) && c.controller() == ctx.controller()
                        && ctx.race(c) == MonsterRace.FAIRY && ctx.wasSpecialSummoned(ctx.source()), 300, 0)));

        // Shopina the Melodious Maestra
        card(r, 5908650L, on("shop", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.of(ctx -> !ctx.activatedMonsterEffectOfOtherAttributeThisTurn(ctx.controller(), Attribute.LIGHT),
                        ctx -> ctx.restrictThisTurn(RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED,
                                (c2, c) -> c.controller() == c2.controller() && c.zone() != ZoneType.SPELL_TRAP_ZONE
                                        && !c2.hasAttribute(c, Attribute.LIGHT))))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                        && ctx.race(c) == MonsterRace.FAIRY && ctx.hasAttribute(c, Attribute.LIGHT)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.zone() == ZoneType.GRAVEYARD) ctx.returnToHand(t);
                }));

        // 1st Movement Solo
        card(r, 44256816L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                .condition(ctx -> monsters(ctx, ctx.controller()).isEmpty() && freeZone(ctx) && !soloists(ctx).isEmpty())
                .cost(Cost.of(ctx -> !ctx.specialSummonedOutsideArchetypeThisTurn(ctx.controller(), "Melodious"),
                        ctx -> ctx.restrictThisTurn(RestrictionKind.SPECIAL_SUMMON_BLOCKED,
                                (c2, c) -> c.controller() == c2.controller() && !is(c, "Melodious"))))
                .resolve(ctx -> specialSummonOne(ctx, soloists(ctx))));
    }

    private static List<CardInstance> soloists(EffectContext ctx) {
        return Stream.concat(hand(ctx).stream(), deck(ctx).stream())
                .filter(c -> melodiousMonster(c) && ctx.levelAtMost(c, 4) && ctx.canBeSpecialSummoned(c)).toList();
    }

    // ------------------------------------------------------------------ autres

    private static List<CardInstance> fortresses(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>();
        for (DuelEvent e : ctx.triggerEvents()) {
            if (!(e instanceof DuelEvent.CardMoved m) || !m.from().isOnField() || m.to() != ZoneType.GRAVEYARD) continue;
            CardInstance c = ctx.state().card(m.uid());
            if (fallenFortress(ctx, c) && !out.contains(c)) out.add(c);
        }
        return out;
    }

    private static boolean fallenFortress(EffectContext ctx, CardInstance c) {
        return c != null && c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && Filters.hasName(c, "Machina Fortress")
                && ctx.controllerWhenItLeftTheField(c) == ctx.controller() && ctx.wasFaceUpWhenItLeftTheField(c);
    }

    private static List<CardInstance> machinas(EffectContext ctx) {
        return Stream.concat(hand(ctx).stream(), deck(ctx).stream()).filter(c -> c.data.isMonster() && is(c, "Machina")
                && !Filters.hasName(c, "Machina Megaform") && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> handSpells(EffectContext ctx) {
        return hand(ctx).stream().filter(c -> c.data.isSpell()).toList();
    }

    private static List<CardInstance> continuousSpells(EffectContext ctx) {
        return deck(ctx).stream().filter(c -> c.data.isSpell() && c.data.spellType() == SpellType.CONTINUOUS).toList();
    }

    private static List<CardInstance> bigMachines(EffectContext ctx) {
        return deck(ctx).stream().filter(c -> c.data.isMonster() && c.data.monster().level() == 10
                && ctx.race(c) == MonsterRace.MACHINE && ctx.hasAttribute(c, Attribute.EARTH)).toList();
    }

    private static boolean aesir(EffectContext ctx) {
        return Stream.concat(monsters(ctx, 0).stream(), monsters(ctx, 1).stream()).anyMatch(c -> c.isFaceUp() && is(c, "Aesir"));
    }

    private static List<CardInstance> sorcerers(EffectContext ctx) {
        return Stream.concat(hand(ctx).stream(), deck(ctx).stream()).filter(c -> c.data.isMonster() && c.data.isNormalMonster()
                && ctx.race(c) == MonsterRace.SPELLCASTER && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static int levels(EffectContext ctx, int p) {
        return monsters(ctx, p).stream().filter(CardInstance::isFaceUp).mapToInt(ctx::level).sum();
    }

    private static void others(CardScriptRegistry r) {
        // Ebon Illusion Magician
        card(r, 96471335L,
                on("illusion_call", EffectType.IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && freeZone(ctx) && !sorcerers(ctx).isEmpty())
                        .cost(Cost.detach(1))
                        .resolve(ctx -> specialSummonOne(ctx, sorcerers(ctx))),
                on("illusion_vanish", EffectType.TRIGGER).optional().hardOncePerTurn()
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.AttackDeclared a) || !up(ctx.source())) return false;
                            CardInstance attacker = ctx.state().card(a.attackerUid());
                            return attacker != null && attacker.data.isNormalMonster() && ctx.race(attacker) == MonsterRace.SPELLCASTER;
                        })
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.banish(t);
                        }));

        // Fenrir the Nordic Wolf
        card(r, 91697229L,
                on("procedure", EffectType.CONTINUOUS).opponentFieldSpecialSummon(new EffectParts.NoMaterials(
                        ctx -> ctx.state().phase() == Phase.MAIN2 && aesir(ctx))),
                rule("defense", RestrictionKind.PROCEDURE_IN_DEFENSE, (ctx, c) -> c == ctx.source()),
                rule("leash", RestrictionKind.DESTROYED_UNLESS, (ctx, c) -> aesir(ctx)),
                rule("blood", RestrictionKind.BOTH_TAKE_BATTLE_DAMAGE, (ctx, c) -> c == ctx.source()),
                on("fenrir_charge", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.BATTLE && p.step() == BattleStep.START
                                && ctx.state().turnPlayer() == ctx.controller() && up(ctx.source()))
                        .resolve(ctx -> List.copyOf(monsters(ctx, ctx.controller())).stream().filter(c -> c.position().isDefense())
                                .toList().forEach(c -> ctx.changePosition(c, BattlePosition.FACE_UP_ATTACK))));

        // Machina Megaform
        card(r, 51617185L,
                on("mega#field", EffectType.IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && ctx.canBeTributed(ctx.source()) && !machinas(ctx).isEmpty())
                        .cost(Cost.tributeSelf())
                        .resolve(ctx -> specialSummonOne(ctx, machinas(ctx))),
                on("grave_mega#grave", EffectType.TRIGGER).optional().hardOncePerTurn().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.from().isOnField() && m.to() == ZoneType.GRAVEYARD
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.state().battleStep() != BattleStep.DAMAGE
                                && fallenFortress(ctx, ctx.state().card(m.uid()))
                                && ctx.triggerEvents().stream().noneMatch(o -> o instanceof DuelEvent.CardMoved s && s.uid() == ctx.source().uid))
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && freeZone(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.banish", NechScriptsA::fortresses, 1,
                                (ctx, chosen) -> ctx.banish(chosen.getFirst())))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (self.zone() == ZoneType.GRAVEYARD && freeZone(ctx) && ctx.canBeSpecialSummoned(self))
                                ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self));
                        }));

        // Ruffian Railcar
        card(r, 24919805L,
                on("whistle", EffectType.IGNITION).oncePerTurn().inflictsDamage(DamageThreat.OPPONENT)
                        .condition(ctx -> up(ctx.source()) && ctx.state().phase() == Phase.MAIN1)
                        .cost(Cost.of(ctx -> ctx.state().phase() == Phase.MAIN1,
                                ctx -> ctx.restrictThisTurn(RestrictionKind.NO_BATTLE_PHASE, (x, c) -> true)))
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 500)),
                on("grave_freight", EffectType.TRIGGER).optional().hardOncePerTurn()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.sentToGraveyardThisTurn(ctx.source()))
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !bigMachines(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = bigMachines(ctx);
                            if (found.isEmpty()) return;
                            ctx.returnToHand(ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Watch Dog
        card(r, 86889202L,
                rememberNormalSummon(),
                on("fetch", EffectType.IGNITION).hardOncePerTurn()
                        .condition(ctx -> up(ctx.source()) && ctx.state().phase() == Phase.MAIN2 && wasNormalSummonedThisTurn(ctx)
                                && ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0 && !continuousSpells(ctx).isEmpty())
                        .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_graveyard",
                                ctx -> ctx.specialSummonedThisTurn(ctx.controller()) ? List.of() : handSpells(ctx), 1,
                                (ctx, chosen) -> {
                                    ctx.sendToGraveyard(chosen.getFirst());
                                    ctx.restrictThisTurn(RestrictionKind.SPECIAL_SUMMON_BLOCKED, (c2, c) -> c.controller() == c2.controller());
                                })))
                        .resolve(ctx -> {
                            List<CardInstance> found = continuousSpells(ctx);
                            if (found.isEmpty() || ctx.state().player(ctx.controller()).freeSpellTrapZone() < 0) return;
                            ctx.setFromHand(ctx.select("ygocraft.select.set_st_from_deck", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Magical Star Illusion
        card(r, 18752707L, on("activate", EffectType.CARD_ACTIVATION)
                .condition(ctx -> {
                    int mine = monsters(ctx, ctx.controller()).size(), theirs = monsters(ctx, ctx.opponent()).size();
                    return theirs > 0 && mine <= theirs
                            && Stream.concat(monsters(ctx, 0).stream(), monsters(ctx, 1).stream()).anyMatch(CardInstance::isFaceUp);
                })
                .resolve(ctx -> {
                    int[] bonus = {levels(ctx, 0) * 100, levels(ctx, 1) * 100};
                    for (int p = 0; p < 2; p++)
                        for (CardInstance c : List.copyOf(monsters(ctx, p)))
                            if (c.isFaceUp()) ctx.modifyStatsUntil(c, bonus[p], 0, EffectContext.Until.END_OF_TURN);
                }));

        // Command Performance
        card(r, 78184733L, on("activate", EffectType.CARD_ACTIVATION).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> monsters(ctx, ctx.controller()).stream().anyMatch(c -> c.isFaceUp() && is(c, "Performapal"))
                        && !attackers(ctx).isEmpty())
                .resolve(ctx -> {
                    for (CardInstance c : attackers(ctx)) {
                        ctx.changePosition(c, BattlePosition.FACE_UP_DEFENSE);
                        if (c.position().isDefense()) ctx.lockPositionUntilTurn(c, ctx.state().turnNumber() + 1);
                    }
                }));

        // Ms. Judge
        card(r, 86767655L, rule("judge", RestrictionKind.COIN_NEGATES_OPPONENT_EFFECT, (ctx, c) -> true));

        // Mono Synchron : la règle de Matériel est lue dans son texte (MaterialRules.synchro).

        // Guiding Light
        card(r, 69865139L, on("guiding_revive", EffectType.TRIGGER).optional().specialSummons()
                .when(NechScriptsA::normalSummoned)
                .condition(NechScriptsA::freeZone)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                        && c.data.monster().level() == 1 && ctx.hasAttribute(c, Attribute.LIGHT) && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.zone() == ZoneType.GRAVEYARD && freeZone(ctx))
                        ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                }));
    }

    private static List<CardInstance> attackers(EffectContext ctx) {
        return monsters(ctx, ctx.opponent()).stream().filter(c -> c.isFaceUp() && c.position().isAttack()).toList();
    }
}
