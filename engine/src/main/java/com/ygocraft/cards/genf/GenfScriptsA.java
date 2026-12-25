package com.ygocraft.cards.genf;

import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.StatAura;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;

/** Generation Force, lot A : Wind-Up, Crashbug, Gobelins. */
final class GenfScriptsA {
    private GenfScriptsA() {}

    static void register(CardScriptRegistry r) {
        monsters(r);
        windUp(r);
        spellsAndTraps(r);
    }

    private static void monsters(CardScriptRegistry r) {
        // Goblindbergh — Invoqué Normalement : Invoquez 1 monstre de Niveau 4 ou moins de la main, puis passez en Défense.
        r.register(SimpleScript.of(25259669L, on("drop", EffectType.TRIGGER).optional().specialSummons()
                .when((ctx, e) -> normalSummoned(ctx, e))
                .condition(ctx -> room(ctx, ctx.controller()) && !inHand(ctx, (x, c) -> x.levelAtMost(c, 4)).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = inHand(ctx, (x, c) -> x.levelAtMost(c, 4));
                    if (room(ctx, ctx.controller()) && !found.isEmpty()) {
                        CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                        ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                    }
                    if (up(ctx.source()) && ctx.source().position().isAttack()) ctx.changePosition(ctx.source(), BattlePosition.FACE_UP_DEFENSE);
                }).build()));

        crashbug(r, 87526784L, "Crashbug Z", "Crashbug Y");   // X
        crashbug(r, 23915499L, "Crashbug X", "Crashbug Z");   // Y
        crashbug(r, 50319138L, "Crashbug Y", "Crashbug X");   // Z

        // Super Crashbug
        r.register(SimpleScript.of(86804246L,
                on("procedure", EffectType.CONTINUOUS).banishingEachProcedure(named("Crashbug X"), named("Crashbug Y"), named("Crashbug Z")).build(),
                rule("defense", RestrictionKind.PROCEDURE_IN_DEFENSE, Filters.self()),
                rule("properly", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, Filters.self()),
                rule("unique", RestrictionKind.UNIQUE_ON_FIELD, Filters.self()),
                rule("swap", RestrictionKind.SWAP_STATS, (ctx, c) -> up(c) && c.position().isAttack())));

        // Geargiano — sacrifiez cette carte : ressuscitez 1 Machine de Niveau 4, effets annulés.
        r.register(SimpleScript.of(71786742L, on("gear", EffectType.IGNITION).specialSummons()
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.tributeSelf())
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c != ctx.source()
                        && c.data.isMonster() && c.data.monster().race() == MonsterRace.MACHINE && ctx.level(c) == 4 && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t))) ctx.negateEffects(t);
                }).build()));

        // Drill Barnacle
        r.register(SimpleScript.of(24137081L,
                rule("direct", RestrictionKind.CAN_ATTACK_DIRECTLY, Filters.self()),
                on("drill", EffectType.TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.BattleDamage b && b.player() == ctx.opponent() && b.amount() > 0
                                && b.sourceUid() == ctx.source().uid && b.victimUid() < 0 && up(ctx.source()))
                        .resolve(ctx -> { if (up(ctx.source())) ctx.modifyStats(ctx.source(), 1000, 0); }).build()));

        // Absolute Crusader — un monstre de Niveau 5 ou plus est Invoqué Spécialement : sacrifiez cette carte, détruisez-le.
        r.register(SimpleScript.of(70832512L, on("crusade", EffectType.TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.type().isSpecial() && up(ctx.source()) && s.uid() != ctx.source().uid
                        && bigMonster(ctx, ctx.state().card(s.uid())))
                .cost(Cost.of(ctx -> up(ctx.source()) && ctx.canBeTributed(ctx.source()), ctx -> {
                    for (DuelEvent e : ctx.recentEvents())
                        if (e instanceof DuelEvent.Summoned s && s.type().isSpecial() && bigMonster(ctx, ctx.state().card(s.uid())))
                            ctx.setCardCounter(ctx.state().card(s.uid()), "crusade_" + ctx.source().uid, 1);
                    ctx.tribute(ctx.source());
                }))
                .resolve(ctx -> ctx.destroyAll(monsters(ctx).stream()
                        .filter(m -> ctx.cardCounter(m, "crusade_" + ctx.source().uid) == 1 && bigMonster(ctx, m)).toList()))
                .build()));

        // Achacha Archer
        r.register(SimpleScript.of(98865920L, on("shot", EffectType.TRIGGER).inflictsDamage((ctx, p) -> p == ctx.opponent())
                .when((ctx, e) -> normalSummoned(ctx, e) || e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                        && s.type() == SummonType.FLIP)
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 500)).build()));
    }

    /** Crashbug : Invoqué Normalement, si vous contrôlez {@code needed} : Invoquez {@code called} depuis le Deck. */
    private static void crashbug(CardScriptRegistry r, long id, String called, String needed) {
        r.register(SimpleScript.of(id, on("swarm", EffectType.TRIGGER).optional().specialSummons()
                .when((ctx, e) -> normalSummoned(ctx, e))
                .condition(ctx -> controls(ctx, needed) && room(ctx, ctx.controller()) && !inDeck(ctx, named(called)).isEmpty())
                .resolve(ctx -> { if (controls(ctx, needed)) summonFromDeck(ctx, named(called), null); }).build()));
    }

    // ------------------------------------------------------------------ Wind-Up

    private static void windUp(CardScriptRegistry r) {
        // Wind-Up Soldier : Niveau +1, ATK +400
        boost(r, 12299841L, 1, 400);
        // Wind-Up Dog : Niveau +2, ATK +600
        boost(r, 12076263L, 2, 600);

        // Wind-Up Magician
        r.register(SimpleScript.of(59297550L, on("call", EffectType.TRIGGER).optional().specialSummons()
                .when((ctx, e) -> up(ctx.source()) && windUpMonsterEffect(ctx, e)
                        && !Filters.hasName(ctx.state().card(((DuelEvent.ChainLinkAdded) e).uid()), "Wind-Up Magician"))
                .condition(ctx -> room(ctx, ctx.controller()) && !inDeck(ctx, lowWindUp()).isEmpty())
                .cost(onceWhileFaceUp())
                .resolve(ctx -> summonFromDeck(ctx, lowWindUp(), BattlePosition.FACE_UP_DEFENSE)).build()));

        // Wind-Up Juggler — après le calcul : détruisez le monstre adverse combattu (même si le Jongleur est détruit).
        r.register(SimpleScript.of(85682655L,
                on("track", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.AttackDeclared a)) return;
                    int foe = a.attackerUid() == ctx.source().uid ? a.targetUid() : a.targetUid() == ctx.source().uid ? a.attackerUid() : 0;
                    ctx.setCardCounter(ctx.source(), "juggle", Math.max(foe, 0));
                }).build(),
                on("juggle", EffectType.TRIGGER).optional().allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p
                                && p.timing() == com.ygocraft.engine.phase.DamageStepTiming.AFTER_CALCULATION && juggled(ctx) != null)
                        .cost(onceWhileFaceUp())
                        .resolve(ctx -> { CardInstance foe = juggled(ctx); if (foe != null) ctx.destroy(foe); }).build()));

        // Wind-Up Snail — renvoyez en main 1 carte Posée.
        r.register(SimpleScript.of(58475908L, on("slide", EffectType.IGNITION)
                .condition(ctx -> up(ctx.source()))
                .cost(onceWhileFaceUp())
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && !c.isFaceUp()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0)) && !ctx.target(0).isFaceUp()) ctx.returnToHand(ctx.target(0)); }).build()));

        // Wind-Up Zenmaister
        r.register(SimpleScript.of(68597372L,
                on("charge", EffectType.CONTINUOUS).scalingAura(Filters.self(), ctx -> 300 * ctx.overlayCount(ctx.source()), ctx -> 0).build(),
                on("rewind", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.detach(1))
                        .target(Targeting.exactly(1, (ctx, c) -> mineUp(ctx, c) && !c.isToken()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                            ctx.changePosition(t, BattlePosition.FACE_DOWN_DEFENSE);
                            if (t.zone() != ZoneType.MONSTER_ZONE || t.isFaceUp()) return;
                            int uid = t.uid, incarnation = t.incarnation();
                            ctx.atEndPhase(x -> {
                                CardInstance c = x.state().card(uid);
                                if (c != null && c.incarnation() == incarnation && c.zone() == ZoneType.MONSTER_ZONE && !c.position().isAttack())
                                    x.changePosition(c, BattlePosition.FACE_UP_ATTACK);
                            });
                        }).build()));
    }

    /** « Augmentez le Niveau et l'ATK de cette carte jusqu'à la End Phase ; une fois tant qu'elle est face recto. » */
    private static void boost(CardScriptRegistry r, long id, int levels, int atk) {
        r.register(SimpleScript.of(id, on("wind", EffectType.IGNITION)
                .condition(ctx -> up(ctx.source()))
                .cost(onceWhileFaceUp())
                .resolve(ctx -> {
                    if (!up(ctx.source())) return;
                    ctx.changeLevelThisTurn(ctx.source(), levels);
                    ctx.modifyStatsUntil(ctx.source(), atk, 0, EffectContext.Until.END_OF_TURN);
                }).build()));
    }

    // ------------------------------------------------------------------ Magies et Piège

    private static void spellsAndTraps(CardScriptRegistry r) {
        // Crashbug Road — chaque joueur peut Invoquer de sa main 1 monstre du Niveau d'un de ses monstres de Niveau 4 ou moins.
        r.register(SimpleScript.of(69042950L, on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .condition(ctx -> !roadChoices(ctx, 0).isEmpty() || !roadChoices(ctx, 1).isEmpty())
                .resolve(ctx -> {
                    int first = ctx.state().turnPlayer();
                    List<Object[]> chosen = new ArrayList<>();
                    for (int p : new int[]{first, 1 - first}) {            // toutes les questions d'abord
                        List<CardInstance> options = roadChoices(ctx, p);
                        if (options.isEmpty()) continue;
                        for (CardInstance c : ctx.select(p, "ygocraft.select.special_summon", options, 0, 1))
                            chosen.add(new Object[]{c, p, ctx.choosePosition(p, c)});
                    }
                    for (Object[] o : chosen) ctx.specialSummon((CardInstance) o[0], (int) o[1], (BattlePosition) o[2]);
                }).build()));

        // Legendary Wind-Up Key
        r.register(SimpleScript.of(69320362L, on("activate", EffectType.CARD_ACTIVATION)
                .condition(ctx -> !myWindUps(ctx).isEmpty())
                .resolve(ctx -> myWindUps(ctx).forEach(c -> ctx.changePosition(c, BattlePosition.FACE_DOWN_DEFENSE))).build()));

        // Wind-Up Factory
        r.register(SimpleScript.of(95714077L,
                on("activate", EffectType.CARD_ACTIVATION).build(),
                on("assembly", EffectType.TRIGGER).optional().oncePerTurn()
                        .when((ctx, e) -> ctx.source().isFaceUp() && ctx.source().zone().isOnField() && windUpMonsterEffect(ctx, e))
                        .condition(ctx -> !inDeck(ctx, lowWindUp()).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = inDeck(ctx, lowWindUp());
                            if (!ctx.source().isFaceUp() || !ctx.source().zone().isOnField() || found.isEmpty()) return;
                            ctx.returnToHand(ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }).build()));

        // Peeking Goblin — l'adversaire montre ses 3 premières cartes : 1 au fond, les 2 autres dessus dans l'ordre voulu.
        r.register(SimpleScript.of(52263685L, on("activate", EffectType.CARD_ACTIVATION)
                .condition(ctx -> ctx.state().player(ctx.opponent()).deck().size() >= 3)
                .resolve(ctx -> {
                    List<CardInstance> deck = ctx.state().player(ctx.opponent()).deck();
                    if (deck.size() < 3) return;
                    List<CardInstance> top = new ArrayList<>(deck.subList(0, 3));
                    CardInstance bottom = ctx.selectRevealed("ygocraft.select.peek_bottom", top, 1, 1).getFirst();
                    top.remove(bottom);
                    CardInstance first = ctx.selectRevealed("ygocraft.select.peek_top", top, 1, 1).getFirst();
                    top.remove(first);
                    top.addFirst(first);
                    ctx.reorderDeckTop(ctx.opponent(), top);
                    ctx.sendToDeckBottom(bottom);
                }).build()));

        // Overwind
        r.register(SimpleScript.of(24920410L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().allowedInDamageStep()
                .target(Targeting.exactly(1, (ctx, c) -> mineUp(ctx, c) && windUp(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                    ctx.modifyStats(t, ctx.effectiveAtk(t), ctx.effectiveDef(t));
                    ctx.returnToHandAtEndOfTurn(t);
                }).build()));

        // Oni-Gami Combo — détachez tous les Matériels d'un de vos Xyz : il peut attaquer deux fois ce tour.
        r.register(SimpleScript.of(90470931L, on("activate", EffectType.CARD_ACTIVATION)
                .target(Targeting.exactly(1, (ctx, c) -> mineUp(ctx, c) && c.data.monster().isXyz() && ctx.overlayCount(c) > 0))
                .cost(Cost.of(ctx -> true, ctx -> ctx.detachMaterials(ctx.target(0), ctx.overlayCount(ctx.target(0)))))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.allowAttacks(t, 2);
                }).build()));

        // Attention! — détruisez les monstres face recto d'un Niveau différent de la cible (les Xyz n'ont pas de Niveau).
        r.register(SimpleScript.of(85352446L, on("activate", EffectType.CARD_ACTIVATION).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent() && c.data.monster().hasLevel()
                        && ctx.levelAtMost(c, 5)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                    int level = ctx.level(t);
                    ctx.destroyAll(monsters(ctx).stream().filter(m -> up(m) && !m.data.monster().isXyz() && ctx.level(m) != level).toList());
                }).build()));
    }

    // ------------------------------------------------------------------ aides

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition rule(String key, RestrictionKind kind, CardFilter f) {
        return on(key, EffectType.CONTINUOUS).restriction(kind, f).build();
    }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean mineUp(EffectContext ctx, CardInstance c) { return up(c) && c.controller() == ctx.controller(); }

    private static boolean windUp(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Wind-Up"); }

    private static CardFilter lowWindUp() { return (ctx, c) -> windUp(c) && c.data.monster().levelAtMost(4); }

    private static CardFilter named(String name) { return (ctx, c) -> Filters.hasName(c, name); }

    private static boolean normalSummoned(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE);
    }

    private static boolean room(EffectContext ctx, int p) { return ctx.state().player(p).roomForMonster(-1); }

    private static boolean controls(EffectContext ctx, String name) {
        return ctx.state().player(ctx.controller()).monsters().stream().anyMatch(c -> up(c) && Filters.hasName(c, name));
    }

    private static List<CardInstance> monsters(EffectContext ctx) {
        return ctx.state().monstersOnField();
    }

    private static List<CardInstance> myWindUps(EffectContext ctx) {
        return monsters(ctx).stream().filter(c -> mineUp(ctx, c) && windUp(c)).toList();
    }

    private static List<CardInstance> inHand(EffectContext ctx, CardFilter f) {
        return ctx.state().player(ctx.controller()).hand().stream()
                .filter(c -> c.data.isMonster() && f.test(ctx, c) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> inDeck(EffectContext ctx, CardFilter f) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> f.test(ctx, c)).toList();
    }

    private static void summonFromDeck(EffectContext ctx, CardFilter f, BattlePosition position) {
        List<CardInstance> found = inDeck(ctx, f).stream().filter(ctx::canBeSpecialSummoned).toList();
        if (!room(ctx, ctx.controller()) || found.isEmpty()) return;
        CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
        ctx.specialSummon(c, ctx.controller(), position != null ? position : ctx.choosePosition(c));
        ctx.shuffleDeck(ctx.controller());
    }

    /** « This effect can only be used once while this card is face-up on the field. » */
    private static Cost onceWhileFaceUp() {
        return Cost.of(ctx -> !ctx.usedWhileFaceUp("once"), ctx -> ctx.markUsedWhileFaceUp("once"));
    }

    private static boolean windUpMonsterEffect(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.ChainLinkAdded a)) return false;
        CardInstance c = ctx.state().card(a.uid());
        return c != null && windUp(c);
    }

    private static boolean bigMonster(EffectContext ctx, CardInstance c) {
        return c != null && up(c) && !c.data.monster().isXyz() && ctx.level(c) >= 5;
    }

    private static CardInstance juggled(EffectContext ctx) {
        int uid = Math.max(ctx.cardCounter(ctx.source(), "juggle"), ctx.previousCardCounter(ctx.source(), "juggle"));
        CardInstance foe = uid > 0 ? ctx.state().card(uid) : null;
        return foe != null && foe.zone() == ZoneType.MONSTER_ZONE && foe.controller() == ctx.opponent() ? foe : null;
    }

    private static List<CardInstance> roadChoices(EffectContext ctx, int p) {
        var me = ctx.state().player(p);
        if (!me.roomForMonster(-1)) return List.of();
        var levels = me.monsters().stream().filter(c -> up(c) && !c.data.monster().isXyz() && ctx.level(c) <= 4)
                .map(ctx::level).collect(java.util.stream.Collectors.toSet());
        return me.hand().stream().filter(c -> c.data.isMonster() && !c.data.monster().isXyz() && levels.contains(ctx.level(c))
                && ctx.canBeSpecialSummoned(c)).toList();
    }
}
