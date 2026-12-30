package com.ygocraft.cards.duea;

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
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import static com.ygocraft.engine.effect.EffectType.*;

/** Duelist Alliance, lot C. */
final class DueaScriptsC {
    private DueaScriptsC() {}

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter filter) {
        return on(key, CONTINUOUS).restriction(kind, filter);
    }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static boolean up(CardInstance c) { return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean onFieldUp(CardInstance c) { return c.zone() == ZoneType.SPELL_TRAP_ZONE && c.isFaceUp(); }

    private static boolean yangZing(CardInstance c) { return Filters.isArchetype(c, "Yang Zing"); }

    private static Cost sendSelf() {
        return Cost.of(ctx -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE, ctx -> ctx.sendToGraveyard(ctx.source()));
    }

    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).monsters().size() < 5; }

    private static List<CardInstance> deck(EffectContext ctx) { return ctx.state().player(ctx.controller()).deck(); }

    private static List<CardInstance> grave(EffectContext ctx) { return ctx.state().player(ctx.controller()).graveyard(); }

    private static List<CardInstance> deckYangZing(EffectContext ctx, long except) {
        return deck(ctx).stream().filter(c -> c.data.isMonster() && yangZing(c) && c.data.id() != except && ctx.canBeSpecialSummoned(c)).toList();
    }

    /** Détruite (combat ou effet) sur votre Terrain, puis dans VOTRE Cimetière. */
    private static boolean destroyedOfYours(EffectContext ctx, CardInstance c) {
        return c != null && c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                && ctx.controllerWhenItLeftTheField(c) == ctx.controller() && ctx.destroyedOnFieldThisTurn(c);
    }

    /** « When this card you control is destroyed … : Special Summon 1 "Yang Zing" from your Deck » (position null : au choix). */
    private static EffectDefinition.Builder heir(long id, BattlePosition position) {
        return on("grave_heir", TRIGGER).optional().canMissTiming().hardOncePerTurn().allowedInDamageStep().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                        && destroyedOfYours(ctx, ctx.source()) && room(ctx) && !deckYangZing(ctx, id).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = deckYangZing(ctx, id);
                    if (!room(ctx) || found.isEmpty()) return;
                    CardInstance m = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    ctx.specialSummon(m, ctx.controller(), position != null ? position : ctx.choosePosition(m));
                    ctx.shuffleDeck(ctx.controller());
                });
    }

    /** Synchros de l'Extra Deck qu'on peut Invoquer avec des Matériels qui passent {@code allowed}. */
    private static List<CardInstance> synchros(EffectContext ctx, Predicate<List<CardInstance>> allowed) {
        return ctx.state().player(ctx.controller()).extraDeck().stream()
                .filter(c -> c.data.isMonster() && c.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.SYNCHRO
                        && ctx.synchroMaterialSets(c).stream().anyMatch(allowed)).toList();
    }

    private static void synchroNow(EffectContext ctx, Predicate<List<CardInstance>> allowed) {
        List<CardInstance> options = synchros(ctx, allowed);
        if (options.isEmpty()) return;
        CardInstance m = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
        List<List<CardInstance>> sets = new ArrayList<>(ctx.synchroMaterialSets(m).stream().filter(allowed).toList());
        List<CardInstance> chosen = new ArrayList<>();
        while (sets.stream().noneMatch(s -> s.size() == chosen.size())) {
            var next = sets.stream().flatMap(List::stream).distinct().filter(c -> !chosen.contains(c)).toList();
            CardInstance pick = next.size() == 1 ? next.getFirst() : ctx.select("ygocraft.select.synchro_material", next, 1, 1).getFirst();
            chosen.add(pick);
            sets.removeIf(s -> !s.contains(pick));
        }
        ctx.synchroSummon(m, chosen, ctx.choosePosition(m));
    }

    private static boolean mainOrBattle(EffectContext ctx) {
        Phase p = ctx.state().phase();
        return p == Phase.MAIN1 || p == Phase.MAIN2 || p == Phase.BATTLE;
    }

    /** « Once per turn, during your opponent's Main/Battle Phase: Synchro Summon using only "Yang Zing" monsters you control ». */
    private static EffectDefinition.Builder yangZingSynchro() {
        Predicate<List<CardInstance>> only = s -> s.stream().allMatch(c -> up(c) && yangZing(c));
        return on("yang_synchro", QUICK).oncePerTurn().specialSummons()
                .condition(ctx -> up(ctx.source()) && ctx.state().turnPlayer() == ctx.opponent() && mainOrBattle(ctx)
                        && !synchros(ctx, s -> only.test(s) && s.stream().allMatch(c -> c.controller() == ctx.controller())).isEmpty())
                .resolve(ctx -> synchroNow(ctx, s -> only.test(s) && s.stream().allMatch(c -> c.controller() == ctx.controller())));
    }

    static void register(CardScriptRegistry r) {
        yangZings(r);
        others(r);
    }

    private static void yangZings(CardScriptRegistry r) {
        // Suanni, Fire of the Yang Zing
        add(r, 30106950L, heir(30106950L, BattlePosition.FACE_UP_DEFENSE), yangZingSynchro(),
                rule("gift", RestrictionKind.SYNCHRO_BONUS_500, Filters.self()));
        // Bi'an, Earth of the Yang Zing
        add(r, 66500065L, heir(66500065L, BattlePosition.FACE_UP_DEFENSE), yangZingSynchro(),
                rule("gift", RestrictionKind.SYNCHRO_BATTLE_GUARD, Filters.self()));
        // Bixi, Water of the Yang Zing
        add(r, 2095764L, heir(2095764L, BattlePosition.FACE_UP_ATTACK), yangZingSynchro(),
                rule("gift", RestrictionKind.SYNCHRO_TRAP_IMMUNE, Filters.self()));
        // Pulao, Wind of the Yang Zing
        add(r, 35089369L, heir(35089369L, BattlePosition.FACE_UP_ATTACK), yangZingSynchro(),
                rule("gift", RestrictionKind.SYNCHRO_SPELL_IMMUNE, Filters.self()));

        // Chiwen, Light of the Yang Zing — « 1 effet de Chiwen par tour » : les deux clés partagent « grave_heir ».
        add(r, 61488417L,
                heir(61488417L, null),
                on("grave_heir#return", TRIGGER).optional().canMissTiming().hardOncePerTurn().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.CardDestroyed d) || d.uid() == ctx.source().uid
                                    || ctx.source().zone() != ZoneType.GRAVEYARD || !room(ctx) || !ctx.canBeSpecialSummoned(ctx.source()))
                                return false;
                            // détruite en même temps que l'autre : elle n'était pas encore au Cimetière
                            if (ctx.triggerEvents().stream().anyMatch(o -> o instanceof DuelEvent.CardDestroyed s && s.uid() == ctx.source().uid))
                                return false;
                            CardInstance c = ctx.state().card(d.uid());
                            return c != null && c.data.isMonster() && yangZing(c) && destroyedOfYours(ctx, c)
                                    && ctx.zoneWhenItLeftTheField(c) == ZoneType.MONSTER_ZONE;
                        })
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (self.zone() == ZoneType.GRAVEYARD && room(ctx) && ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self)))
                                ctx.banishWhenItLeaves(self);
                        }));

        // Baxia, Brightness of the Yang Zing
        add(r, 83755611L,
                on("baxia_shuffle", TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.SYNCHRO
                                && ctx.synchroMaterialAttributeCount(ctx.source(), MonsterRace.WYRM) > 0)
                        .target(Targeting.copying(ctx -> Targeting.upTo(
                                ctx.synchroMaterialAttributeCount(ctx.source(), MonsterRace.WYRM), (x, c) -> c.zone().isOnField())))
                        .resolve(ctx -> {
                            for (CardInstance t : List.copyOf(ctx.targets())) if (ctx.isStillValidTarget(t)) ctx.shuffleIntoDeckOf(t, t.owner);
                        }),
                on("baxia_swap", IGNITION).oncePerTurn().specialSummons()
                        .threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .condition(ctx -> up(ctx.source()))
                        .target(Targeting.oneEach(
                                (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.controller()
                                        && (room(ctx) || c.zone() == ZoneType.MONSTER_ZONE),
                                (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                                        && ctx.levelAtMost(c, 4) && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance doomed = ctx.targets().stream().filter(c -> c.zone().isOnField()).findFirst().orElse(null);
                            CardInstance back = ctx.targets().stream().filter(c -> c.zone() == ZoneType.GRAVEYARD).findFirst().orElse(null);
                            if (doomed == null || !ctx.isStillValidTarget(doomed) || !ctx.destroy(doomed)) return;
                            if (back != null && ctx.isStillValidTarget(back) && room(ctx))
                                ctx.specialSummon(back, ctx.controller(), ctx.choosePosition(back));
                        }));

        // Yang Zing Path
        CardFilter returnable = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster() && yangZing(c);
        add(r, 17183908L, on("path", CARD_ACTIVATION).hardOncePerTurn().drawsCards()
                .target(Targeting.exactly(3, returnable))
                .resolve(ctx -> {
                    List<CardInstance> targets = List.copyOf(ctx.targets());
                    if (targets.size() != 3 || !targets.stream().allMatch(ctx::isStillValidTarget)) return;
                    targets.forEach(t -> ctx.shuffleIntoDeckOf(t, t.owner));
                    if (targets.stream().allMatch(t -> t.zone() == ZoneType.DECK || t.zone() == ZoneType.EXTRA_DECK)) {
                        ctx.then();
                        ctx.draw(ctx.controller(), 2);
                    }
                }));

        // Yang Zing Prana
        add(r, 43577607L,
                on("activate", CARD_ACTIVATION),
                on("atk", CONTINUOUS).scalingAura((ctx, c) -> up(c) && c.controller() == ctx.controller() && yangZing(c),
                        ctx -> attributes(ctx) >= 2 ? 500 : 0, ctx -> 0),
                rule("shield", RestrictionKind.SENT_INSTEAD_OF_DESTRUCTION_GROUP,
                        (ctx, c) -> up(c) && c.controller() == ctx.controller() && yangZing(c) && attributes(ctx) >= 3),
                rule("no_set", RestrictionKind.OPPONENT_CANNOT_SET_MONSTERS, (ctx, c) -> attributes(ctx) >= 4),
                rule("stand", RestrictionKind.FORCED_ATTACK,
                        (ctx, c) -> up(c) && c.controller() == ctx.opponent() && attributes(ctx) >= 4),
                on("prana_wipe", IGNITION)
                        .threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .destroysSpellTraps(ctx -> true)
                        .condition(ctx -> onFieldUp(ctx.source()) && attributes(ctx) >= 5 && !others(ctx).isEmpty())
                        .cost(sendSelf())
                        .resolve(ctx -> ctx.destroyAll(others(ctx))));

        // Yang Zing Creation
        add(r, 30398342L,
                on("activate", CARD_ACTIVATION),
                on("creation", TRIGGER).optional().oncePerTurn().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.CardDestroyed d) || !onFieldUp(ctx.source())) return false;
                            CardInstance c = ctx.state().card(d.uid());
                            return c != null && c.data.isMonster() && ctx.zoneWhenItLeftTheField(c) == ZoneType.MONSTER_ZONE
                                    && ctx.controllerWhenItLeftTheField(c) == ctx.controller() && room(ctx) && !deckYangZing(ctx, 0).isEmpty();
                        })
                        .resolve(ctx -> {
                            List<CardInstance> found = deckYangZing(ctx, 0);
                            if (!onFieldUp(ctx.source()) || !room(ctx) || found.isEmpty()) return;
                            CardInstance m = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
                            ctx.shuffleDeck(ctx.controller());
                        }),
                rule("lock", RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING,
                        (ctx, c) -> c.zone() == ZoneType.EXTRA_DECK && c.data.monster().frame() != com.ygocraft.engine.card.MonsterFrame.SYNCHRO));

        // Yang Zing Unleashed
        Predicate<List<CardInstance>> withZing = s -> s.stream().anyMatch(c -> up(c) && yangZing(c));
        add(r, 77783947L,
                on("activate", CARD_ACTIVATION),
                rule("frenzy", RestrictionKind.MUST_ATTACK, (ctx, c) -> up(c) && c.controller() == ctx.opponent()),
                on("zing_unleash", QUICK).specialSummons()
                        .condition(ctx -> onFieldUp(ctx.source()) && mainOrBattle(ctx) && !synchros(ctx, withZing).isEmpty()
                                && ctx.state().chain().links().stream().noneMatch(l -> l.source() == ctx.source()))
                        .cost(sendSelf())
                        .resolve(ctx -> synchroNow(ctx, withZing)));
    }

    private static int attributes(EffectContext ctx) {
        return (int) grave(ctx).stream().filter(c -> c.data.isMonster() && yangZing(c)).map(ctx::attribute).distinct().count();
    }

    private static List<CardInstance> others(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c != ctx.source()).toList();
    }

    private static void others(CardScriptRegistry r) {
        // Pilgrim Reaper
        add(r, 45742626L,
                on("atk", CONTINUOUS).scalingAura(Filters.self(), ctx -> 200 * darkMonsters(ctx), ctx -> 200 * darkMonsters(ctx)),
                on("reaper_mill", IGNITION).hardOncePerTurn()
                        .condition(ctx -> up(ctx.source()) && (!ctx.state().player(0).deck().isEmpty() || !ctx.state().player(1).deck().isEmpty()))
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            ctx.sendTopOfDeckToGraveyard(ctx.controller(), 5);
                            ctx.sendTopOfDeckToGraveyard(ctx.opponent(), 5);
                        }));

        // Unbreakable Spirit
        add(r, 88494120L, on("spirit", CARD_ACTIVATION).allowedInDamageStep()
                .condition(ctx -> ctx.damageNotYetCalculated()
                        && ctx.state().player(ctx.controller()).monsters().stream().filter(CardInstance::isFaceUp).count() == 1
                        && lowestOpponentAtk(ctx) > 0)
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    int atk = lowestOpponentAtk(ctx);
                    if (ctx.isStillValidTarget(t) && up(t) && atk > 0) ctx.modifyStatsUntil(t, atk, 0, EffectContext.Until.END_OF_TURN);
                }));

        // Inspiration
        add(r, 25005816L, on("inspiration", CARD_ACTIVATION).allowedInDamageStep()
                .condition(EffectContext::damageNotYetCalculated)
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && up(t)) ctx.modifyStatsUntil(t, 700, 0, EffectContext.Until.END_OF_TURN);
                }));

        // Pop-Up
        add(r, 15248873L, on("popup", CARD_ACTIVATION).hardOncePerTurn()
                .condition(ctx -> ctx.state().player(ctx.controller()).fieldZone() == null
                        && ctx.state().player(ctx.opponent()).fieldZone() != null && !fieldSpells(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = fieldSpells(ctx);
                    if (found.isEmpty()) return;
                    ctx.activateFieldSpell(ctx.select("ygocraft.select.activate_field", found, 1, 1).getFirst());
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Cloudcastle
        add(r, 9348522L,
                on("recall", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.SYNCHRO
                                && room(ctx))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && ctx.level(c) == 9 && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && room(ctx)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }),
                rule("fog", RestrictionKind.CANNOT_ATTACK, (ctx, c) -> ctx.levelAtMost(c, 8) && ctx.normalOrSpecialSummonedThisTurn(c)));
    }

    private static List<CardInstance> fieldSpells(EffectContext ctx) {
        return deck(ctx).stream().filter(c -> c.data.isSpell() && c.data.spellType() == com.ygocraft.engine.card.SpellType.FIELD).toList();
    }

    private static int darkMonsters(EffectContext ctx) {
        return (int) java.util.stream.IntStream.range(0, 2).mapToObj(p -> ctx.state().player(p).graveyard()).flatMap(List::stream)
                .filter(c -> c.data.isMonster() && ctx.hasAttribute(c, Attribute.DARK)).count();
    }

    private static int lowestOpponentAtk(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).monsters().stream().filter(CardInstance::isFaceUp).mapToInt(ctx::effectiveAtk)
                .min().orElse(0);
    }
}
