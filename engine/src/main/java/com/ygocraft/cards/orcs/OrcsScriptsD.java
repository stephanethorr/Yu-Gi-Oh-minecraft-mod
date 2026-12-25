package com.ygocraft.cards.orcs;

import com.ygocraft.engine.card.Attribute;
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
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;
import java.util.stream.IntStream;

/** Order of Chaos et Dragons Collide, lot D. */
final class OrcsScriptsD {
    private OrcsScriptsD() {}

    private static final String CAPTAIN = "captain";

    static void register(CardScriptRegistry r) {
        evols(r);
        others(r);
    }

    private static void evols(CardScriptRegistry r) {
        // Evoltile Pleuro
        r.register(SimpleScript.of(20855340L, on("hatch", EffectType.TRIGGER).optional().specialSummons().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.controllerWhenItLeftTheField(ctx.source()) == ctx.controller()
                        && ctx.destroyedOnFieldThisTurn(ctx.source()))
                .condition(ctx -> room(ctx) && me(ctx).hand().stream().anyMatch(c -> saur(ctx, c)))
                .resolve(ctx -> summonOne(ctx, me(ctx).hand().stream().filter(c -> saur(ctx, c)).toList(), "ygocraft.select.summon_from_hand"))
                .build()));

        // Evoltile Casinerio
        r.register(SimpleScript.of(56240989L, on("charge", EffectType.TRIGGER).optional().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.BATTLE && p.step() == BattleStep.END
                        && up(ctx.source()) && ctx.destroyedMonsterByBattleThisTurn(ctx.source()))
                .condition(ctx -> !pairs(ctx).isEmpty() && twoZonesAfterTribute(ctx))
                .cost(Cost.tributeSelf())
                .resolve(ctx -> {
                    List<CardInstance> found = pairs(ctx);
                    if (found.isEmpty() || freeZones(ctx) < 2) return;
                    CardInstance first = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    CardInstance second = found.stream().filter(c -> c != first && c.data.name().equals(first.data.name())).findFirst().orElse(null);
                    if (second == null) return;
                    List<BattlePosition> positions = List.of(ctx.choosePosition(first), ctx.choosePosition(second));
                    for (int i = 0; i < 2; i++) {
                        CardInstance c = i == 0 ? first : second;
                        if (!ctx.specialSummon(c, ctx.controller(), positions.get(i))) continue;
                        CardInstance now = ctx.state().card(c.uid);
                        ctx.negateEffects(now);
                        int life = now.incarnation();
                        ctx.atEndPhase(end -> {
                            CardInstance x = end.state().card(now.uid);
                            if (x != null && x.zone() == ZoneType.MONSTER_ZONE && x.incarnation() == life) end.banish(x);
                        });
                    }
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Evolsaur Elias
        r.register(SimpleScript.of(23234094L, on("call", EffectType.TRIGGER).optional().specialSummons()
                .when((ctx, e) -> evolved(ctx, e))
                .condition(ctx -> room(ctx) && me(ctx).hand().stream().anyMatch(c -> fireDino(ctx, c)))
                .resolve(ctx -> summonOne(ctx, me(ctx).hand().stream().filter(c -> fireDino(ctx, c)).toList(), "ygocraft.select.summon_from_hand"))
                .build()));

        // Evolsaur Terias
        r.register(SimpleScript.of(69633792L, on("weaken", EffectType.TRIGGER)
                .when((ctx, e) -> evolved(ctx, e))
                .resolve(ctx -> { if (up(ctx.source())) ctx.modifyStats(ctx.source(), -500, 0); }).build()));

        // Evolzar Solda
        r.register(SimpleScript.of(18511599L,
                on("armor", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT,
                        (ctx, c) -> c == ctx.source() && ctx.overlayCount(c) > 0).build(),
                on("purge", EffectType.TRIGGER).optional().canMissTiming().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.player() == ctx.opponent() && special(s.type())
                                && up(ctx.source()))
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.detach(1))
                        .resolve(ctx -> ctx.destroyAll(ctx.triggerEvents().stream()
                                .filter(e -> e instanceof DuelEvent.Summoned s && s.player() == ctx.opponent() && special(s.type()))
                                .map(e -> ctx.state().card(((DuelEvent.Summoned) e).uid()))
                                .filter(c -> c != null && c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()).toList()))
                        .build()));

        // Primordial Soup
        r.register(SimpleScript.of(78933589L,
                on("activate", EffectType.CARD_ACTIVATION)                    // « only control 1 face-up »
                        .condition(ctx -> me(ctx).spellTraps().stream()
                                .noneMatch(c -> c != ctx.source() && c.isFaceUp() && c.data.id() == ctx.source().data.id()))
                        .build(),
                on("stir", EffectType.IGNITION).oncePerTurn().drawsCards()
                        .condition(ctx -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().isFaceUp() && !handSaurs(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> hand = handSaurs(ctx);
                            if (hand.isEmpty()) return;
                            List<CardInstance> back = ctx.select("ygocraft.select.return_deck", hand, 1, Math.min(2, hand.size()));
                            for (CardInstance c : back) ctx.shuffleIntoDeckOf(c, c.owner);
                            ctx.then();
                            ctx.draw(ctx.controller(), back.size());
                        }).build()));

        // Evo-Force
        r.register(SimpleScript.of(5338223L, on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .condition(ctx -> me(ctx).deck().stream().anyMatch(c -> saur(ctx, c)))
                .cost(Cost.choose("ygocraft.select.tribute_cost", ctx -> me(ctx).monsters().stream()
                        .filter(c -> c.isFaceUp() && Filters.isArchetype(c, "Evoltile") && ctx.canBeTributed(c)).toList(), 1,
                        (ctx, l) -> { ctx.setCostValue(l.getFirst().uid); ctx.tribute(l.getFirst()); }))
                .resolve(ctx -> {
                    List<CardInstance> found = me(ctx).deck().stream().filter(c -> saur(ctx, c)).toList();
                    if (found.isEmpty() || !room(ctx)) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    if (ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c))) {
                        CardInstance by = ctx.state().card(ctx.costValue());
                        if (by != null) ctx.countAsSummonedByEffectOf(ctx.state().card(c.uid), by);
                    }
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Evo-Branch
        r.register(SimpleScript.of(64815084L, on("activate", EffectType.CARD_ACTIVATION).specialSummons().destroysTargets()
                .threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .condition(ctx -> !faceDownTiles(ctx).isEmpty())
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && ctx.race(c) == MonsterRace.REPTILE))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                    List<CardInstance> found = faceDownTiles(ctx);
                    CardInstance c = found.isEmpty() ? null : ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    ctx.destroy(t);
                    if (c != null && room(ctx)) ctx.specialSummon(c, ctx.controller(), BattlePosition.FACE_DOWN_DEFENSE);
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Evoltile Najasho
        r.register(SimpleScript.of(88095331L, on("shed", EffectType.TRIGGER).optional().specialSummons().allowedInDamageStep()
                .when((ctx, e) -> tributedFromField(ctx, e))
                .condition(ctx -> room(ctx) && me(ctx).deck().stream().anyMatch(c -> saur(ctx, c)))
                .resolve(ctx -> {
                    summonOne(ctx, me(ctx).deck().stream().filter(c -> saur(ctx, c)).toList(), "ygocraft.select.special_summon");
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Evo-Instant
        r.register(SimpleScript.of(24362891L, on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .condition(ctx -> me(ctx).deck().stream().anyMatch(c -> saur(ctx, c)))
                .cost(Cost.choose("ygocraft.select.tribute_cost", ctx -> me(ctx).monsters().stream()
                        .filter(c -> (c.isFaceUp() ? ctx.race(c) : c.data.monster().race()) == MonsterRace.REPTILE && ctx.canBeTributed(c))
                        .toList(), 1, (ctx, l) -> ctx.tribute(l.getFirst())))
                .resolve(ctx -> {
                    List<CardInstance> found = me(ctx).deck().stream().filter(c -> saur(ctx, c)).toList();
                    if (found.isEmpty() || !room(ctx)) return;
                    summonOne(ctx, found, "ygocraft.select.special_summon");
                    ctx.shuffleDeck(ctx.controller());
                }).build()));
    }

    private static void others(CardScriptRegistry r) {
        // Dark Blade the Captain of the Evil World
        r.register(SimpleScript.of(57784563L,
                on("capture", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && me(ctx).freeSpellTrapZone() >= 0 && captives(ctx).isEmpty())
                        .cost(Cost.choose("ygocraft.select.banish_graveyard",
                                ctx -> ctx.banishableGraveyardMonsters((x, c) -> c.data.monster().attribute() == Attribute.DARK), 1,
                                (ctx, l) -> ctx.banish(l.getFirst())))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent()
                                && ctx.hasAttribute(c, Attribute.LIGHT) && ctx.levelAtMost(c, 4)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp() && up(ctx.source()) && captives(ctx).isEmpty()
                                    && ctx.equipMonster(t, ctx.source()))
                                ctx.setCardCounter(t, CAPTAIN, ctx.source().uid + 1);
                        }).build(),
                on("shield", EffectType.CONTINUOUS).restriction(RestrictionKind.EQUIPPED_DESTROYED_INSTEAD,
                        (ctx, c) -> ctx.cardCounter(c, CAPTAIN) == ctx.source().uid + 1).build()));

        // Darkstorm Dragon (Gemini : l'effet n'existe qu'après la 2e Invocation Normale)
        r.register(SimpleScript.of(57662975L, on("storm", EffectType.IGNITION).oncePerTurn().destroysSpellTraps(ctx -> true)
                .condition(ctx -> up(ctx.source()) && !ctx.source().isDormantGemini())
                .cost(Cost.choose("ygocraft.select.send_cost", ctx -> java.util.stream.Stream.concat(
                        me(ctx).spellTraps().stream(), java.util.stream.Stream.ofNullable(me(ctx).fieldZone()))
                        .filter(CardInstance::isFaceUp).toList(), 1, (ctx, l) -> ctx.sendToGraveyard(l.getFirst())))
                .resolve(ctx -> ctx.destroyAll(ctx.state().allCards().stream()
                        .filter(c -> c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE).toList()))
                .build()));

        // Tour Bus From the Underworld
        r.register(SimpleScript.of(52823314L, on("tour", EffectType.TRIGGER).allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.data.isMonster()
                        && !Filters.hasName(c, "Tour Bus From the Underworld")))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t)) ctx.shuffleIntoDeckOf(t, t.owner);
                }).build()));

        // Kurivolt
        r.register(SimpleScript.of(40817915L, on("spark", EffectType.IGNITION).specialSummons()
                .condition(ctx -> up(ctx.source()) && room(ctx) && !volts(ctx).isEmpty())
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.data.isExtraDeck() && ctx.overlayCount(c) > 0))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || ctx.overlayCount(t) == 0) return;
                    List<CardInstance> found = volts(ctx);
                    CardInstance unit = ctx.select("ygocraft.select.detach", t.overlayUnits(), 1, 1).getFirst();
                    CardInstance volt = found.isEmpty() ? null : ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    BattlePosition position = volt == null ? null : ctx.choosePosition(volt);
                    ctx.detachMaterial(unit);
                    if (volt != null && room(ctx)) ctx.specialSummon(volt, ctx.controller(), position);
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Over Capacity
        r.register(SimpleScript.of(63193536L, on("activate", EffectType.CARD_ACTIVATION)
                .condition(ctx -> ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.Summoned s && s.player() == ctx.opponent()
                        && special(s.type())))
                .resolve(ctx -> ctx.state().monstersOnField().stream()
                        .filter(c -> c.isFaceUp() && ctx.levelAtMost(c, 2)).toList().forEach(ctx::banish))
                .build()));

        // Xyz Burst
        r.register(SimpleScript.of(30600344L, on("activate", EffectType.CARD_ACTIVATION).destroysSpellTraps(ctx -> true)
                .threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && c.data.isExtraDeck()
                        && c.data.monster().rank() >= 6) && !setCards(ctx).isEmpty())
                .resolve(ctx -> ctx.destroyAll(setCards(ctx))).build()));

        // Darkflare Dragon
        r.register(SimpleScript.of(25460258L,
                on("procedure", EffectType.CONTINUOUS).alsoBanishingEachProcedure(
                        (ctx, c) -> c.data.isMonster() && c.data.monster().attribute() == Attribute.LIGHT,
                        (ctx, c) -> c.data.isMonster() && c.data.monster().attribute() == Attribute.DARK).build(),
                on("flare", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.chooseSet("ygocraft.select.send_cost", ctx -> dragons(ctx), 2,
                                ctx -> me(ctx).hand().stream().anyMatch(c -> dragon(c)) && me(ctx).deck().stream().anyMatch(c -> dragon(c)),
                                (ctx, l) -> l.size() == 2 && l.stream().filter(c -> c.zone() == ZoneType.HAND).count() == 1,
                                (ctx, l) -> l.forEach(ctx::sendToGraveyard)))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD).chosenAfterCost())
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.banish(ctx.target(0)); }).build()));

        // Dragon's Rebirth
        r.register(SimpleScript.of(20638610L, on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .condition(ctx -> !reborn(ctx).isEmpty())
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && ctx.race(c) == MonsterRace.DRAGON))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !ctx.canBanish()) return;
                    List<CardInstance> found = reborn(ctx);
                    CardInstance c = found.isEmpty() ? null : ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    BattlePosition position = c == null ? null : ctx.choosePosition(c);
                    ctx.banish(t);
                    if (t.zone() == ZoneType.MONSTER_ZONE) return;            // « and if you do »
                    if (c != null && room(ctx)) ctx.specialSummon(c, ctx.controller(), position);
                }).build()));
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static com.ygocraft.engine.state.PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean room(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    private static int freeZones(EffectContext ctx) {
        return (int) IntStream.range(0, 5).filter(z -> me(ctx).monsterZoneUsable(z)).count();
    }

    /** La condition est lue avant le coût : la zone de Casinerio sacrifié compte. */
    private static boolean twoZonesAfterTribute(EffectContext ctx) {
        return freeZones(ctx) + (ctx.source().zone() == ZoneType.MONSTER_ZONE ? 1 : 0) >= 2;
    }

    private static boolean special(SummonType type) {
        return type != SummonType.NORMAL && type != SummonType.TRIBUTE && type != SummonType.FLIP && type != SummonType.SET;
    }

    private static boolean saur(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && Filters.isArchetype(c, "Evolsaur") && ctx.canBeSpecialSummoned(c);
    }

    private static boolean fireDino(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && ctx.hasAttribute(c, Attribute.FIRE) && ctx.race(c) == MonsterRace.DINOSAUR && ctx.levelAtMost(c, 6)
                && ctx.canBeSpecialSummoned(c);
    }

    /** Les Dinosaures FEU du Deck dont le nom y est au moins deux fois. */
    private static List<CardInstance> pairs(EffectContext ctx) {
        List<CardInstance> dinos = me(ctx).deck().stream().filter(c -> fireDino(ctx, c)).toList();
        return dinos.stream().filter(c -> dinos.stream().anyMatch(o -> o != c && o.data.name().equals(c.data.name()))).toList();
    }

    private static void summonOne(EffectContext ctx, List<CardInstance> found, String prompt) {
        if (found.isEmpty() || !room(ctx)) return;
        CardInstance c = ctx.select(prompt, found, 1, 1).getFirst();
        ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
    }

    private static boolean evolved(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.Summoned s) || s.uid() != ctx.source().uid || s.type() != SummonType.SPECIAL) return false;
        CardInstance by = ctx.specialSummonedByEffectOf(ctx.source());
        return by != null && by.data.isMonster() && Filters.isArchetype(by, "Evoltile");
    }

    private static boolean tributedFromField(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from() == ZoneType.MONSTER_ZONE
                && ctx.tributedThisTurn(ctx.source(), false);
    }

    private static List<CardInstance> handSaurs(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, "Evolsaur")).toList();
    }

    private static List<CardInstance> faceDownTiles(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, "Evoltile")
                && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_DOWN_DEFENSE)).toList();
    }

    private static List<CardInstance> captives(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.zone() == ZoneType.SPELL_TRAP_ZONE
                && Integer.valueOf(ctx.source().uid).equals(c.equippedToUid()) && ctx.cardCounter(c, CAPTAIN) == ctx.source().uid + 1).toList();
    }

    private static List<CardInstance> volts(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> Filters.hasName(c, "Kurivolt") && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> setCards(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.controller() == ctx.opponent() && c.zone().isOnField() && !c.isFaceUp()
                && c.zone() != ZoneType.OVERLAY).toList();
    }

    private static boolean dragon(CardInstance c) { return c.data.isMonster() && c.data.monster().race() == MonsterRace.DRAGON; }

    private static List<CardInstance> dragons(EffectContext ctx) {
        return java.util.stream.Stream.concat(me(ctx).hand().stream(), me(ctx).deck().stream()).filter(OrcsScriptsD::dragon).toList();
    }

    private static List<CardInstance> reborn(EffectContext ctx) {
        return java.util.stream.Stream.concat(me(ctx).hand().stream(), me(ctx).graveyard().stream())
                .filter(c -> dragon(c) && ctx.canBeSpecialSummoned(c)).toList();
    }
}
