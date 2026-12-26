package com.ygocraft.cards.phsw;

import com.ygocraft.cards.crv.CrvScriptsE;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.EventListener;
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

import java.util.List;

/** Photon Shockwave, lot E. */
final class PhswScriptsE {
    private PhswScriptsE() {}

    /** Posé sur un monstre Invoqué par l'effet d'un « Evoltile » (Pelta s'en souvient une fois au Cimetière). */
    private static final String EVOLVED = "evolved";

    static void register(CardScriptRegistry r) {
        evols(r);

        // Shark Stickers
        r.register(SimpleScript.of(20838380L, on("stick", EffectType.TRIGGER).optional().fromHand().specialSummons()
                .when((ctx, e) -> {
                    if (!(e instanceof DuelEvent.Summoned s) || s.type() == SummonType.FLIP || s.type() == SummonType.SET
                            || ctx.source().zone() != ZoneType.HAND) return false;
                    CardInstance m = ctx.state().card(s.uid());
                    return m != null && up(m) && m.controller() == ctx.controller() && sea(ctx, m);
                })
                .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(ctx.source()))
                .resolve(ctx -> {
                    if (ctx.source().zone() == ZoneType.HAND && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                        ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                }).build()));

        // Fish Rain
        r.register(SimpleScript.of(94626050L, on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 && !small(ctx).isEmpty()
                        && ctx.recentEvents().stream().anyMatch(e -> {
                            if (!(e instanceof DuelEvent.CardMoved m) || m.from() != ZoneType.MONSTER_ZONE || m.to() != ZoneType.BANISHED) return false;
                            CardInstance c = ctx.state().card(m.uid());
                            return c != null && c.isFaceUp() && ctx.wasFaceUpWhenItLeftTheField(c) && sea(ctx, c);
                        }))
                .resolve(ctx -> {
                    if (ctx.state().player(ctx.controller()).freeMonsterZone() < 0 || small(ctx).isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.summon_from_hand", small(ctx), 1, 1).getFirst();
                    ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                }).build()));

        // Rodenut
        r.register(SimpleScript.of(13478040L,
                on("nibble", EffectType.CONTINUOUS).onEvent(EventListener.batch((ctx, events) -> {
                    if (up(ctx.source()) && events.stream().anyMatch(e -> e instanceof DuelEvent.Summoned s && s.player() == ctx.opponent()
                            && special(s.type())))
                        ctx.setCardCounter(ctx.source(), CrvScriptsE.COUNTER, ctx.cardCounter(ctx.source(), CrvScriptsE.COUNTER) + 1);
                })).build(),
                on("throw", EffectType.IGNITION).destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .condition(ctx -> up(ctx.source()) && ctx.cardCounter(ctx.source(), CrvScriptsE.COUNTER) > 0)
                        .cost(Cost.of(c -> c.cardCounter(c.source(), CrvScriptsE.COUNTER) > 0,
                                ctx -> ctx.setCardCounter(ctx.source(), CrvScriptsE.COUNTER, ctx.cardCounter(ctx.source(), CrvScriptsE.COUNTER) - 1)))
                        .target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByOpponent())))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build()));

        // Lumenize
        r.register(SimpleScript.of(57115864L, on("activate", EffectType.CARD_ACTIVATION)
                .condition(ctx -> MrdScripts.opponentJustAttacked(ctx) && !lights(ctx).isEmpty())
                .target(Targeting.exactly(1, (ctx, c) -> c == ctx.attacker()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    CardInstance light = lights(ctx).isEmpty() ? null : ctx.select("ygocraft.select.gain_atk", lights(ctx), 1, 1).getFirst();
                    int atk = ctx.effectiveAtk(t);
                    ctx.negateAttack();
                    if (light != null) ctx.modifyStatsUntil(light, atk, 0, EffectContext.Until.END_OF_NEXT_TURN);
                }).build()));

        // D-Boyz
        r.register(SimpleScript.of(79279397L, on("flip", EffectType.FLIP).optional().specialSummons().inflictsDamage((ctx, p) -> p == ctx.controller())
                .resolve(ctx -> {
                    var me = ctx.state().player(ctx.controller());
                    int room = (int) java.util.stream.IntStream.range(0, 5).filter(z -> me.monsterZoneUsable(z)).count();
                    List<CardInstance> boyz = me.deck().stream().filter(c -> Filters.hasName(c, "D-Boyz")
                            && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_ATTACK)).toList();
                    if (room == 0 || boyz.isEmpty()) return;
                    int n = 0;
                    for (CardInstance c : ctx.select("ygocraft.select.special_summon", boyz, 0, Math.min(room, boyz.size())))
                        if (ctx.specialSummon(c, ctx.controller(), BattlePosition.FACE_UP_ATTACK)) n++;
                    ctx.shuffleDeck(ctx.controller());
                    if (n > 0) { ctx.then(); ctx.inflictDamage(ctx.controller(), 1000 * n); }
                }).build()));

        // Damage Diet
        r.register(SimpleScript.of(95448692L,
                on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep()
                        .resolve(ctx -> ctx.halveDamageThisTurn(ctx.controller())).build(),
                on("grave_diet", EffectType.QUICK).allowedInDamageStep()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard())
                        .cost(Cost.banishing(Cost.of(c -> true, ctx -> ctx.banish(ctx.source()))))
                        .resolve(ctx -> ctx.halveEffectDamageThisTurn(ctx.controller())).build()));

        // Murmur of the Forest
        r.register(SimpleScript.of(60398723L, on("activate", EffectType.CARD_ACTIVATION)
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent() && !c.isToken() && ctx.faceDownAllowed()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp() || !ctx.faceDownAllowed()) return;
                    List<CardInstance> fields = java.util.stream.IntStream.range(0, 2)
                            .mapToObj(p -> ctx.state().player(p).fieldZone()).filter(java.util.Objects::nonNull).toList();
                    boolean bounce = !fields.isEmpty() && ctx.chooseOption(ctx.controller(), "ygocraft.select.return_hand",
                            List.of("ygocraft.option.yes", "ygocraft.option.no")) == 0;
                    ctx.changePosition(t, BattlePosition.FACE_DOWN_DEFENSE);
                    if (bounce) { ctx.then(); fields.forEach(ctx::returnToHand); }
                }).build()));

        // Stinging Swordsman
        r.register(SimpleScript.of(68167124L, on("sting", EffectType.TRIGGER).allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid && b.player() == ctx.opponent())
                .resolve(ctx -> List.copyOf(ctx.state().player(ctx.opponent()).spellTraps()).stream()
                        .filter(c -> c.zone() == ZoneType.SPELL_TRAP_ZONE && c.isFaceUp()).forEach(ctx::returnToHand)).build()));

        // Sealing Ceremony of Suiton
        r.register(SimpleScript.of(81443745L,
                on("activate", EffectType.CARD_ACTIVATION).build(),
                on("seal", EffectType.QUICK).oncePerTurn()
                        .condition(ctx -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().isFaceUp() && ctx.canBanishFromGraveyard())
                        .cost(Cost.choose("ygocraft.select.send_cost", ctx -> ctx.state().player(ctx.controller()).hand().stream()
                                .filter(c -> c.data.isMonster() && ctx.hasAttribute(c, Attribute.WATER)).toList(), 1,
                                (ctx, l) -> ctx.sendToGraveyard(l.getFirst())))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.opponent()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.banish(ctx.target(0)); }).build()));

        // Needle Sunfish
        r.register(SimpleScript.of(56223084L, on("needle", EffectType.TRIGGER).allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD)
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.modifyStats(t, -500, 0);
                }).build()));

        // Dark Smog
        r.register(SimpleScript.of(41930553L,
                on("activate", EffectType.CARD_ACTIVATION).build(),
                on("choke", EffectType.QUICK).oncePerTurn().makesDiscard()
                        .condition(ctx -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().isFaceUp()
                                && ctx.canBanishFromGraveyard() && !fiends(ctx).isEmpty())
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.opponent() && c.data.isMonster()))
                        .resolve(ctx -> {
                            if (fiends(ctx).isEmpty()) return;
                            ctx.discard(ctx.select("ygocraft.select.discard", fiends(ctx), 1, 1).getFirst());
                            if (ctx.isStillValidTarget(ctx.target(0))) ctx.banish(ctx.target(0));
                        }).build()));

        // Ego Boost
        r.register(SimpleScript.of(73178098L, on("activate", EffectType.CARD_ACTIVATION)
                .condition(ctx -> ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.AttackDeclared))
                .target(Targeting.exactly(1, Filters.faceUpMonster()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.modifyStatsUntil(t, 1000, 0, EffectContext.Until.END_OF_BATTLE_PHASE);
                }).build()));

        // Mirror Mail
        r.register(SimpleScript.of(67232306L, on("activate", EffectType.CARD_ACTIVATION)
                .condition(ctx -> attackedMonster(ctx) != null)
                .resolve(ctx -> {
                    CardInstance mine = ctx.attackTarget();                  // les événements récents sont vides à la résolution
                    if (mine != null && up(mine) && mine.controller() == ctx.controller() && ctx.attacker() != null) ctx.setFinalAtk(mine, ctx.effectiveAtk(ctx.attacker()));
                }).build()));

        // Darklight
        r.register(SimpleScript.of(29876529L, on("activate", EffectType.CARD_ACTIVATION).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> !newcomers(ctx).isEmpty())
                .cost(Cost.choose("ygocraft.select.tribute_cost", ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                        .filter(c -> c.isFaceUp() && ctx.hasAttribute(c, Attribute.DARK) && ctx.effectiveAtk(c) >= 1500
                                && ctx.canBeTributed(c)).toList(), 1, (ctx, l) -> ctx.tribute(l.getFirst())))
                .resolve(ctx -> ctx.destroyAll(newcomers(ctx))).build()));
    }

    /** Les « Evoltile », « Evolsaur », « Evolzar » et leurs Magies / Pièges. */
    private static void evols(CardScriptRegistry r) {
        // Evoltile Gephyro
        r.register(SimpleScript.of(55488859L, on("hatch", EffectType.TRIGGER).optional().specialSummons().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD)
                .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                .target(Targeting.exactly(1, PhswScriptsE::buriedSaur))
                .resolve(ctx -> summon(ctx, ctx.target(0), ctx.isStillValidTarget(ctx.target(0)))).build()));

        // Evoltile Westlo
        r.register(SimpleScript.of(81873903L, on("flip", EffectType.FLIP).specialSummons()
                .resolve(ctx -> {
                    List<CardInstance> found = ctx.state().player(ctx.controller()).deck().stream()
                            .filter(c -> saur(ctx, c)).toList();
                    if (found.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Evoltile Odonto
        r.register(SimpleScript.of(28877602L, on("lead", EffectType.TRIGGER).optional().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                        && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE))
                .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0
                        && ctx.state().player(ctx.controller()).hand().stream().anyMatch(c -> saur(ctx, c)))
                .resolve(ctx -> {
                    List<CardInstance> found = ctx.state().player(ctx.controller()).hand().stream().filter(c -> saur(ctx, c)).toList();
                    if (found.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    CardInstance c = ctx.select("ygocraft.select.summon_from_hand", found, 1, 1).getFirst();
                    ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                }).build()));

        // Evolsaur Vulcano
        r.register(SimpleScript.of(54266211L, on("erupt", EffectType.TRIGGER).optional().specialSummons()
                .when((ctx, e) -> evolved(ctx, e))
                .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                .target(Targeting.exactly(1, PhswScriptsE::buriedSaur))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (summon(ctx, t, ctx.isStillValidTarget(t))) ctx.forbidAttackUntilTurn(t, Integer.MAX_VALUE);
                }).build()));

        // Evolsaur Cerato
        r.register(SimpleScript.of(80651316L,
                on("grow", EffectType.TRIGGER).when((ctx, e) -> evolved(ctx, e))
                        .resolve(ctx -> { if (up(ctx.source())) ctx.modifyStats(ctx.source(), 200, 0); }).build(),
                on("search", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && up(ctx.source())
                                && byEvoltile(ctx, ctx.source())
                                && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == d.uid() && c.owner == ctx.opponent()))
                        .condition(ctx -> !tiles(ctx).isEmpty())
                        .resolve(ctx -> search(ctx)).build()));

        // Evolsaur Diplo
        r.register(SimpleScript.of(17045014L, on("stomp", EffectType.TRIGGER).destroysTargets().destroysSpellTraps(ctx -> true)
                .when((ctx, e) -> evolved(ctx, e))
                .target(Targeting.exactly(1, Filters.spellTrapOnField().and(Filters.controlledByOpponent())))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build()));

        // Evolsaur Pelta
        r.register(SimpleScript.of(16480084L,
                on("mark", EffectType.CONTINUOUS).onEvent(EventListener.evenIfNegated((ctx, e) -> {
                    if (evolved(ctx, e)) ctx.setCardCounter(ctx.source(), EVOLVED, 1);
                })).build(),
                on("harden", EffectType.TRIGGER).when((ctx, e) -> evolved(ctx, e))
                        .resolve(ctx -> { if (up(ctx.source())) ctx.modifyStats(ctx.source(), 0, 500); }).build(),
                on("search", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                                && ctx.previousCardCounter(ctx.source(), EVOLVED) > 0)
                        .condition(ctx -> !tiles(ctx).isEmpty())
                        .resolve(ctx -> search(ctx)).build()));

        // Evolzar Laggia
        r.register(SimpleScript.of(74294676L, on("roar", EffectType.QUICK).allowedInDamageStep()
                .threatensMonsters(MonsterThreat.NEGATED_MONSTER)
                .condition(ctx -> up(ctx.source()) && (MrdScripts.cardActivationBelow(ctx, true, true)
                        || MrdScripts.summonToNegate(ctx).stream().anyMatch(c -> !flipped(ctx, c))))
                .cost(Cost.detach(2))
                .resolve(ctx -> {
                    if (ctx.respondingTo() != null) ctx.negateActivation(ctx.respondingTo());
                    else List.copyOf(ctx.beingSummoned()).forEach(ctx::negateSummon);
                }).build()));

        // Evolzar Dolkka
        r.register(SimpleScript.of(42752141L, on("bite", EffectType.QUICK).allowedInDamageStep().threatensMonsters(MonsterThreat.NEGATED_MONSTER)
                .condition(ctx -> {
                    var link = ctx.respondingTo();
                    return up(ctx.source()) && link != null && link.effect().type() != EffectType.CARD_ACTIVATION && link.source().data.isMonster();
                })
                .cost(Cost.detach(1))
                .resolve(ctx -> ctx.negateActivation(ctx.respondingTo())).build()));

        // Evo-Karma
        r.register(SimpleScript.of(8632967L,
                on("activate", EffectType.CARD_ACTIVATION).build(),
                on("hush", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (ctx.source().zone() != ZoneType.SPELL_TRAP_ZONE || !ctx.source().isFaceUp()
                            || !(e instanceof DuelEvent.Summoned s) || s.type() != SummonType.SPECIAL) return;
                    CardInstance m = ctx.state().card(s.uid());
                    CardInstance by = m == null ? null : ctx.specialSummonedByEffectOf(m);
                    if (by != null && by.controller() == ctx.controller() && Filters.isArchetype(by, "Evoltile"))
                        ctx.muteUntilOpenState(ctx.opponent());
                }).build()));

        // Evo-Miracle
        r.register(SimpleScript.of(34026662L, on("activate", EffectType.CARD_ACTIVATION)
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && byEvoltile(ctx, c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    int incarnation = t.incarnation();
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (c2, c) -> c == t && c.incarnation() == incarnation);
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, (c2, c) -> c == t && c.incarnation() == incarnation);
                }).build()));

        // Evolutionary Bridge
        r.register(SimpleScript.of(93504463L, on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .condition(ctx -> attackedMonster(ctx) != null && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                        && c.data.isMonster() && Filters.isArchetype(c, "Evoltile") && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (summon(ctx, t, ctx.isStillValidTarget(t))) ctx.retargetAttack(t);
                }).build()));
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean sea(EffectContext ctx, CardInstance c) {
        MonsterRace race = ctx.race(c);
        return race == MonsterRace.FISH || race == MonsterRace.SEA_SERPENT || race == MonsterRace.AQUA;
    }

    /** Laggia annule une Invocation Normale ou Spéciale, pas une Invocation par retournement. */
    private static boolean flipped(EffectContext ctx, CardInstance c) {
        return ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.Summoned s && s.uid() == c.uid && s.type() == SummonType.FLIP);
    }

    private static boolean special(SummonType type) {
        return type != SummonType.NORMAL && type != SummonType.TRIBUTE && type != SummonType.FLIP && type != SummonType.SET;
    }

    private static List<CardInstance> small(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream()
                .filter(c -> c.data.isMonster() && ctx.levelAtMost(c, 3) && sea(ctx, c) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> lights(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream()
                .filter(c -> c.isFaceUp() && ctx.hasAttribute(c, Attribute.LIGHT)).toList();
    }

    private static List<CardInstance> fiends(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream()
                .filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.FIEND).toList();
    }

    /** Votre monstre face recto qu'une attaque vient de viser, sinon null. */
    private static CardInstance attackedMonster(EffectContext ctx) {
        CardInstance t = ctx.attackTarget();
        return MrdScripts.opponentJustAttacked(ctx) && t != null && up(t) && t.controller() == ctx.controller() ? t : null;
    }

    private static List<CardInstance> newcomers(EffectContext ctx) {
        return java.util.stream.IntStream.range(0, 2).boxed().flatMap(p -> ctx.state().player(p).monsters().stream())
                .filter(c -> ctx.summonedThisTurn(c) && ctx.wasSpecialSummoned(c)).toList();
    }

    private static boolean saur(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && Filters.isArchetype(c, "Evolsaur") && ctx.canBeSpecialSummoned(c);
    }

    private static boolean buriedSaur(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && saur(ctx, c);
    }

    private static boolean byEvoltile(EffectContext ctx, CardInstance c) {
        CardInstance by = ctx.specialSummonedByEffectOf(c);
        return by != null && by.data.isMonster() && Filters.isArchetype(by, "Evoltile");
    }

    /** « When this card is Special Summoned by the effect of an "Evoltile" monster » */
    private static boolean evolved(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.SPECIAL
                && byEvoltile(ctx, ctx.source());
    }

    private static boolean summon(EffectContext ctx, CardInstance c, boolean valid) {
        return valid && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0
                && ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
    }

    private static List<CardInstance> tiles(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> c.data.isMonster() && Filters.isArchetype(c, "Evoltile")).toList();
    }

    private static void search(EffectContext ctx) {
        List<CardInstance> found = tiles(ctx);
        if (found.isEmpty()) return;
        ctx.returnToHand(ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst());
        ctx.shuffleDeck(ctx.controller());
    }
}
