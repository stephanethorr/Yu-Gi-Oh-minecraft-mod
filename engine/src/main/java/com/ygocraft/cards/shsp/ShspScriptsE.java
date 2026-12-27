package com.ygocraft.cards.shsp;

import com.ygocraft.cards.ltgy.LtgyScriptsA;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterAbility;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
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
import java.util.Set;

import static com.ygocraft.engine.effect.EffectType.*;

/** Shadow Specters, lot E (+ Number 47, YZ04). */
final class ShspScriptsE {
    private ShspScriptsE() {}

    static final CardData RACCOON_TOKEN = CardData.monster(39972130L, "Kagemusha Raccoon Token",
            new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.EARTH, MonsterRace.BEAST, 1, 0, 0), "");

    private static final String WHITE = "White Dragon Wyverburster", BLACK = "Black Dragon Collapserpent";

    static void register(CardScriptRegistry r) {
        monsters(r);
        xyz(r);
        others(r);
    }

    // ---- aides ----

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, com.ygocraft.engine.effect.EffectParts.CardFilter f) {
        return on(key, CONTINUOUS).restriction(kind, f);
    }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static List<CardInstance> mine(EffectContext ctx) { return ctx.state().player(ctx.controller()).monsters(); }

    private static List<CardInstance> hand(EffectContext ctx) { return ctx.state().player(ctx.controller()).hand(); }

    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }

    private static boolean beast(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Mecha Phantom Beast"); }

    private static void specialFromHand(EffectContext ctx) {
        if (ctx.source().zone() == ZoneType.HAND && room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
            ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
    }

    /** « You can only Special Summon "X" once per turn this way ». */
    private static String way(EffectContext ctx) { return "shsp_way:" + ctx.source().data.id() + ":" + ctx.state().turnNumber(); }

    private static EffectDefinition.Builder wayUsed() {
        return on("way", CONTINUOUS).onEvent((ctx, e) -> {
            if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && ctx.summonedByOwnProcedure(ctx.source()))
                ctx.markUsedOncePerDuel(way(ctx));
        });
    }

    /** Wyverburster / Collapserpent : bannir 1 monstre de l'autre Attribut ; envoyé du Terrain : cherche le jumeau. */
    private static void twin(CardScriptRegistry r, long id, Attribute banish, String other) {
        add(r, id,
                on("procedure", CONTINUOUS).banishingProcedure(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                        && c.data.isMonster() && ctx.hasAttribute(c, banish) && !ctx.usedOncePerDuel(way(ctx))),
                rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false),
                wayUsed(),
                on("search", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && m.to() == ZoneType.GRAVEYARD)
                        .condition(ctx -> !named(ctx, other).isEmpty())
                        .resolve(ctx -> {
                            var found = named(ctx, other);
                            if (found.isEmpty()) return;
                            ctx.returnToHand(ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }));
    }

    private static List<CardInstance> named(EffectContext ctx, String name) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> Filters.hasName(c, name)).toList();
    }

    // ---- monstres du Deck principal ----

    private static void monsters(CardScriptRegistry r) {
        // Mythic Tree Dragon — prend le Niveau d'un Dragon EAU (tant qu'il reste face recto).
        add(r, 50457953L, on("copy", IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()))
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && c != ctx.source()
                        && ctx.hasAttribute(c, Attribute.WATER) && ctx.race(c) == MonsterRace.DRAGON
                        && ctx.level(c) > 0 && ctx.level(c) != ctx.level(ctx.source())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp() && up(ctx.source()))
                        ctx.setCardCounter(ctx.source(), EffectContext.LEVEL_COUNTER,
                                ctx.cardCounter(ctx.source(), EffectContext.LEVEL_COUNTER) + ctx.level(t) - ctx.level(ctx.source()));
                }));

        // Mythic Water Dragon
        add(r, 92841002L,
                on("procedure", CONTINUOUS).handSpecialSummon(ctx -> !ctx.usedOncePerDuel(way(ctx))
                        && mine(ctx).stream().anyMatch(c -> c.isFaceUp() && ctx.hasAttribute(c, Attribute.EARTH))),
                wayUsed());

        // Mecha Phantom Beast Sabre Hawk — Niveau et protection communs à l'archétype.
        LtgyScriptsA.addBeast(r, 15335853L, true,
                rule("no_direct", RestrictionKind.CANNOT_ATTACK_DIRECTLY, Filters.self()),
                rule("shy", RestrictionKind.CANNOT_ATTACK, (ctx, c) -> c == ctx.source()
                        && ctx.state().player(ctx.controller()).graveyard().stream().anyMatch(g -> g.data.isMonster() && !beast(g))),
                on("strafe", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.tribute_cost",
                                ctx -> mine(ctx).stream().filter(c -> c.isToken() && ctx.canBeTributed(c)).toList(), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.banish(ctx.target(0)); }));

        // Mecha Phantom Beast Kalgriffin
        LtgyScriptsA.addBeast(r, 41329458L, false,
                on("takeoff", IGNITION).fromHand().hardOncePerTurn().specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && ctx.canBeSpecialSummoned(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.tribute_cost",
                                ctx -> mine(ctx).stream().filter(c -> c.isFaceUp() && beast(c) && ctx.canBeTributed(c)).toList(), 2,
                                (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                        .resolve(ShspScriptsE::specialFromHand),
                on("drone", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && room(ctx))
                        .cost(Cost.choose("ygocraft.select.discard_cost",
                                ctx -> hand(ctx).stream().filter(ShspScriptsE::beast).toList(), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::discard)))
                        .resolve(ctx -> {
                            if (room(ctx)) ctx.specialSummonToken(LtgyScriptsA.PHANTOM_TOKEN, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                        }));

        twin(r, 99234526L, Attribute.DARK, BLACK);
        twin(r, 61901281L, Attribute.LIGHT, WHITE);

        // Aratama — Spirit.
        r.register(new SimpleScript(16889337L, com.ygocraft.cards.lod.LodScripts.spirit(on("call", TRIGGER).optional()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                        && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE || s.type() == SummonType.FLIP)
                        || e instanceof DuelEvent.PositionChanged p && p.uid() == ctx.source().uid && p.from() != null
                        && !p.from().isFaceUp() && p.position().isFaceUp())
                .condition(ctx -> !spirits(ctx).isEmpty())
                .resolve(ctx -> {
                    var found = spirits(ctx);
                    if (found.isEmpty()) return;
                    ctx.returnToHand(ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst());
                    ctx.shuffleDeck(ctx.controller());
                }).build())));

        // Swarm of Crows
        add(r, 41039846L,
                rule("not_from_deck", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED_FROM_DECK, Filters.self()),
                on("hide", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && ctx.faceDownAllowed())
                        .resolve(ctx -> { if (up(ctx.source())) ctx.changePosition(ctx.source(), BattlePosition.FACE_DOWN_DEFENSE); }),
                on("peck", TRIGGER).makesDiscard()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.FLIP)
                        .resolve(ctx -> ctx.discardRandom(ctx.opponent(), 1)));

        // Risebell the Star Psycher — +1 Niveau tant qu'il reste face recto.
        add(r, 14812659L, on("star", QUICK).oncePerTurn()
                .condition(ctx -> up(ctx.source()))
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && ctx.level(c) > 0))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp())
                        ctx.setCardCounter(t, EffectContext.LEVEL_COUNTER, ctx.cardCounter(t, EffectContext.LEVEL_COUNTER) + 1);
                }));
    }

    private static List<CardInstance> spirits(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> c.data.isMonster() && c.data.monster().has(MonsterAbility.SPIRIT) && !Filters.hasName(c, "Aratama")).toList();
    }

    // ---- Xyz ----

    private static boolean material(EffectContext ctx, String name) {
        return ctx.source().overlayUnits().stream().anyMatch(u -> Filters.hasName(u, name));
    }

    /** Le monstre adverse de ce combat (face recto, ATK > 0), sinon null. */
    private static CardInstance stormFoe(EffectContext ctx) {
        CardInstance a = ctx.attacker(), t = ctx.attackTarget();
        CardInstance o = a == ctx.source() ? t : t == ctx.source() ? a : null;
        return up(ctx.source()) && o != null && up(o) && o.controller() == ctx.opponent() && ctx.effectiveAtk(o) > 0 ? o : null;
    }

    private static boolean dragon(EffectContext ctx, CardInstance c) { return c.data.isMonster() && ctx.race(c) == MonsterRace.DRAGON; }

    private static boolean alone(EffectContext ctx) { return up(ctx.source()) && mine(ctx).stream().allMatch(c -> c == ctx.source()); }

    /** « 1 of these effects », une seule fois par tour en tout. */
    private static Cost dragluonCost() {
        return Cost.detachAnd(1, ctx -> !ctx.usedThisTurn("dragluon"), ctx -> ctx.markUsedThisTurn("dragluon"));
    }

    private static List<CardInstance> handDragons(EffectContext ctx) {
        return hand(ctx).stream().filter(c -> dragon(ctx, c) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static void xyz(CardScriptRegistry r) {
        // Number C96: Dark Storm
        add(r, 77205367L,
                rule("solid", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, Filters.self()),
                rule("share", RestrictionKind.SHARED_BATTLE_DAMAGE, Filters.self()),
                on("storm", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared && material(ctx, "Number 96: Dark Mist") && stormFoe(ctx) != null)
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            CardInstance o = stormFoe(ctx);
                            if (o == null) return;
                            int atk = Math.max(0, ctx.originalAtk(o));
                            ctx.setFinalAtk(o, 0);
                            if (ctx.effectiveAtk(o) == 0) ctx.modifyStats(ctx.source(), atk, 0);
                        }));

        // Number 65: Djinn Buster
        add(r, 3790062L, on("bust", QUICK).allowedInDamageStep().inflictsDamage((ctx, p) -> p == ctx.opponent())
                .condition(ctx -> up(ctx.source()) && ctx.respondingTo() != null && ctx.respondingTo().controller() == ctx.opponent()
                        && ctx.respondingTo().effect().type() != CARD_ACTIVATION && ctx.respondingTo().source().data.isMonster())
                .cost(Cost.detach(2))
                .resolve(ctx -> {
                    if (ctx.respondingTo() != null && ctx.negateActivationOnly(ctx.respondingTo())) ctx.inflictDamage(ctx.opponent(), 500);
                }));

        // Number C65: King Overfiend
        add(r, 49195710L,
                on("crush", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.detach(1))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.modifyStats(t, -1000, -1000);
                        }),
                rule("silence", RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE
                        && c.controller() == ctx.opponent() && ctx.isEffectMonster(c) && material(ctx, "Number 65: Djinn Buster")));

        // Number 46: Dragluon
        add(r, 2978414L,
                on("call", IGNITION).specialSummons()
                        .condition(ctx -> alone(ctx) && room(ctx) && !handDragons(ctx).isEmpty())
                        .cost(dragluonCost())
                        .resolve(ctx -> {
                            var found = handDragons(ctx);
                            if (found.isEmpty() || !room(ctx)) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                        }),
                on("seize", IGNITION)
                        .condition(ShspScriptsE::alone)
                        .cost(dragluonCost())
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent() && dragon(ctx, c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && up(t) && dragon(ctx, t) && t.controller() == ctx.opponent()) ctx.takeControl(t, null);
                        }),
                on("roar", IGNITION)
                        .condition(ShspScriptsE::alone)
                        .cost(dragluonCost())
                        .resolve(ctx -> {
                            int foe = ctx.opponent();
                            ctx.restrictUntilEndOfTurn(RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED,
                                    (c2, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == foe && dragon(c2, c),
                                    ctx.state().turnNumber() + (ctx.state().turnPlayer() == foe ? 0 : 1));
                        }));

        // Number 64: Ronin Raccoon Sandayu
        add(r, 39972129L,
                on("double", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && room(ctx))
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            if (!room(ctx) || !ctx.specialSummonToken(RACCOON_TOKEN, ctx.controller(), BattlePosition.FACE_UP_DEFENSE)) return;
                            CardInstance token = mine(ctx).stream().filter(c -> c.isToken() && Filters.hasName(c, RACCOON_TOKEN.name()))
                                    .max(java.util.Comparator.comparingInt(c -> c.uid)).orElse(null);
                            if (token == null) return;
                            int best = java.util.stream.IntStream.range(0, 2)
                                    .mapToObj(p -> ctx.state().player(p).monsters()).flatMap(List::stream)
                                    .filter(CardInstance::isFaceUp).mapToInt(ctx::effectiveAtk).max().orElse(0);
                            ctx.setFinalAtk(token, best);
                        }),
                rule("pack_battle", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, ShspScriptsE::amongBeasts),
                rule("pack_effect", RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, ShspScriptsE::amongBeasts));

        // Number 47: Nightmare Shark
        add(r, 31320433L,
                on("feed", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial())
                        .condition(ctx -> !prey(ctx).isEmpty())
                        .resolve(ctx -> {
                            var found = prey(ctx);
                            if (!up(ctx.source()) || found.isEmpty()) return;
                            ctx.attachMaterial(ctx.select("ygocraft.select.material", found, 1, 1).getFirst(), ctx.source());
                        }),
                on("dive", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && ctx.state().phase() == Phase.MAIN1 && ctx.state().turnNumber() > 1)
                        .cost(Cost.detach(1))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller()
                                && ctx.hasAttribute(c, Attribute.WATER)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t)) return;
                            int me = ctx.controller(), uid = t.uid, life = t.incarnation();
                            ctx.restrictThisTurn(RestrictionKind.CAN_ATTACK_DIRECTLY, (c2, c) -> c.uid == uid && c.incarnation() == life);
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK, (c2, c) -> c.zone() == ZoneType.MONSTER_ZONE
                                    && c.controller() == me && !(c.uid == uid && c.incarnation() == life));
                        }));

        // Mira the Star-Bearer
        add(r, 60181553L,
                rule("shell", RestrictionKind.MAY_DETACH_INSTEAD, (ctx, c) -> c == ctx.source()),
                rule("shield", RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, (ctx, c) -> up(c) && c.controller() == ctx.controller()
                        && ctx.levelAtMost(c, 4)));
    }

    private static boolean amongBeasts(EffectContext ctx, CardInstance c) {
        return c == ctx.source() && mine(ctx).stream().anyMatch(m -> m != c && m.isFaceUp() && ctx.race(m) == MonsterRace.BEAST);
    }

    /** Monstres EAU de Niveau 3 de la main ou face recto sur votre Terrain (pas les Jetons). */
    private static List<CardInstance> prey(EffectContext ctx) {
        return java.util.stream.Stream.concat(hand(ctx).stream(), mine(ctx).stream().filter(c -> c.isFaceUp() && !c.isToken()))
                .filter(c -> c != ctx.source() && c.data.isMonster() && ctx.level(c) == 3 && ctx.hasAttribute(c, Attribute.WATER)).toList();
    }

    // ---- Magies / Pièges ----

    private static List<CardInstance> handMonsters(EffectContext ctx) {
        return hand(ctx).stream().filter(c -> c.data.isMonster()).toList();
    }

    private static boolean emptyNumber(EffectContext ctx, CardInstance c) {
        return up(c) && c.controller() == ctx.controller() && c.data.isExtraDeck() && c.data.monster().frame() == MonsterFrame.XYZ
                && Filters.isArchetype(c, "Number") && ctx.overlayCount(c) == 0;
    }

    private static void others(CardScriptRegistry r) {
        // Numbers Overlay Boost
        add(r, 97738431L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> handMonsters(ctx).size() >= 2)
                .target(Targeting.exactly(1, ShspScriptsE::emptyNumber))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    var found = handMonsters(ctx);
                    if (!ctx.isStillValidTarget(t) || !up(t) || found.size() < 2) return;
                    List.copyOf(ctx.select("ygocraft.select.material", found, 2, 2)).forEach(c -> ctx.attachMaterial(c, t));
                }));

        // Mistake
        add(r, 59305593L,
                on("activate", CARD_ACTIVATION),
                rule("no_search", RestrictionKind.NO_SEARCH, (ctx, c) -> false));
    }
}
