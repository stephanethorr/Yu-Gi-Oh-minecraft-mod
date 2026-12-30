package com.ygocraft.cards.sece;

import com.ygocraft.cards.duea.DueaScriptsB;
import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.nech.NechScriptsD;
import com.ygocraft.engine.action.Action.DeclareAttack;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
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
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Secrets of Eternity, lot F. */
final class SeceScriptsF {
    private SeceScriptsF() {}

    static void register(CardScriptRegistry r) {
        qliphorts(r);
        tellarknights(r);
        others(r);
    }

    // ------------------------------------------------------------------ aides

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter affected) {
        return on(key, EffectType.CONTINUOUS).restriction(kind, affected);
    }

    private static void card(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static boolean up(CardInstance c) { return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean monsterZone(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE; }

    private static boolean qli(CardInstance c) { return Filters.isArchetype(c, "Qli"); }

    private static boolean tellar(CardInstance c) { return Filters.isArchetype(c, "tellarknight"); }

    private static List<CardInstance> deck(EffectContext ctx) { return ctx.state().player(ctx.controller()).deck(); }

    private static List<CardInstance> hand(EffectContext ctx) { return ctx.state().player(ctx.controller()).hand(); }

    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }

    private static boolean summonedSelf(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid;
    }

    private static boolean endPhase(DuelEvent e) { return e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END; }

    private static void search(EffectContext ctx, List<CardInstance> found) {
        if (found.isEmpty()) return;
        CardInstance c = ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
        ctx.returnToHand(c);
        ctx.reveal(c);
        ctx.shuffleDeck(ctx.controller());
    }

    // ------------------------------------------------------------------ Qliphort

    private static void qliphorts(CardScriptRegistry r) {
        // Qliphort Monolith : monstre Normal Pendule, seuls les effets Pendule
        r.register(new SimpleScript(51194046L, List.of(
                NechScriptsD.pendLock().build(),
                on("pend_draw", EffectType.TRIGGER).optional().oncePerTurn().drawsCards()
                        .when((ctx, e) -> endPhase(e))
                        .condition(ctx -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && tributedQli(ctx) > 0
                                && deck(ctx).size() >= tributedQli(ctx))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && tributedQli(ctx) > 0)
                                ctx.draw(ctx.controller(), tributedQli(ctx));
                        }).build())));

        // Qliphort Cephalopod
        NechScriptsD.qliphort(r, 87588741L, NechScriptsD.pendShrink(),
                on("tributed", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .recoversLp(DamageThreat.CONTROLLER).inflictsDamage(DamageThreat.OPPONENT)
                        .when(NechScriptsD::tributeSummonedWithQli)
                        .condition(ctx -> graveGap(ctx) > 0)
                        .resolve(ctx -> {
                            int gap = graveGap(ctx) * 300;
                            if (gap <= 0) return;
                            int before = ctx.state().player(ctx.controller()).lifePoints();
                            ctx.gainLifePoints(ctx.controller(), gap);
                            if (ctx.state().player(ctx.controller()).lifePoints() > before) ctx.inflictDamage(ctx.opponent(), gap);
                        }).build());

        // Qliphort Stealth
        NechScriptsD.qliphort(r, 13073850L, NechScriptsD.pendBoost(),
                on("tributed", EffectType.TRIGGER).optional().allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when(NechScriptsD::tributeSummonedWithQli)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField()))
                        .restriction(RestrictionKind.OPPONENT_CANNOT_RESPOND_TO_THIS_EFFECT, (ctx, c) -> false)
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build());

        // Apoqliphort Skybase
        card(r, 40061558L,
                rule("only", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, Filters.self()),
                rule("three", RestrictionKind.NEEDS_THREE_TRIBUTES, (ctx, c) -> false),
                rule("qli", RestrictionKind.TRIBUTES_MUST_MATCH, (ctx, c) -> qli(c)),
                rule("spells", RestrictionKind.UNAFFECTED_BY_SPELLS, selfNormal()),
                rule("traps", RestrictionKind.UNAFFECTED_BY_TRAPS_AURA, selfNormal()),
                rule("immune", RestrictionKind.UNAFFECTED_BY_LOWER_LEVEL_ACTIVATIONS, selfNormal()),
                on("steal", EffectType.IGNITION).oncePerTurn().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .condition(ctx -> up(ctx.source()) && ctx.controlCanChange() && room(ctx))
                        .target(Targeting.exactly(1, (ctx, c) -> monsterZone(c) && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            if (ctx.isStillValidTarget(ctx.target(0))) ctx.takeControl(ctx.target(0), EffectContext.Until.END_OF_TURN);
                        }));

        // Re-qliate
        card(r, 20426907L,
                on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep(),
                rule("alone", RestrictionKind.SENT_TO_GRAVEYARD_UNLESS, (ctx, c) -> java.util.stream.IntStream.range(0, 2)
                        .boxed().flatMap(p -> onField(ctx, p).stream())
                        .anyMatch(o -> o.isFaceUp() && qli(o) && !Filters.hasName(o, "Re-qliate"))),
                requliate("low", false),
                requliate("high", true));
    }

    private static List<CardInstance> onField(EffectContext ctx, int p) {
        var ps = ctx.state().player(p);
        List<CardInstance> out = new ArrayList<>(ps.monsters());
        out.addAll(ps.spellTraps());
        if (ps.fieldZone() != null) out.add(ps.fieldZone());
        return out;
    }

    private static CardFilter selfNormal() { return (ctx, c) -> c == ctx.source() && ctx.wasNormalSummonedOrSet(c); }

    private static int tributedQli(EffectContext ctx) {
        return ctx.tributedForSummonThisTurn(d -> d.isMonster() && d.name().contains("Qli"));
    }

    private static int graveGap(EffectContext ctx) {
        return (int) (ctx.state().player(ctx.opponent()).graveyard().stream().filter(c -> c.data.isMonster()).count()
                - ctx.state().player(ctx.controller()).graveyard().stream().filter(c -> c.data.isMonster()).count());
    }

    /** « Normal ou Flip, Niveau 4 ou moins » (false) / « Spéciale, Niveau 5 ou plus » (true, bannie en partant). */
    private static EffectDefinition.Builder requliate(String key, boolean special) {
        String mark = "requliate_" + key;
        return on(key, EffectType.TRIGGER).allowedInDamageStep()
                .when((ctx, e) -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().isFaceUp()
                        && requliated(ctx, e, special) != null)
                .cost(Cost.of(ctx -> true, ctx -> {
                    for (DuelEvent e : ctx.triggerEvents()) {
                        CardInstance c = requliated(ctx, e, special);
                        if (c != null) ctx.setCardCounter(c, mark, ctx.source().uid + 1);
                    }
                }))
                .resolve(ctx -> {
                    for (CardInstance c : ctx.state().monstersOnField()) {
                        if (ctx.cardCounter(c, mark) != ctx.source().uid + 1) continue;
                        ctx.setCardCounter(c, mark, 0);
                        if (!c.isFaceUp() || ctx.source().zone() != ZoneType.SPELL_TRAP_ZONE || ctx.unaffectedByThisEffect(c)) continue;
                        int uid = c.uid, incarnation = c.incarnation();
                        ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN,
                                (x, o) -> o.uid == uid && o.incarnation() == incarnation);
                        if (special) ctx.banishWhenItLeaves(c);
                    }
                });
    }

    private static CardInstance requliated(EffectContext ctx, DuelEvent e, boolean special) {
        if (!(e instanceof DuelEvent.Summoned s) || s.type().isSpecial() != special) return null;
        CardInstance c = ctx.state().card(s.uid());
        if (c == null || !up(c)) return null;
        return (special ? !ctx.levelAtMost(c, 4) && c.data.monster().hasLevel() : ctx.levelAtMost(c, 4)) ? c : null;
    }

    // ------------------------------------------------------------------ tellarknight et Constellar

    private static void tellarknights(CardScriptRegistry r) {
        // Satellarknight Capella
        card(r, 86466163L, on("summoned", EffectType.TRIGGER).optional().hardOncePerTurn()
                .when(SeceScriptsF::summonedSelf)
                .resolve(ctx -> ctx.restrictThisTurn(RestrictionKind.LEVEL_5_FOR_XYZ_OF_THREE,
                        (x, c) -> up(c) && c.controller() == x.controller() && tellar(c) && x.levelAtMost(c, 4))));

        // Satellarknight Rigel
        card(r, 13851202L, on("summoned", EffectType.TRIGGER).optional().hardOncePerTurn()
                .when(SeceScriptsF::summonedSelf)
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && tellar(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !up(t)) return;
                    ctx.modifyStats(t, 500, 0);
                    int uid = t.uid, incarnation = t.incarnation();
                    ctx.atNextEndPhase(end -> {
                        CardInstance c = end.state().card(uid);
                        if (c != null && c.incarnation() == incarnation && up(c)) end.sendToGraveyard(c);
                    });
                }));

        // Stellarknight Constellar Diamond (Matériels et « par-dessus un tellarknight » : MaterialRules)
        card(r, 9272381L,
                rule("no_mill", RestrictionKind.NO_DECK_TO_GRAVEYARD, (ctx, c) -> ctx.overlayCount(ctx.source()) > 0),
                rule("no_recover", RestrictionKind.GRAVEYARD_TO_HAND_BANISHED, (ctx, c) -> ctx.overlayCount(ctx.source()) > 0),
                on("negate", EffectType.QUICK).allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .condition(ctx -> up(ctx.source()) && darkActivation(ctx) != null)
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            var link = ctx.respondingTo();
                            if (link == null) return;
                            CardInstance by = link.source();
                            if (ctx.negateActivationOnly(link) && (by.zone().isOnField() || by.zone() == ZoneType.HAND)) ctx.destroy(by);
                        }));

        // Constellar Twinkle
        CardFilter mine = (ctx, c) -> up(c) && c.controller() == ctx.controller() && Filters.isArchetype(c, "Constellar")
                && c.data.monster().hasLevel();
        card(r, 35544402L,
                on("activate", EffectType.CARD_ACTIVATION).target(Targeting.exactly(1, mine))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t)) return;
                            int add = 1 + ctx.chooseOption(ctx.controller(), "ygocraft.select.level_up",
                                    List.of("ygocraft.option.level_plus_1", "ygocraft.option.level_plus_2"));
                            ctx.setCardCounter(t, EffectContext.LEVEL_COUNTER, ctx.cardCounter(t, EffectContext.LEVEL_COUNTER) + add);
                        }),
                on("grave_twinkle", EffectType.IGNITION).hardOncePerTurn()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD)
                        .cost(Cost.choose("ygocraft.select.banish_cost", ctx -> ctx.state().player(ctx.controller()).graveyard().stream()
                                .filter(c -> c.data.isMonster() && Filters.isArchetype(c, "Constellar")).toList(), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::banish)))
                        .resolve(ctx -> { if (ctx.source().zone() == ZoneType.GRAVEYARD) ctx.returnToHand(ctx.source()); }));
    }

    private static Object darkActivation(EffectContext ctx) {
        var link = ctx.respondingTo();
        if (link == null || link.controller() != ctx.opponent() || !link.source().data.isMonster()
                || link.effect().key().startsWith("pend_")) return null;
        CardInstance c = link.source();
        boolean dark = c.zone() == ZoneType.MONSTER_ZONE ? ctx.hasAttribute(c, Attribute.DARK)
                : c.data.monster().attribute() == Attribute.DARK;
        return dark ? link : null;
    }

    // ------------------------------------------------------------------ autres

    private static final List<Attribute> ATTRIBUTES = Arrays.stream(Attribute.values()).filter(a -> a != Attribute.DIVINE).toList();

    private static void others(CardScriptRegistry r) {
        // El Shaddoll Wendigo
        CardFilter own = (ctx, c) -> monsterZone(c) && c.controller() == ctx.controller();
        card(r, 74009824L,
                on("wendigo_guard", EffectType.QUICK).hardOncePerTurn().allowedInDamageStep()
                        .condition(ctx -> ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.state().damageTiming() == null)
                        .target(Targeting.exactly(1, own))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t)) return;
                            int uid = t.uid, incarnation = t.incarnation();
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (x, o) -> {
                                if (o.uid != uid || o.incarnation() != incarnation) return false;
                                CardInstance foe = x.attacker() == o ? x.attackTarget() : x.attackTarget() == o ? x.attacker() : null;
                                return foe != null && !x.wasNormalSummonedOrSet(foe);
                            });
                        }),
                DueaScriptsB.recover("grave_wendigo"));

        // Nephe Shaddoll Fusion
        CardFilter shaddoll = (ctx, c) -> up(c) && Filters.isArchetype(c, "Shaddoll");
        r.register(new SimpleScript(60226558L, java.util.stream.Stream.concat(java.util.stream.Stream.of(
                on("activate", EffectType.CARD_ACTIVATION).target(Targeting.exactly(1, shaddoll))
                        .cost(Cost.declaring("ygocraft.select.declare_attribute", ctx -> ATTRIBUTES.stream()
                                .map(a -> "ygocraft.attribute." + a.name().toLowerCase(java.util.Locale.ROOT)).toList()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t)) return;
                            ctx.equip(ctx.source(), t, 0, 0);
                            if (ctx.equippedMonster(ctx.source()) == t) ctx.declareAttribute(ATTRIBUTES.get(ctx.costValue()));
                        }),
                rule("attribute", RestrictionKind.BECOMES_DECLARED_ATTRIBUTE, (ctx, c) -> c == ctx.equippedMonster(ctx.source())),
                on("fusion", EffectType.IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> !nepheOptions(ctx).isEmpty())
                        .resolve(ctx -> {
                            CardInstance forced = equippedOwn(ctx);
                            List<CardInstance> fusions = nepheOptions(ctx);
                            if (forced == null || fusions.isEmpty()) return;
                            CardInstance f = ctx.select("ygocraft.select.fusion_monster", fusions, 1, 1).getFirst();
                            boolean chain = ctx.chainMaterial();
                            if (DueaScriptsB.summon(ctx, f, nephePool(ctx), forced,
                                    mats -> chain ? ctx.fusionSummonBanishing(f, mats) : ctx.fusionSummon(f, mats)) && chain)
                                LobScripts.chainMaterialPrice(ctx, f);
                        })).map(EffectDefinition.Builder::build), java.util.stream.Stream.of(
                        LobScripts.equipOnlyTo((ctx, c) -> Filters.isArchetype(c, "Shaddoll")))).toList()));

        // Metaphys Horus
        card(r, 36898537L,
                synchroKind("horus_immune", EffectContext.MATERIAL_NORMAL)
                        .resolve(ctx -> { if (up(ctx.source())) ctx.unaffectedByOtherCardsThisTurn(ctx.source()); }),
                synchroKind("horus_negate", EffectContext.MATERIAL_EFFECT)
                        .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && c.zone().isOnField() && c.isFaceUp()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.negateEffects(t);
                        }),
                synchroKind("horus_control", EffectContext.MATERIAL_PENDULUM).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .condition(ctx -> ctx.controlCanChange() && room(ctx)
                                && !ctx.state().player(ctx.opponent()).monsters().isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> theirs = ctx.state().player(ctx.opponent()).monsters();
                            if (theirs.isEmpty() || !room(ctx)) return;
                            CardInstance c = ctx.select(ctx.opponent(), "ygocraft.select.give_control", theirs, 1, 1).getFirst();
                            if (!ctx.giveControl(c, ctx.controller())) return;
                            int uid = c.uid, incarnation = c.incarnation();
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK, (x, o) -> o.uid == uid && o.incarnation() == incarnation);
                        }));

        // Jinzo - Jector
        card(r, 51916032L, on("search", EffectType.IGNITION).hardOncePerTurn().specialSummons()
                .condition(ctx -> ctx.source().zone() == ZoneType.MONSTER_ZONE && !jinzos(ctx).isEmpty())
                .cost(Cost.tributeSelf())
                .resolve(SeceScriptsF::jector));

        // Swordsman of Revealing Light
        card(r, 64605089L,
                on("direct", EffectType.TRIGGER).optional().fromHand().specialSummons()
                        .threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.targetUid() == DeclareAttack.DIRECT
                                && ctx.state().card(a.attackerUid()).controller() == ctx.opponent() && ctx.source().zone() == ZoneType.HAND)
                        .condition(ctx -> room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(ctx -> {
                            CardInstance me = ctx.source(), foe = ctx.attacker();
                            if (me.zone() != ZoneType.HAND || !room(ctx)
                                    || !ctx.specialSummon(me, ctx.controller(), ctx.choosePosition(me))) return;
                            if (foe != null && up(foe) && ctx.effectiveDef(me) > ctx.effectiveAtk(foe)) {
                                ctx.then();
                                ctx.destroy(foe);
                            }
                        }),
                rule("xyz_gain_shield", RestrictionKind.ONCE_PER_TURN_BATTLE_INDESTRUCTIBLE,
                        (ctx, c) -> c == ctx.source() && c.data.monster().isXyz()));

        // Cat Shark
        card(r, 84224627L,
                rule("water", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (ctx, c) -> c == ctx.source()
                        && c.overlayUnits().stream().anyMatch(u -> u.data.isMonster() && u.data.monster().attribute() == Attribute.WATER)),
                on("double", EffectType.QUICK).oncePerTurn().allowedInDamageStep()
                        .condition(ctx -> up(ctx.source()) && damageStepBeforeCalculation(ctx))
                        .cost(Cost.detach(1))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && c.data.monster().isXyz()
                                && c.rank() <= 4))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t)) return;
                            int atk = ctx.originalAtk(t) * 2, def = ctx.originalDef(t) * 2;
                            ctx.setFinalAtkThisTurn(t, atk);
                            ctx.setFinalDefThisTurn(t, def);
                        }));

        // Frontline Observer
        card(r, 12451640L,
                on("watch", EffectType.CONTINUOUS).onEvent(EffectParts.EventListener.evenIfNegated((ctx, e) -> {
                    CardInstance me = ctx.source();
                    if (e instanceof DuelEvent.Summoned s && s.uid() == me.uid
                            && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE)) {
                        ctx.setCardCounter(me, "obs_player", s.player() + 1);
                        ctx.setCardCounter(me, "obs_turn", ctx.state().turnNumber());
                        ctx.setCardCounter(me, "obs_later", 0);
                    } else if (e instanceof DuelEvent.TurnStarted t && ctx.cardCounter(me, "obs_player") == t.player() + 1) {
                        ctx.setCardCounter(me, "obs_later", ctx.cardCounter(me, "obs_later") + 1);
                    }
                })),
                on("obs_search", EffectType.TRIGGER).optional().oncePerTurn()
                        .when((ctx, e) -> endPhase(e))
                        .condition(ctx -> up(ctx.source()) && ctx.cardCounter(ctx.source(), "obs_turn") == ctx.state().turnNumber()
                                && !earthPendulums(ctx).isEmpty())
                        .resolve(ctx -> search(ctx, earthPendulums(ctx))),
                on("obs_tribute", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> endPhase(e))
                        .condition(ctx -> up(ctx.source()) && ctx.cardCounter(ctx.source(), "obs_later") == 1
                                && ctx.cardCounter(ctx.source(), "obs_player") == ctx.state().turnPlayer() + 1
                                && !earths(ctx).isEmpty())
                        .cost(Cost.tributeSelf())
                        .resolve(ctx -> search(ctx, earths(ctx))));

        // Sky Cavalry Centaurea (2 monstres de Niveau 2 : MaterialRules)
        card(r, 36776089L,
                rule("armor", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (ctx, c) -> c == ctx.source() && ctx.overlayCount(c) > 0),
                on("track", EffectType.CONTINUOUS).onEvent(EffectParts.EventListener.evenIfNegated((ctx, e) -> {
                    if (!(e instanceof DuelEvent.AttackDeclared a)) return;
                    int me = ctx.source().uid;
                    int foe = a.attackerUid() == me ? a.targetUid() : a.targetUid() == me ? a.attackerUid() : 0;
                    ctx.setCardCounter(ctx.source(), "centaurea_foe", Math.max(foe, 0));
                })),
                on("bounce", EffectType.TRIGGER).optional().allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.END && battled(ctx) != null)
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            CardInstance foe = battled(ctx);
                            ctx.setCardCounter(ctx.source(), "centaurea_foe", 0);
                            if (foe != null) ctx.returnToHand(foe);
                        }));

        // Santa Claws
        card(r, 46565218L,
                on("procedure", EffectType.CONTINUOUS).opponentFieldProcedure((ctx, mats) -> mats.size() == 1),
                on("gift", EffectType.TRIGGER).optional().oncePerTurn().drawsCards()
                        .when((ctx, e) -> endPhase(e))
                        .condition(ctx -> up(ctx.source()) && ctx.cardCounter(ctx.source(), "claws") == ctx.state().turnNumber()
                                && !deck(ctx).isEmpty())
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)),
                on("mark", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (summonedSelf(ctx, e) && ((DuelEvent.Summoned) e).type() == SummonType.SPECIAL
                            && ctx.source().owner != ctx.source().controller())
                        ctx.setCardCounter(ctx.source(), "claws", ctx.state().turnNumber());
                }));

        // Extra Net
        card(r, 95376428L,
                on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep(),
                on("draw", EffectType.TRIGGER).allowedInDamageStep().drawsCards()
                        .when((ctx, e) -> ctx.source().isFaceUp() && ctx.source().zone() == ZoneType.FIELD_ZONE && extraSummoner(ctx, e) >= 0)
                        .cost(Cost.of(ctx -> true, ctx -> ctx.setCostValue(ctx.triggerEvents().stream()
                                .mapToInt(e -> { int p = extraSummoner(ctx, e); return p < 0 ? 0 : 1 << p; })
                                .reduce(0, (a, b) -> a | b))))
                        .resolve(ctx -> {
                            if (ctx.source().zone() != ZoneType.FIELD_ZONE) return;
                            for (int p : new int[]{ctx.controller(), ctx.opponent()}) {
                                int other = 1 - p;
                                if ((ctx.costValue() & 1 << other) != 0 && !ctx.state().player(p).deck().isEmpty()
                                        && ctx.chooseOption(p, "ygocraft.select.extra_net",
                                        List.of("ygocraft.option.yes", "ygocraft.option.no")) == 0)
                                    ctx.draw(p, 1);
                            }
                        }));

        // Gogogo Talisman
        card(r, 63583431L,
                on("activate", EffectType.CARD_ACTIVATION),
                rule("shield", RestrictionKind.CONTROLLER_TAKES_NO_EFFECT_DAMAGE, (ctx, c) -> ctx.state()
                        .player(ctx.controller()).monsters().stream().filter(m -> up(m) && Filters.isArchetype(m, "Gogogo")).count() >= 2),
                on("gogogo_guard", EffectType.TRIGGER).optional().oncePerTurn()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && ctx.source().isFaceUp()
                                && gogogo(ctx, a) != null)
                        .cost(Cost.of(ctx -> true, ctx -> {
                            for (DuelEvent e : ctx.triggerEvents())
                                if (e instanceof DuelEvent.AttackDeclared a && gogogo(ctx, a) != null)
                                    ctx.setCostValue(gogogo(ctx, a).uid);
                        }))
                        .resolve(ctx -> {
                            CardInstance m = ctx.state().card(ctx.costValue());
                            if (ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && m != null && up(m)) ctx.surviveThisBattle(m);
                        }));
    }

    private static CardInstance gogogo(EffectContext ctx, DuelEvent.AttackDeclared a) {
        for (int uid : new int[]{a.attackerUid(), a.targetUid()}) {
            CardInstance c = uid > 0 ? ctx.state().card(uid) : null;
            if (c != null && up(c) && c.controller() == ctx.controller() && Filters.isArchetype(c, "Gogogo")) return c;
        }
        return null;
    }

    private static CardInstance battled(EffectContext ctx) {
        int uid = ctx.cardCounter(ctx.source(), "centaurea_foe");
        CardInstance foe = uid > 0 ? ctx.state().card(uid) : null;
        return up(ctx.source()) && ctx.overlayCount(ctx.source()) > 0 && foe != null && monsterZone(foe)
                && foe.controller() != ctx.controller() ? foe : null;
    }

    private static int extraSummoner(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.Summoned s)) return -1;
        CardInstance c = ctx.state().card(s.uid());
        return c != null && s.type().isSpecial() && ctx.arrivedFrom(c) == ZoneType.EXTRA_DECK ? s.player() : -1;
    }

    private static List<CardInstance> earthPendulums(EffectContext ctx) {
        return earths(ctx).stream().filter(c -> c.data.monster().isPendulum()).toList();
    }

    private static List<CardInstance> earths(EffectContext ctx) {
        return deck(ctx).stream().filter(c -> c.data.isMonster() && c.data.monster().attribute() == Attribute.EARTH).toList();
    }

    private static boolean damageStepBeforeCalculation(EffectContext ctx) {
        var t = ctx.state().damageTiming();
        return t == null || t == DamageStepTiming.START
                || t == DamageStepTiming.BEFORE_CALCULATION;
    }

    private static EffectDefinition.Builder synchroKind(String key, int kind) {
        return on(key, EffectType.TRIGGER).optional().allowedInDamageStep()
                .when((ctx, e) -> summonedSelf(ctx, e) && ((DuelEvent.Summoned) e).type() == SummonType.SYNCHRO
                        && (ctx.synchroNonTunerKinds(ctx.source()) & kind) != 0);      // « condition » reste libre pour chaque effet
    }

    private static List<CardInstance> jinzos(EffectContext ctx) {
        return deck(ctx).stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, "Jinzo")
                && !Filters.hasName(c, "Jinzo - Jector") && !c.data.name().equals("Jinzo - Jector")).toList();
    }

    private static void jector(EffectContext ctx) {
        List<CardInstance> found = jinzos(ctx);
        if (found.isEmpty()) return;
        CardInstance added = ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
        ctx.returnToHand(added);
        if (added.zone() != ZoneType.HAND) return;
        ctx.reveal(added);
        ctx.shuffleDeck(ctx.controller());
        List<CardInstance> set = ctx.state().player(ctx.opponent()).spellTraps().stream().filter(c -> !c.isFaceUp()).toList();
        if (set.isEmpty()) return;
        ctx.then();
        set.forEach(ctx::reveal);
        int traps = (int) set.stream().filter(c -> c.data.isTrap()).count();
        List<CardInstance> fits = hand(ctx).stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, "Jinzo")
                && ctx.canBeSpecialSummoned(c)).toList();
        int free = ctx.freeMonsterZoneCodes().size(), max = Math.min(Math.min(traps, free), fits.size());
        if (max <= 0) return;
        for (CardInstance c : ctx.select("ygocraft.select.special_summon", fits, 0, max))
            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
    }

    private static CardInstance equippedOwn(EffectContext ctx) {
        CardInstance m = ctx.equippedMonster(ctx.source());
        return m != null && m.controller() == ctx.controller() ? m : null;
    }

    private static List<CardInstance> nephePool(EffectContext ctx) {
        List<CardInstance> pool = new ArrayList<>(hand(ctx).stream().filter(c -> c.data.isMonster()).toList());
        pool.addAll(ctx.state().player(ctx.controller()).monsters());
        if (ctx.chainMaterial()) LobScripts.addChainMaterials(ctx, pool);
        return pool;
    }

    private static List<CardInstance> nepheOptions(EffectContext ctx) {
        CardInstance m = equippedOwn(ctx);
        return m == null || ctx.source().zone() != ZoneType.SPELL_TRAP_ZONE ? List.of()
                : DueaScriptsB.options(ctx, nephePool(ctx), m).stream().filter(f -> f.data.monster().frame() == MonsterFrame.FUSION).toList();
    }
}
