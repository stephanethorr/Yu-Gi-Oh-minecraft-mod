package com.ygocraft.cards.crms;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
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
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Crimson Crisis, lot B. */
final class CrmsScriptsB {
    private CrmsScriptsB() {}

    private static final CardData KURIBOH_TOKEN = CardData.monster(40703223L, "Kuriboh Token", new MonsterData(MonsterFrame.NORMAL,
            Set.of(), Attribute.DARK, MonsterRace.FIEND, 1, 300, 200), "");
    private static final String IDO_TURN = "ido_turn", WEDGE = "shown_wedge", SPELL = "shown_spell", WEDGE_FOE = "wedge_foe";

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder self(String key, RestrictionKind kind) {
        return on(key, CONTINUOUS).restriction(kind, Filters.self());
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean up(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    private static boolean blackwing(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Blackwing"); }

    private static List<CardInstance> deck(EffectContext ctx, java.util.function.Predicate<CardInstance> f) {
        return me(ctx).deck().stream().filter(f).toList();
    }

    private static void search(EffectContext ctx, java.util.function.Predicate<CardInstance> f) {
        List<CardInstance> found = deck(ctx, f);
        if (!found.isEmpty()) ctx.returnToHand(ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst());
        ctx.shuffleDeck(ctx.controller());
    }

    private static boolean diedInBattle(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                && ctx.source().zone() == ZoneType.GRAVEYARD;
    }

    /** « If you control a "Blackwing" monster other than X, you can Special Summon this card (from your hand) ». */
    private static EffectDefinition.Builder otherBlackwing(String name) {
        return on("procedure", CONTINUOUS).handSpecialSummon((ctx, mats) -> mats.isEmpty()
                && me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && blackwing(c) && !Filters.hasName(c, name)));
    }

    static void register(CardScriptRegistry r) {
        // Ido the Supreme Magical Force
        add(r, 35984222L,
                self("no_summon", RestrictionKind.CONTROLLER_CANNOT_SUMMON),
                self("unique", RestrictionKind.UNIQUE_FACE_UP),
                on("marked", CONTINUOUS).onEvent(EventListener.alsoJustSentToGraveyard((ctx, e) -> {
                    CardInstance ido = ctx.source();
                    if (e instanceof DuelEvent.CardDestroyed d && !d.byBattle() && d.uid() == ido.uid && ido.zone() == ZoneType.GRAVEYARD)
                        ctx.setCardCounter(ido, IDO_TURN, ctx.state().turnNumber() + 1);
                })),
                on("revive", TRIGGER).specialSummons().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY
                                && ctx.source().zone() == ZoneType.GRAVEYARD
                                && ctx.cardCounter(ctx.source(), IDO_TURN) == ctx.state().turnNumber())
                        .resolve(ctx -> {
                            CardInstance ido = ctx.source();
                            if (ido.zone() != ZoneType.GRAVEYARD || !ctx.specialSummon(ido, ido.owner, BattlePosition.FACE_UP_ATTACK)) return;
                            CardInstance now = ctx.state().card(ido.uid);
                            ctx.destroyAll(ctx.state().player(now.controller()).monsters().stream().filter(c -> c.uid != now.uid).toList());
                        }));

        // Makiu, the Magical Mist
        CardFilter thunder = (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && c.controller() == ctx.controller()
                && (Filters.hasName(c, "Summoned Skull") || ctx.race(c) == MonsterRace.THUNDER);
        add(r, 27827272L, on("activate", CARD_ACTIVATION).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .cost(Cost.of(ctx -> ctx.state().phase() != Phase.MAIN2, EffectContext::noBattlePhaseThisTurn))
                .target(Targeting.exactly(1, thunder))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                    int atk = ctx.effectiveAtk(t);
                    ctx.destroyAll(ctx.state().player(ctx.opponent()).monsters().stream().filter(c -> ctx.effectiveDef(c) <= atk).toList());
                }));

        // Arcane Barrier
        add(r, 17896384L,
                on("activate", CARD_ACTIVATION),
                on("charge", CONTINUOUS).onEvent(EventListener.batch((ctx, events) -> {
                    boolean caster = events.stream().anyMatch(e -> {
                        if (!(e instanceof DuelEvent.CardDestroyed d)) return false;
                        CardInstance c = ctx.state().card(d.uid());
                        boolean fromMonsterZone = events.stream().anyMatch(m -> m instanceof DuelEvent.CardMoved v && v.uid() == d.uid()
                                && v.from() == ZoneType.MONSTER_ZONE);
                        return c != null && fromMonsterZone && c.data.isMonster() && c.data.monster().race() == MonsterRace.SPELLCASTER
                                && ctx.wasFaceUpWhenItLeftTheField(c);
                    });
                    int n = ctx.cardCounter(ctx.source(), SPELL);
                    if (caster && n < 4) ctx.setCardCounter(ctx.source(), SPELL, n + 1);
                })),
                on("barrier", IGNITION).drawsCards()
                        .condition(ctx -> up(ctx.source()) && ctx.cardCounter(ctx.source(), SPELL) > 0
                                && me(ctx).deck().size() >= ctx.cardCounter(ctx.source(), SPELL))
                        .cost(Cost.choose("ygocraft.select.send_cost", ctx -> me(ctx).monsters().stream()
                                .filter(c -> c.isFaceUp() && ctx.race(c) == MonsterRace.SPELLCASTER).toList(), 1, (ctx, chosen) -> {
                            ctx.setCostValue(ctx.cardCounter(ctx.source(), SPELL));
                            ctx.sendToGraveyard(chosen.getFirst());
                            ctx.sendToGraveyard(ctx.source());
                        }))
                        .resolve(ctx -> ctx.draw(ctx.controller(), ctx.costValue())));

        // Arcane Apprentice
        java.util.function.Predicate<CardInstance> mode = c -> Filters.hasName(c, "Assault Mode Activate");
        add(r, 40048324L, on("search", TRIGGER).optional()
                .when((ctx, e) -> {
                    if (!(e instanceof DuelEvent.Summoned s) || s.type() != SummonType.SYNCHRO || ctx.source().zone() != ZoneType.GRAVEYARD) return false;
                    CardInstance m = ctx.state().card(s.uid());
                    return m != null && ctx.synchroMaterialsInGraveyard(m).contains(ctx.source());
                })
                .condition(ctx -> !deck(ctx, mode).isEmpty())
                .resolve(ctx -> search(ctx, mode)));

        // Night Wing Sorceress
        add(r, 49826746L, on("haste", CONTINUOUS).restriction(RestrictionKind.ACTIVATES_THE_TURN_SET,
                (ctx, c) -> c.controller() == ctx.controller() && Filters.hasName(c, "Assault Mode Activate")));

        // Violet Witch
        java.util.function.Predicate<CardInstance> plant = c -> c.data.isMonster() && c.data.monster().race() == MonsterRace.PLANT
                && c.data.monster().def() <= 1500;
        add(r, 62379337L, on("search", TRIGGER).allowedInDamageStep().when(CrmsScriptsB::diedInBattle)
                .condition(ctx -> !deck(ctx, plant).isEmpty())
                .resolve(ctx -> search(ctx, plant)));

        // Blackwing - Gale the Whirlwind
        CardFilter foeUp = Filters.faceUpMonster().and(Filters.controlledByOpponent());
        add(r, 2009101L, otherBlackwing("Blackwing - Gale the Whirlwind"),
                on("halve", IGNITION).oncePerTurn().condition(ctx -> up(ctx.source())).target(Targeting.exactly(1, foeUp))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp())
                                ctx.modifyStats(t, -(ctx.effectiveAtk(t) / 2), -(ctx.effectiveDef(t) / 2));
                        }));

        // Blackwing - Bora the Spear
        add(r, 49003716L, otherBlackwing("Blackwing - Bora the Spear"), self("pierce", RestrictionKind.PIERCING));

        // Blackwing - Sirocco the Dawn
        CardFilter ownWing = (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && c.controller() == ctx.controller() && blackwing(c);
        add(r, 75498415L,
                on("swift", CONTINUOUS).restriction(RestrictionKind.MAY_SUMMON_OR_SET_WITHOUT_TRIBUTES_IF,
                        (ctx, c) -> !ctx.state().player(ctx.opponent()).monsters().isEmpty() && me(ctx).monsters().isEmpty()),
                on("gather", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && ctx.state().phase() == Phase.MAIN1)
                        .target(Targeting.exactly(1, ownWing))
                        .cost(Cost.of(ctx -> true, ctx -> {
                            int uid = ctx.target(0).uid, player = ctx.controller();
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK, (c2, c) -> c.controller() == player && c.uid != uid);
                        }))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                            int sum = ctx.state().monstersOnField().stream().filter(c -> c != t && c.isFaceUp() && blackwing(c))
                                    .mapToInt(ctx::effectiveAtk).sum();
                            ctx.modifyStatsUntil(t, sum, 0, EffectContext.Until.END_OF_TURN);
                        }));

        // Blackwing Armor Master
        add(r, 69031175L,
                self("sturdy", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE),
                self("unhurt", RestrictionKind.NO_BATTLE_DAMAGE_IN_ITS_BATTLES),
                on("wedge_track", CONTINUOUS).onEvent(EventListener.evenIfNegated((ctx, e) -> {
                    if (e instanceof DuelEvent.AttackDeclared a)
                        ctx.setCardCounter(ctx.source(), WEDGE_FOE, a.attackerUid() == ctx.source().uid ? Math.max(a.targetUid(), 0) : 0);
                })),
                on("wedge", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.END && wedgeFoe(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance foe = wedgeFoe(ctx);
                            if (foe != null) ctx.setCardCounter(foe, WEDGE, 1);
                        }),
                on("armor_break", IGNITION).condition(ctx -> up(ctx.source()) && !wedged(ctx).isEmpty())
                        .resolve(ctx -> wedged(ctx).forEach(m -> {
                            ctx.setCardCounter(m, WEDGE, 0);
                            ctx.setFinalAtkThisTurn(m, 0);
                            ctx.setFinalDefThisTurn(m, 0);
                        })));

        // Raptor Wing Strike
        add(r, 94681654L, on("activate", CARD_ACTIVATION)
                .cost(Cost.choose("ygocraft.select.shuffle_into_deck", ctx -> me(ctx).monsters().stream()
                                .filter(c -> blackwing(c) && !c.data.monster().frame().isExtraDeck()).toList(), 1,
                        (ctx, chosen) -> ctx.shuffleIntoDeckOf(chosen.getFirst(), chosen.getFirst().owner)))
                .resolve(ctx -> search(ctx, CrmsScriptsB::blackwing)));

        // Multiply
        add(r, 40703222L, on("activate", CARD_ACTIVATION).specialSummons()
                .cost(Cost.choose("ygocraft.select.tribute_cost", ctx -> me(ctx).monsters().stream()
                                .filter(c -> c.isFaceUp() && Filters.hasName(c, "Kuriboh")).toList(), 1,
                        (ctx, chosen) -> ctx.tribute(chosen.getFirst())))
                .resolve(ctx -> {
                    List<CardInstance> before = new ArrayList<>(me(ctx).monsters());
                    while (me(ctx).freeMonsterZone() >= 0
                            && ctx.specialSummonToken(KURIBOH_TOKEN, ctx.controller(), BattlePosition.FACE_UP_DEFENSE)) { }
                    me(ctx).monsters().stream().filter(t -> !before.contains(t)).forEach(t -> ctx.forbidTribute(t, true));
                }));

        // Tethys, Goddess of Light
        add(r, 87148330L, on("insight", TRIGGER).optional().canMissTiming().drawsCards()
                .when((ctx, e) -> e instanceof DuelEvent.CardDrawn d && d.player() == ctx.controller() && up(ctx.source())
                        && ctx.state().damageTiming() == null && fairy(ctx.state().card(d.uid())))
                .condition(ctx -> up(ctx.source()) && !me(ctx).deck().isEmpty())
                .cost(Cost.choose("ygocraft.select.reveal_cost", ctx -> me(ctx).hand().stream()
                                .filter(c -> fairy(c) && drawnNow(ctx, c)).toList(), 1,
                        (ctx, chosen) -> ctx.reveal(chosen.getFirst())))
                .resolve(ctx -> { if (up(ctx.source())) ctx.draw(ctx.controller(), 1); }));
    }

    private static boolean fairy(CardInstance c) {
        return c != null && c.data.isMonster() && c.data.monster().race() == MonsterRace.FAIRY;
    }

    private static boolean drawnNow(EffectContext ctx, CardInstance c) {
        return ctx.triggerEvents().stream().anyMatch(e -> e instanceof DuelEvent.CardDrawn d && d.uid() == c.uid);
    }

    private static CardInstance wedgeFoe(EffectContext ctx) {
        int uid = ctx.cardCounter(ctx.source(), WEDGE_FOE);
        CardInstance foe = uid > 0 ? ctx.state().card(uid) : null;
        return foe != null && foe.zone() == ZoneType.MONSTER_ZONE && foe.isFaceUp() && up(ctx.source())
                && ctx.cardCounter(foe, WEDGE) == 0 ? foe : null;
    }

    private static List<CardInstance> wedged(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).monsters().stream().filter(c -> ctx.cardCounter(c, WEDGE) > 0).toList();
    }
}
