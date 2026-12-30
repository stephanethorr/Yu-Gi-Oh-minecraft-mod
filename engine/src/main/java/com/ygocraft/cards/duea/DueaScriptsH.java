package com.ygocraft.cards.duea;

import com.ygocraft.cards.mfc.MfcScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.cards.mrl.MrlScripts;
import com.ygocraft.cards.special.SpecialScripts10D;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.EventListener;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.SummonProcedure;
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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;

/** Duelist Alliance, lot H. */
final class DueaScriptsH {
    private DueaScriptsH() {}

    private static final long HYMN_OF_LIGHT = 80566312L, SAFFIRA = 56350972L;

    static void register(CardScriptRegistry r) {
        eveningTwilight(r);
        saffira(r);
        warriors(r);
        artifactChakram(r);
        synchros(r);
        spells(r);
        others(r);
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition... defs) { r.register(new SimpleScript(id, List.of(defs))); }

    private static boolean up(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }
    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }
    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }
    private static boolean endPhase(DuelEvent e) { return e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END; }
    private static boolean summonedSelf(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid;
    }

    private static List<CardInstance> graveOf(EffectContext ctx, int player) { return ctx.state().player(player).graveyard(); }

    // ---------------------------------------------------------------- Black Luster Soldier - Envoy of the Evening Twilight

    private static List<CardInstance> graveMonsters(EffectContext ctx, Attribute a) {
        return graveOf(ctx, ctx.controller()).stream().filter(c -> c.data.isMonster() && ctx.hasAttribute(c, a)).toList();
    }

    /** Autant de LUMIÈRE que de TÉNÈBRES au Cimetière (au moins 1), et tous ceux d'un des deux Attributs sont choisis. */
    private static boolean twilightMaterials(EffectContext ctx, List<CardInstance> chosen) {
        List<CardInstance> light = graveMonsters(ctx, Attribute.LIGHT), dark = graveMonsters(ctx, Attribute.DARK);
        return !light.isEmpty() && light.size() == dark.size() && (chosen.containsAll(light) || chosen.containsAll(dark));
    }

    private static boolean banishedForIt(EffectContext ctx, Attribute a) {
        return ctx.banishedCardsForSummon(ctx.source()).keySet().stream().anyMatch(c -> c.data.isMonster() && c.data.monster().attribute() == a);
    }

    private static EffectDefinition.Builder twilightEffect(String key, Attribute a) {
        return on(key, EffectType.TRIGGER).optional()
                .when((ctx, e) -> summonedSelf(ctx, e) && ctx.summonedByOwnProcedure(ctx.source()) && banishedForIt(ctx, a))
                // « You cannot conduct your Battle Phase the turn you activate this effect » : seulement avant la Battle Phase
                .condition(ctx -> ctx.state().phase() == Phase.MAIN1)
                .cost(Cost.of(ctx -> ctx.state().phase() == Phase.MAIN1,
                        ctx -> ctx.restrictThisTurn(RestrictionKind.NO_BATTLE_PHASE, (x, c) -> true)));
    }

    private static void eveningTwilight(CardScriptRegistry r) {
        CardFilter fuel = (ctx, c) -> c.data.isMonster() && (ctx.hasAttribute(c, Attribute.LIGHT) || ctx.hasAttribute(c, Attribute.DARK));
        add(r, 77498348L,
                on("procedure", EffectType.CONTINUOUS).procedure(new SummonProcedure(DueaScriptsH::twilightMaterials, false, 1, fuel,
                        false, false, List.of(), true)).build(),
                on("checked", EffectType.CONTINUOUS).restriction(RestrictionKind.PROCEDURE_CHECKS_CHOSEN, Filters.self()).build(),
                on("also_light", EffectType.CONTINUOUS).restriction(RestrictionKind.ALSO_LIGHT, Filters.self()).build(),
                twilightEffect("twilight_light", Attribute.LIGHT).threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .target(Targeting.exactly(1, Filters.monsterOnField()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.banish(ctx.target(0)); }).build(),
                twilightEffect("twilight_dark", Attribute.DARK)
                        .condition(ctx -> ctx.state().phase() == Phase.MAIN1 && !ctx.state().player(ctx.opponent()).hand().isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> hand = ctx.state().player(ctx.opponent()).hand();
                            if (hand.isEmpty()) return;
                            CardInstance gone = hand.get(ctx.randomIndex(hand.size()));
                            ctx.banishFaceDown(gone);
                            if (gone.zone() != ZoneType.BANISHED) return;
                            int life = gone.incarnation(), uid = gone.uid;
                            int turn = ctx.state().turnNumber() + (ctx.state().turnPlayer() == ctx.controller() ? 1 : 0);
                            ctx.atEndPhaseOfTurn(turn, later -> {
                                CardInstance c = later.state().card(uid);
                                if (c != null && c.zone() == ZoneType.BANISHED && c.incarnation() == life) later.returnToHand(c);
                            });
                        }).build());
    }

    // ---------------------------------------------------------------- Saffira & Hymn of Light

    private static final String RITUAL_TURN = "saffira_ritual", LIGHT_TURN = "saffira_light";

    private static List<Integer> saffiraChoices(EffectContext ctx) {
        var me = ctx.state().player(ctx.controller());
        List<Integer> out = new ArrayList<>();
        if (me.deck().size() >= 2) out.add(0);
        if (!ctx.state().player(ctx.opponent()).hand().isEmpty()) out.add(1);
        if (me.graveyard().stream().anyMatch(c -> c.data.isMonster() && ctx.hasAttribute(c, Attribute.LIGHT))) out.add(2);
        return out;
    }

    private static void saffira(CardScriptRegistry r) {
        add(r, SAFFIRA,
                on("watch", EffectType.CONTINUOUS).onEvent(EventListener.evenIfNegated((ctx, e) -> {
                    int turn = ctx.state().turnNumber();
                    if (summonedSelf(ctx, e) && ((DuelEvent.Summoned) e).type() == SummonType.RITUAL)
                        ctx.setCardCounter(ctx.source(), RITUAL_TURN, turn);
                    if (e instanceof DuelEvent.CardMoved m && m.to() == ZoneType.GRAVEYARD
                            && (m.from() == ZoneType.HAND || m.from() == ZoneType.DECK)) {
                        CardInstance c = ctx.state().card(m.uid());
                        if (c != null && c.data.isMonster() && c.data.monster().attribute() == Attribute.LIGHT)
                            ctx.setCardCounter(ctx.source(), LIGHT_TURN, turn);
                    }
                })).build(),
                on("saffira", EffectType.TRIGGER).optional().hardOncePerTurn().drawsCards().makesDiscard()
                        .when((ctx, e) -> endPhase(e) && monsterUp(ctx.source())
                                && (ctx.cardCounter(ctx.source(), RITUAL_TURN) == ctx.state().turnNumber()
                                || ctx.cardCounter(ctx.source(), LIGHT_TURN) == ctx.state().turnNumber()))
                        .condition(ctx -> !saffiraChoices(ctx).isEmpty())
                        .cost(Cost.declaringEncoded("ygocraft.select.effect",
                                ctx -> saffiraChoices(ctx).stream().map(i -> List.of("ygocraft.option.draw_discard",
                                        "ygocraft.option.foe_discard", "ygocraft.option.light_back").get(i)).toList(),
                                (ctx, i) -> saffiraChoices(ctx).get(i)))
                        .resolve(ctx -> {
                            int me = ctx.controller();
                            if (ctx.costValue() == 0) {
                                ctx.draw(me, 2);
                                List<CardInstance> hand = ctx.state().player(me).hand();
                                ctx.then();
                                if (!hand.isEmpty()) ctx.discard(ctx.select("ygocraft.select.discard", hand, 1, 1).getFirst());
                            } else if (ctx.costValue() == 1) {
                                ctx.discardRandom(ctx.opponent(), 1);
                            } else {
                                List<CardInstance> back = ctx.state().player(me).graveyard().stream()
                                        .filter(c -> c.data.isMonster() && ctx.hasAttribute(c, Attribute.LIGHT)).toList();
                                if (!back.isEmpty()) ctx.returnToHand(ctx.select("ygocraft.select.add_to_hand", back, 1, 1).getFirst());
                            }
                        }).build());

        SimpleScript ritual = MrlScripts.ritualSpell(HYMN_OF_LIGHT, SAFFIRA);
        List<EffectDefinition> hymn = new ArrayList<>(ritual.effects());
        hymn.add(on("hymn_save", EffectType.CONTINUOUS).restriction(RestrictionKind.GRAVE_SAVES_RITUALS, Filters.self()).build());
        r.register(new SimpleScript(HYMN_OF_LIGHT, hymn));
    }

    // ---------------------------------------------------------------- Exchange of Night and Day, Gaia, Breaker, Dogu

    private static boolean warrior(EffectContext ctx, CardInstance c, Attribute a) {
        return c.data.isMonster() && ctx.race(c) == MonsterRace.WARRIOR && ctx.hasAttribute(c, a);
    }

    private static List<CardInstance> partners(EffectContext ctx, Attribute sent, int level) {
        Attribute other = sent == Attribute.LIGHT ? Attribute.DARK : Attribute.LIGHT;
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> warrior(ctx, c, other) && c.data.monster().level() == level).toList();
    }

    private static List<CardInstance> exchangeable(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream().filter(c -> Stream.of(Attribute.LIGHT, Attribute.DARK)
                .anyMatch(a -> warrior(ctx, c, a) && !partners(ctx, a, ctx.level(c)).isEmpty())).toList();
    }

    private static void exchange(EffectContext ctx) {
        if (!up(ctx.source())) return;
        List<CardInstance> pool = exchangeable(ctx);
        if (pool.isEmpty()) return;
        CardInstance sent = ctx.select("ygocraft.select.send_to_graveyard", pool, 1, 1).getFirst();
        Attribute a = warrior(ctx, sent, Attribute.LIGHT) && !partners(ctx, Attribute.LIGHT, ctx.level(sent)).isEmpty()
                ? Attribute.LIGHT : Attribute.DARK;
        int level = ctx.level(sent);
        ctx.sendToGraveyard(sent);
        if (sent.zone() == ZoneType.HAND) return;
        List<CardInstance> found = partners(ctx, a, level);
        if (found.isEmpty()) return;
        ctx.then();
        ctx.returnToHand(ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst());
        ctx.shuffleDeck(ctx.controller());
    }

    private static EffectDefinition exchangeEffect(String key, EffectType type) {
        return on(key, type).hardOncePerTurn()
                .condition(ctx -> (type == EffectType.CARD_ACTIVATION || up(ctx.source())) && !exchangeable(ctx).isEmpty())
                .resolve(DueaScriptsH::exchange).build();
    }

    private static List<CardInstance> midKnightSearch(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> warrior(ctx, c, Attribute.DARK) && c.data.monster().level() == 4).toList();
    }

    private static boolean otherLight(EffectContext ctx, CardInstance c) {
        return c != ctx.source() && ctx.hasAttribute(c, Attribute.LIGHT);
    }

    private static List<CardInstance> notLevels(EffectContext ctx) {
        var me = ctx.state().player(ctx.controller());
        Set<Integer> taken = new java.util.HashSet<>();
        me.monsters().stream().filter(c -> c.isFaceUp() && c.data.monster().hasLevel()).forEach(c -> taken.add(ctx.level(c)));
        me.monsters().stream().filter(c -> !c.isFaceUp() && c.data.monster().hasLevel()).forEach(c -> taken.add(ctx.level(c)));
        me.graveyard().stream().filter(c -> c.data.isMonster() && c.data.monster().hasLevel()).forEach(c -> taken.add(c.data.monster().level()));
        return me.deck().stream().filter(c -> c.data.isMonster() && c.data.monster().hasLevel()
                && !taken.contains(c.data.monster().level())).toList();
    }

    private static void warriors(CardScriptRegistry r) {
        add(r, 3160805L,
                on("activate", EffectType.CARD_ACTIVATION).build(),
                exchangeEffect("activate_exchange", EffectType.CARD_ACTIVATION),
                exchangeEffect("exchange", EffectType.QUICK));

        // Gaia, the Mid-Knight Sun
        add(r, 40371092L,
                on("mid_search", EffectType.IGNITION).hardOncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()) && !midKnightSearch(ctx).isEmpty())
                        .cost(Cost.tributing(Cost.choose("ygocraft.select.tribute",
                                ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                                        .filter(c -> otherLight(ctx, c) && ctx.canBeTributed(c)).toList(),
                                1, (ctx, chosen) -> chosen.forEach(ctx::tribute))))
                        .resolve(ctx -> {
                            List<CardInstance> found = midKnightSearch(ctx);
                            if (found.isEmpty()) return;
                            ctx.returnToHand(ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                            List<CardInstance> hand = ctx.state().player(ctx.controller()).hand();
                            ctx.then();
                            if (!hand.isEmpty())
                                ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_graveyard", hand, 1, 1).getFirst());
                        }).build(),
                on("mid_weaken", EffectType.IGNITION).hardOncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()))
                        .cost(Cost.banishing(Cost.choose("ygocraft.select.banish_graveyard",
                                ctx -> ctx.banishableGraveyardMonsters(Filters.attribute(Attribute.DARK)), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::banish))))
                        .target(Targeting.exactly(1, Filters.faceUpMonster()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && monsterUp(t))
                                ctx.modifyStatsUntil(t, -500, 0, EffectContext.Until.END_OF_NEXT_TURN);
                        }).build());

        // Breaker the Dark Magical Warrior (maximum de compteurs : MfcScripts.SPELL_COUNTER_CAP)
        add(r, 22923081L,
                on("charge_normal", EffectType.TRIGGER)
                        .when((ctx, e) -> summonedSelf(ctx, e) && (((DuelEvent.Summoned) e).type() == SummonType.NORMAL
                                || ((DuelEvent.Summoned) e).type() == SummonType.TRIBUTE))
                        .resolve(ctx -> place(ctx, 2)).build(),
                on("charge_pendulum", EffectType.TRIGGER)
                        .when((ctx, e) -> summonedSelf(ctx, e) && ((DuelEvent.Summoned) e).type() == SummonType.PENDULUM)
                        .resolve(ctx -> place(ctx, 3)).build(),
                on("breaker_atk", EffectType.CONTINUOUS)
                        .scalingAura(Filters.self(), ctx -> 400 * MfcScripts.spellCounters(ctx, ctx.source()), ctx -> 0).build(),
                on("breaker", EffectType.IGNITION).hardOncePerTurn().destroysTargets()
                        .condition(ctx -> monsterUp(ctx.source()))
                        .cost(MfcScripts.removeOwnCounters(1))
                        .target(Targeting.exactly(1, Filters.spellTrapOnField()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build());

        // Dogu
        add(r, 95816395L, on("dogu", EffectType.TRIGGER).optional().hardOncePerTurn()
                .when((ctx, e) -> endPhase(e) && ctx.sentByOpponentFromMyPossessionThisTurn(ctx.source()))
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !notLevels(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = notLevels(ctx);
                    if (found.isEmpty()) return;
                    ctx.returnToHand(ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst());
                    ctx.shuffleDeck(ctx.controller());
                }).build());
    }

    private static void place(EffectContext ctx, int n) {
        for (int i = 0; i < n && monsterUp(ctx.source()); i++) MfcScripts.placeSpellCounter(ctx, ctx.source());
    }

    // ---------------------------------------------------------------- Artifact Chakram

    private static boolean wouldDestroyMyBackrow(EffectContext ctx) {
        var link = ctx.respondingTo();
        if (link == null || !ctx.destroysSpellTrapsOf(link)) return false;
        int me = ctx.controller();
        if (!link.targetUids().isEmpty())
            return link.targetUids().stream().map(ctx.state()::card).anyMatch(c -> c != null && c.controller() == me
                    && (c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE));
        var side = ctx.state().player(me);
        return (!side.spellTraps().isEmpty() || side.fieldZone() != null) && SpecialScripts10D.wouldDestroy(ctx, link, me) > 0;
    }

    private static List<CardInstance> mySetBackrow(EffectContext ctx) {
        var me = ctx.state().player(ctx.controller());
        List<CardInstance> out = new ArrayList<>(me.spellTraps().stream().filter(c -> !c.isFaceUp()).toList());
        if (me.fieldZone() != null && !me.fieldZone().isFaceUp()) out.add(me.fieldZone());
        return out;
    }

    private static void artifactChakram(CardScriptRegistry r) {
        add(r, 8873112L,
                on("as_spell", EffectType.CONTINUOUS).restriction(RestrictionKind.MAY_BE_SET_AS_SPELL, Filters.self()).build(),
                on("return", EffectType.TRIGGER).allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.state().turnPlayer() == ctx.opponent()
                                && ctx.zoneWhenItLeftTheField(ctx.source()) == ZoneType.SPELL_TRAP_ZONE
                                && !ctx.wasFaceUpWhenItLeftTheField(ctx.source()))
                        .resolve(ctx -> {
                            CardInstance s = ctx.source();
                            if (s.zone() == ZoneType.GRAVEYARD && room(ctx) && ctx.canBeSpecialSummoned(s))
                                ctx.specialSummon(s, ctx.controller(), ctx.choosePosition(s));
                        }).build(),
                on("chakram_hand", EffectType.QUICK).fromHand().specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && room(ctx) && wouldDestroyMyBackrow(ctx)
                                && ctx.canBeSpecialSummoned(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.return_to_hand", DueaScriptsH::mySetBackrow, 1,
                                (ctx, chosen) -> chosen.forEach(ctx::returnToHand)))
                        .resolve(ctx -> {
                            CardInstance s = ctx.source();
                            if (s.zone() == ZoneType.HAND && room(ctx) && ctx.canBeSpecialSummoned(s))
                                ctx.specialSummon(s, ctx.controller(), ctx.choosePosition(s));
                        }).build());
    }

    // ---------------------------------------------------------------- Ascension Sky Dragon, Samsara

    private static final String ASCENDED = "ascension_synchro";

    private static List<CardInstance> revivable(EffectContext ctx) {
        CardInstance self = ctx.source();
        if (ctx.previousCardCounter(self, ASCENDED) == 0 || !ctx.allSynchroMaterialsInGraveyard(self)) return List.of();
        List<CardInstance> back = ctx.synchroMaterialsInGraveyard(self);
        var me = ctx.state().player(ctx.controller());
        long free = java.util.stream.IntStream.range(0, 5).filter(i -> me.monsterZone(i) == null).count();
        return back.size() <= free && back.stream().allMatch(c -> c.owner == ctx.controller() && ctx.canBeSpecialSummoned(c))
                ? back : List.of();
    }

    private static List<CardInstance> graveTargets(EffectContext ctx) {
        return Stream.concat(graveOf(ctx, 0).stream(), graveOf(ctx, 1).stream()).toList();
    }

    private static void synchros(CardScriptRegistry r) {
        add(r, 37910722L,
                on("ascension_atk", EffectType.TRIGGER)
                        .when((ctx, e) -> summonedSelf(ctx, e) && ((DuelEvent.Summoned) e).type() == SummonType.SYNCHRO)
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            int n = ctx.state().player(ctx.controller()).hand().size();
                            if (monsterUp(self) && n > 0) ctx.modifyStats(self, 800 * n, 0);
                        }).build(),
                on("watch", EffectType.CONTINUOUS).onEvent(EventListener.evenIfNegated((ctx, e) -> {
                    if (summonedSelf(ctx, e) && ((DuelEvent.Summoned) e).type() == SummonType.SYNCHRO)
                        ctx.setCardCounter(ctx.source(), ASCENDED, 1);
                })).build(),
                on("ascension_back", EffectType.TRIGGER).optional().hardOncePerTurn().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD
                                && ctx.destroyedOnFieldByOpponentThisTurn(ctx.source())
                                && ctx.controllerWhenItLeftTheField(ctx.source()) == ctx.controller())
                        .condition(ctx -> !revivable(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> back = revivable(ctx);
                            List<BattlePosition> positions = back.stream().map(ctx::choosePosition).toList();
                            for (int i = 0; i < back.size(); i++)
                                if (ctx.specialSummon(back.get(i), ctx.controller(), positions.get(i))) ctx.negateEffects(back.get(i));
                        }).build());

        add(r, 29143726L, on("samsara", EffectType.TRIGGER).optional().hardOncePerTurn().specialSummons().allowedInDamageStep()
                .when((ctx, e) -> {
                    CardInstance s = ctx.source();
                    if (s.zone() != ZoneType.GRAVEYARD) return false;
                    if (e instanceof DuelEvent.CardDestroyed d) return d.uid() == s.uid && d.byBattle();
                    return e instanceof DuelEvent.CardMoved m && m.uid() == s.uid && m.from().isOnField() && m.to() == ZoneType.GRAVEYARD
                            && ctx.sentToGraveyardByOpponentThisTurn(s) && ctx.controllerWhenItLeftTheField(s) == ctx.controller();
                })
                .condition(ctx -> room(ctx))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.data.isMonster()
                        && !Filters.hasName(c, "Samsara, Dragon of Rebirth") && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && room(ctx)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                }).build());
    }

    // ---------------------------------------------------------------- Magical Spring, Card Advance, Typhoon

    private static boolean spellTrap(CardInstance c) { return c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE; }

    private static List<CardInstance> backrow(EffectContext ctx, int player) {
        var p = ctx.state().player(player);
        List<CardInstance> out = new ArrayList<>(p.spellTraps());
        if (p.fieldZone() != null) out.add(p.fieldZone());
        return out;
    }

    private static int faceUpBackrow(EffectContext ctx, int player) {
        return (int) backrow(ctx, player).stream().filter(CardInstance::isFaceUp).count();
    }

    private static void spells(CardScriptRegistry r) {
        // Magical Spring
        add(r, 43455065L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().drawsCards().makesDiscard()
                .condition(ctx -> {
                    int n = faceUpBackrow(ctx, ctx.opponent());
                    return n > 0 && ctx.state().player(ctx.controller()).deck().size() >= n;
                })
                .resolve(ctx -> {
                    int me = ctx.controller(), foe = ctx.opponent(), n = faceUpBackrow(ctx, foe);
                    ctx.draw(me, n);
                    int back = faceUpBackrow(ctx, me);
                    List<CardInstance> hand = ctx.state().player(me).hand();
                    int out = Math.min(back, hand.size());
                    if (n > 0 && out > 0) {
                        ctx.then();
                        ctx.select("ygocraft.select.discard", hand, out, out).forEach(ctx::discard);
                    }
                    int last = ctx.state().turnNumber() + (ctx.state().turnPlayer() == me ? 1 : 2);
                    CardFilter theirs = (x, c) -> spellTrap(c) && c.controller() == foe;
                    ctx.restrictUntilEndOfTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, theirs, last);
                    // un Piège Monstre reste une carte Piège : ni au combat
                    ctx.restrictUntilEndOfTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (x, c) -> c.zone() == ZoneType.MONSTER_ZONE
                            && c.controller() == foe && c.data.isTrap(), last);
                    ctx.restrictUntilEndOfTurn(RestrictionKind.EFFECTS_CANNOT_BE_NEGATED, (x, c) -> (spellTrap(c)
                            || c.zone() == ZoneType.MONSTER_ZONE && c.data.isTrap()) && c.controller() == foe, last);
                }).build());

        // Card Advance
        add(r, 52112003L, on("activate", EffectType.CARD_ACTIVATION)
                .condition(ctx -> !ctx.state().player(ctx.controller()).deck().isEmpty() && !ctx.extraTributeSummonGained())
                .resolve(ctx -> {
                    List<CardInstance> deck = ctx.state().player(ctx.controller()).deck();
                    int max = Math.min(5, deck.size());
                    if (max > 0) {
                        int n = max == 1 ? 1 : 1 + ctx.chooseOption(ctx.controller(), "ygocraft.select.card_count",
                                java.util.stream.IntStream.rangeClosed(1, max).mapToObj(i -> "ygocraft.option.number_" + i).toList());
                        List<CardInstance> top = List.copyOf(deck.subList(0, n));
                        ctx.reorderDeckTop(ctx.controller(), ctx.select("ygocraft.select.big_eye", top, n, n));
                    }
                    ctx.grantExtraTributeSummon();
                }).build());

        // Typhoon
        add(r, 14883228L, on("activate", EffectType.CARD_ACTIVATION).fromHand().destroysTargets()
                .condition(ctx -> ctx.source().zone() != ZoneType.HAND
                        || backrow(ctx, ctx.controller()).isEmpty() && backrow(ctx, ctx.opponent()).size() >= 2)
                .target(Targeting.exactly(1, (ctx, c) -> spellTrap(c) && c.isFaceUp() && c != ctx.source()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build());
    }

    // ---------------------------------------------------------------- Bashing Shield, Quantum Cat, Ghosts From the Past

    private static final List<MonsterRace> RACES = Arrays.asList(MonsterRace.values());
    private static final List<Attribute> ATTRIBUTES = Arrays.asList(Attribute.values());

    private static boolean normalSummoned(EffectContext ctx, CardInstance c) {
        return ctx.cardCounter(c, EffectContext.NORMAL_SUMMONED_COUNTER) > 0;
    }

    private static List<CardInstance> fuel(EffectContext ctx) { return ctx.banishableGraveyardMonsters((x, c) -> c.data.isMonster()); }

    private static void others(CardScriptRegistry r) {
        // Bashing Shield
        CardFilter normal = (ctx, c) -> normalSummoned(ctx, c);
        add(r, 88610708L, MrdScripts.equipActivation(Filters.faceUpMonster().and(normal), 1000, 0),
                com.ygocraft.cards.lob.LobScripts.equipOnlyTo(normal),
                on("bash", EffectType.CONTINUOUS).restriction(RestrictionKind.NO_BATTLE_DAMAGE_IN_ITS_BATTLES,
                        (ctx, c) -> c == ctx.equippedMonster(ctx.source()) && c.controller() == ctx.controller()).build());

        // Quantum Cat : Type puis Attribut déclarés à l'activation (une valeur = type * 16 + attribut)
        add(r, 87772572L, on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .condition(DueaScriptsH::room)
                .cost(Cost.declaring(Cost.declaringEncoded("ygocraft.select.declare_type",
                                ctx -> RACES.stream().map(x -> "ygocraft.race." + x.name().toLowerCase(Locale.ROOT)).toList(),
                                (ctx, i) -> i * 16),
                        "ygocraft.select.declare_attribute",
                        ctx -> ATTRIBUTES.stream().map(x -> "ygocraft.attribute." + x.name().toLowerCase(Locale.ROOT)).toList()))
                .resolve(ctx -> {
                    MonsterData as = new MonsterData(MonsterFrame.NORMAL, Set.of(), ATTRIBUTES.get(ctx.costValue() % 16),
                            RACES.get(ctx.costValue() / 16), 4, 0, 2200);
                    ctx.specialSummonAsTrapMonster(as, ctx.choosePosition(ctx.source()));
                }).build());

        // Ghosts From the Past
        add(r, 51099515L, on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep()
                .condition(ctx -> ctx.state().damageTiming() == null
                        || ctx.state().damageTiming() != com.ygocraft.engine.phase.DamageStepTiming.CALCULATION
                        && ctx.state().damageTiming() != com.ygocraft.engine.phase.DamageStepTiming.END)
                .cost(Cost.banishing(Cost.choose("ygocraft.select.banish_graveyard", DueaScriptsH::fuel, 2,
                        (ctx, chosen) -> chosen.forEach(ctx::banish))))
                .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.position().isAttack() && ctx.effectiveAtk(c) > 0))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && monsterUp(t))
                        ctx.modifyStatsUntil(t, -ctx.effectiveAtk(t), 0, EffectContext.Until.END_OF_TURN);
                }).build());
    }
}
