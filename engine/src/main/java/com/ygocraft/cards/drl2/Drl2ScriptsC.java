package com.ygocraft.cards.drl2;

import com.ygocraft.cards.mrl.MrlScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterAbility;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.StatAura;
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

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;

/** Dragons of Legend 2, lot C. */
final class Drl2ScriptsC {
    private Drl2ScriptsC() {}

    private static final String PRINCESS = "Prediction Princess", ACTRESS = "Aquaactress";

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition... effects) {
        r.register(new SimpleScript(id, List.of(effects)));
    }

    static void register(CardScriptRegistry r) {
        princesses(r);
        aquarium(r);
    }

    // ------------------------------------------------------------------ Prediction Princess

    private static void princesses(CardScriptRegistry r) {
        // Coinorma
        add(r, 32231618L, on("flip", EffectType.FLIP).optional().specialSummons()
                .condition(ctx -> room(ctx) && !flippers(ctx, true).isEmpty())
                .resolve(ctx -> {
                    var found = flippers(ctx, true);
                    if (!room(ctx) || found.isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    boolean fromDeck = c.zone() == ZoneType.DECK;
                    ctx.specialSummon(c, ctx.controller(), BattlePosition.FACE_DOWN_DEFENSE);
                    if (fromDeck) ctx.shuffleDeck(ctx.controller());
                    ctx.restrictThisTurn(RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED,
                            (x, m) -> m.controller() == x.controller() && !Filters.isArchetype(m, PRINCESS));
                }).build());

        // Petalelf
        add(r, 68625727L, on("flip", EffectType.FLIP).optional().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> !attackers(ctx).isEmpty())
                .resolve(ctx -> {
                    for (CardInstance m : attackers(ctx)) {
                        ctx.changePosition(m, BattlePosition.FACE_UP_DEFENSE);
                        if (m.position().isDefense()) ctx.lockPositionUntilTurn(m, Integer.MAX_VALUE);
                    }
                }).build());

        // Astromorrigan
        add(r, 5010422L, on("flip", EffectType.FLIP).inflictsDamage(DamageThreat.OPPONENT)
                .resolve(ctx -> ctx.atEndPhase(end -> {
                    List<CardInstance> doomed = monsters(end, end.opponent()).stream().filter(m -> m.position().isDefense()).toList();
                    if (doomed.isEmpty()) return;
                    end.destroyAll(doomed);
                    int destroyed = (int) doomed.stream().filter(m -> m.zone() != ZoneType.MONSTER_ZONE).count();
                    if (destroyed > 0) end.inflictDamage(end.opponent(), 500 * destroyed);
                })).build());

        // Arrowsylph / Crystaldine
        add(r, 31118030L, recover("flip", c -> c.data.isSpell() && c.data.spellType() == com.ygocraft.engine.card.SpellType.RITUAL));
        add(r, 67503139L, recover("flip", c -> c.data.isMonster() && c.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.RITUAL));

        // Tarotrei
        add(r, 94997874L,
                on("tarot_call", EffectType.TRIGGER).optional().oncePerTurn().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END
                                && ctx.state().turnPlayer() == ctx.controller() && up(ctx.source()))
                        .condition(ctx -> room(ctx) && !flippers(ctx, false).isEmpty())
                        .resolve(ctx -> {
                            var found = flippers(ctx, false);
                            if (!room(ctx) || found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), BattlePosition.FACE_DOWN_DEFENSE);
                        }).build(),
                on("tarot#up", EffectType.QUICK).hardOncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && !c.isFaceUp()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.changePosition(t, BattlePosition.FACE_UP_ATTACK);
                        }).build(),
                on("tarot#down", EffectType.QUICK).hardOncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> ctx.canBeTurnedFaceDown(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.changePosition(t, BattlePosition.FACE_DOWN_DEFENSE);
                        }).build());

        // Prediction Ritual
        List<EffectDefinition> ritual = new ArrayList<>(MrlScripts.ritualSpell(30392583L, 94997874L).effects());
        ritual.add(on("grave_ritual_search", EffectType.IGNITION)
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !ctx.sentToGraveyardThisTurn(ctx.source())
                        && !princessMonsters(ctx).isEmpty())
                .cost(banishSelf())
                .resolve(ctx -> search(ctx, princessMonsters(ctx))).build());
        r.register(new SimpleScript(30392583L, ritual));

        // Black Cat-astrophe
        CardFilter turnable = (ctx, c) -> ctx.canBeTurnedFaceDown(c);
        add(r, 67381587L,
                on("activate", EffectType.CARD_ACTIVATION)
                        .condition(ctx -> ctx.state().turnPlayer() == ctx.opponent() && ctx.state().phase() == Phase.BATTLE
                                && monsters(ctx, ctx.controller()).stream().filter(m -> m.position() == BattlePosition.FACE_DOWN_DEFENSE).count() >= 2)
                        .resolve(EffectContext::endBattlePhase).build(),
                on("grave_cats", EffectType.QUICK)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD)
                        .cost(banishSelf())
                        .target(Targeting.exactly(2, turnable).withSetRule((ctx, s) -> s.size() == 2
                                && s.stream().anyMatch(m -> Filters.isArchetype(m, PRINCESS))))
                        .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).toList()
                                .forEach(m -> ctx.changePosition(m, BattlePosition.FACE_DOWN_DEFENSE))).build());
    }

    /** FLIP : ajouter à la main 1 carte voulue depuis le Deck OU le Cimetière (sous un verrou de recherche, le Cimetière reste). */
    private static EffectDefinition recover(String key, Predicate<CardInstance> wanted) {
        return on(key, EffectType.FLIP).optional()
                .condition(ctx -> !recoverable(ctx, wanted).isEmpty())
                .resolve(ctx -> {
                    var found = recoverable(ctx, wanted);
                    if (found.isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.search_deck_or_graveyard", found, 1, 1).getFirst();
                    boolean fromDeck = c.zone() == ZoneType.DECK;
                    ctx.returnToHand(c);
                    ctx.reveal(c);
                    if (fromDeck) ctx.shuffleDeck(ctx.controller());
                }).build();
    }

    private static List<CardInstance> recoverable(EffectContext ctx, Predicate<CardInstance> wanted) {
        var me = ctx.state().player(ctx.controller());
        boolean locked = ctx.isRuleActive(RestrictionKind.NO_SEARCH) || ctx.isRuleActive(RestrictionKind.DECK_LOCKED);
        return Stream.concat(locked ? Stream.empty() : me.deck().stream(), me.graveyard().stream()).filter(wanted).toList();
    }

    private static List<CardInstance> princessMonsters(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> c.data.isMonster() && Filters.isArchetype(c, PRINCESS)).toList();
    }

    /** Monstres Flip posables face verso : Coinorma (main ou Deck, Niveau 3+) ou Tarotrei (main ou Cimetière). */
    private static List<CardInstance> flippers(EffectContext ctx, boolean coinorma) {
        var me = ctx.state().player(ctx.controller());
        return Stream.concat(me.hand().stream(), coinorma ? me.deck().stream() : me.graveyard().stream())
                .filter(c -> c.data.isMonster() && c.data.monster().abilities().contains(MonsterAbility.FLIP)
                        && (!coinorma || c.data.monster().level() >= 3)
                        && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_DOWN_DEFENSE)).toList();
    }

    private static List<CardInstance> attackers(EffectContext ctx) {
        return monsters(ctx, ctx.opponent()).stream().filter(m -> m.isFaceUp() && m.position().isAttack()).toList();
    }

    // ------------------------------------------------------------------ Aquaactress / Aquarium

    private static void aquarium(CardScriptRegistry r) {
        // Tetra / Arowana
        add(r, 39260991L, searcher("aquarium", c -> Filters.isArchetype(c, "Aquarium")));
        add(r, 92053608L, searcher("actress", c -> c.data.isMonster() && Filters.isArchetype(c, ACTRESS)));

        // Guppy
        add(r, 66668900L, on("guppy", EffectType.IGNITION).oncePerTurn().specialSummons()
                .condition(ctx -> up(ctx.source()) && room(ctx) && !handActresses(ctx).isEmpty())
                .resolve(ctx -> {
                    var found = handActresses(ctx);
                    if (!room(ctx) || found.isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    ctx.specialSummon(c, ctx.controller(), BattlePosition.FACE_UP_ATTACK);
                }).build());

        // Aquarium Stage
        add(r, 29047353L, on("activate", EffectType.CARD_ACTIVATION).build(),
                on("stage_battle", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (ctx, c) -> {
                    if (c.controller() != ctx.controller() || !water(ctx, c)) return false;
                    CardInstance other = c == ctx.attacker() ? ctx.attackTarget() : c == ctx.attackTarget() ? ctx.attacker() : null;
                    return other != null && !water(ctx, other);
                }).build(),
                on("stage_ward", EffectType.CONTINUOUS).restriction(RestrictionKind.UNAFFECTED_BY_OPPONENT_MONSTER_EFFECTS,
                        (ctx, c) -> c.controller() == ctx.controller() && Filters.isArchetype(c, ACTRESS)).build(),
                aquaRevival("stage_revive", false));

        // Aquarium Set
        add(r, 65446452L, on("activate", EffectType.CARD_ACTIVATION).build(),
                on("set_water", EffectType.CONTINUOUS).aura(new StatAura((ctx, c) -> c.controller() == ctx.controller()
                        && water(ctx, c), 300, 300)).build(),
                on("set_actress", EffectType.CONTINUOUS).aura(new StatAura((ctx, c) -> c.controller() == ctx.controller()
                        && Filters.isArchetype(c, ACTRESS), 300, 300)).build(),
                aquaRevival("set_revive", true));

        // Aquarium Lighting
        add(r, 91831066L, on("activate", EffectType.CARD_ACTIVATION).build(),
                on("unique", EffectType.CONTINUOUS).restriction(RestrictionKind.UNIQUE_FACE_UP, (ctx, c) -> false).build(),
                on("lighting", EffectType.TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.BEFORE_CALCULATION
                                && ctx.source().zone().isOnField() && ctx.source().isFaceUp() && battler(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance m = battler(ctx);
                            if (m == null) return;
                            ctx.modifyStatsUntil(m, ctx.effectiveAtk(m), ctx.effectiveDef(m), EffectContext.Until.END_OF_DAMAGE_CALCULATION);
                        }).build(),
                aquaRevival("lighting_revive", true));

        // Aqua Story - Urashima
        add(r, 28325165L, on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep()
                .condition(ctx -> (ctx.state().damageTiming() == null || ctx.damageNotYetCalculated())
                        && ctx.state().player(ctx.controller()).graveyard().stream()
                                .anyMatch(c -> c.data.isMonster() && Filters.isArchetype(c, ACTRESS)))
                .target(Targeting.exactly(1, (ctx, c) -> up(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !up(t)) return;
                    int uid = t.uid, body = t.incarnation();
                    ctx.setFinalAtkThisTurn(t, 100);
                    ctx.setFinalDefThisTurn(t, 100);
                    ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN, (x, m) -> m.uid == uid && m.incarnation() == body);
                    ctx.unaffectedByPlayerThisTurn(t, ctx.opponent());
                }).build());
    }

    private static EffectDefinition searcher(String key, Predicate<CardInstance> wanted) {
        return on(key, EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()) && ctx.state().player(ctx.controller()).deck().stream().anyMatch(wanted))
                .resolve(ctx -> search(ctx, ctx.state().player(ctx.controller()).deck().stream().filter(wanted).toList())).build();
    }

    private static void search(EffectContext ctx, List<CardInstance> found) {
        if (found.isEmpty()) return;
        CardInstance c = ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst();
        ctx.returnToHand(c);
        ctx.reveal(c);
        ctx.shuffleDeck(ctx.controller());
    }

    /** « If this card is sent from the field to the Graveyard » : relever un Aqua, puis seulement des Aqua ce tour. */
    private static EffectDefinition aquaRevival(String key, boolean damageStep) {
        var b = on(key, EffectType.TRIGGER).optional().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                        && m.to() == ZoneType.GRAVEYARD)
                .condition(Drl2ScriptsC::room)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                        && c.data.monster().race() == MonsterRace.AQUA && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    if (room(ctx)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                    ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING,
                            (x, m) -> x.race(m) != MonsterRace.AQUA);
                });
        return damageStep ? b.allowedInDamageStep().build() : b.build();
    }

    /** Votre Aquaactress qui combat un monstre adverse. */
    private static CardInstance battler(EffectContext ctx) {
        CardInstance a = ctx.attacker(), t = ctx.attackTarget();
        if (a == null || t == null || a.controller() == t.controller()) return null;
        CardInstance mine = a.controller() == ctx.controller() ? a : t;
        return up(mine) && mine.controller() == ctx.controller() && Filters.isArchetype(mine, ACTRESS) ? mine : null;
    }

    private static List<CardInstance> handActresses(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream()
                .filter(c -> c.data.isMonster() && Filters.isArchetype(c, ACTRESS) && ctx.canBeSpecialSummoned(c)).toList();
    }

    // ------------------------------------------------------------------ communs

    private static Cost banishSelf() {
        return Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard(), ctx -> ctx.banish(ctx.source()));
    }

    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean water(EffectContext ctx, CardInstance c) { return c.data.isMonster() && ctx.hasAttribute(c, Attribute.WATER); }

    private static List<CardInstance> monsters(EffectContext ctx, int player) { return ctx.state().player(player).monsters(); }
}
