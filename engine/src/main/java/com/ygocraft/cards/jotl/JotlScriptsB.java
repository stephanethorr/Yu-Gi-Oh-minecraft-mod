package com.ygocraft.cards.jotl;

import com.ygocraft.cards.redu.ReduScriptsC;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.card.TrapType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.SummonProcedure;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.summon.SummonType;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Judgment of the Light, lot B. */
final class JotlScriptsB {
    private JotlScriptsB() {}

    private static final long MIRAGE_TOKEN = 67949764L;
    private static final String WOP = "wop_added", C_IMMUNE = "c_immune", ATMO = "atmosphere", UNTRIBUTED = "untributed";

    static void register(CardScriptRegistry r) {
        traptrix(r);
        others(r);
    }

    // ------------------------------------------------------------------ « Traptrix »

    private static void traptrix(CardScriptRegistry r) {
        // Traptrix Nepenthes
        r.register(SimpleScript.of(28201945L, holeImmune(),
                on("lure", EffectType.TRIGGER).optional().hardOncePerTurn().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.ChainLinkAdded l && l.player() == ctx.controller() && up(ctx.source()) && ctx.state().damageTiming() == null
                                && ctx.isTrapCardActivation(l) && Filters.isHoleTrap(ctx.state().card(l.uid()).data))
                        .condition(ctx -> !traptrixInDeck(ctx).isEmpty())
                        .resolve(ctx -> {
                            var found = traptrixInDeck(ctx);
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.add_or_summon", found, 1, 1).getFirst();
                            boolean summon = ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(c)
                                    && ctx.chooseOption(ctx.controller(), "ygocraft.select.add_or_summon",
                                    List.of("ygocraft.option.add_to_hand", "ygocraft.option.special_summon")) == 1;
                            if (summon) ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                            else { ctx.reveal(c); ctx.returnToHand(c); }
                            ctx.shuffleDeck(ctx.controller());
                        }).build()));

        // Traptrix Myrmeleo
        r.register(SimpleScript.of(91812341L, holeImmune(),
                on("hole", EffectType.TRIGGER).optional().canMissTiming()
                        .when((ctx, e) -> summoned(ctx, e) && normalOrTribute((DuelEvent.Summoned) e))
                        .condition(ctx -> !holesInDeck(ctx).isEmpty())
                        .resolve(ctx -> {
                            var holes = holesInDeck(ctx);
                            if (holes.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.add_to_hand", holes, 1, 1).getFirst();
                            ctx.reveal(c);
                            ctx.returnToHand(c);
                            ctx.shuffleDeck(ctx.controller());
                        }).build(),
                on("dig", EffectType.TRIGGER).destroysTargets().destroysSpellTraps(ctx -> true)
                        .when((ctx, e) -> summoned(ctx, e) && ((DuelEvent.Summoned) e).type().isSpecial())
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.zone() != ZoneType.MONSTER_ZONE
                                && c.controller() == ctx.opponent()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build()));

        // Traptrix Atrax
        r.register(SimpleScript.of(55428242L, holeImmune(),
                on("hand", EffectType.CONTINUOUS).restriction(RestrictionKind.TRAPS_ACTIVATE_FROM_HAND,
                        (ctx, c) -> c.zone() == ZoneType.HAND && c.controller() == ctx.controller() && Filters.isHoleTrap(c.data)).build(),
                on("unnegatable", EffectType.CONTINUOUS).restriction(RestrictionKind.NORMAL_TRAPS_CANNOT_BE_NEGATED,
                        (ctx, c) -> c.controller() == ctx.controller() && c.data.isTrap() && c.data.trapType() == TrapType.NORMAL).build()));

        // Traptrix Trap Hole Nightmare
        r.register(SimpleScript.of(29616929L, on("activate", EffectType.CARD_ACTIVATION).destroysTargets().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> nightmareSource(ctx) != null)
                .resolve(ctx -> {
                    var link = ctx.respondingTo();
                    if (link == null) return;
                    CardInstance m = link.source();
                    int life = m.incarnation();
                    if (ctx.negateEffect(link) && m.zone() == ZoneType.MONSTER_ZONE && m.incarnation() == life) ctx.destroy(m);
                }).build()));
    }

    private static EffectDefinition holeImmune() {
        return on("immune", EffectType.CONTINUOUS).restriction(RestrictionKind.UNAFFECTED_BY_HOLE_TRAPS, Filters.self()).build();
    }

    private static List<CardInstance> holesInDeck(EffectContext ctx) {
        return deckCards(ctx, c -> Filters.isHoleTrap(c.data));
    }

    private static List<CardInstance> traptrixInDeck(EffectContext ctx) {
        return deckCards(ctx, c -> c.data.isMonster() && Filters.isArchetype(c, "Traptrix") && !Filters.hasName(c, "Traptrix Nepenthes"));
    }

    private static CardInstance nightmareSource(EffectContext ctx) {
        var link = ctx.respondingTo();
        if (link == null || link.controller() != ctx.opponent() || link.effect().type() == EffectType.CARD_ACTIVATION) return null;
        CardInstance m = link.source();
        return m.zone() == ZoneType.MONSTER_ZONE && m.isFaceUp() && ctx.wasSpecialSummoned(m) && ctx.summonedThisTurn(m) ? m : null;
    }

    // ------------------------------------------------------------------ autres

    private static void others(CardScriptRegistry r) {
        // World of Prophecy
        r.register(SimpleScript.of(29146185L,
                on("study", EffectType.TRIGGER).optional().canMissTiming().allowedInDamageStep()
                        .when((ctx, e) -> summoned(ctx, e) && bySpellbook(ctx))
                        .cost(Cost.of(ctx -> !ctx.otherSpecialSummonedThisTurn(ctx.controller(), ctx.source()),
                                ctx -> ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON, CardFilter.ANY)))
                        .target(Targeting.exactly(2, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && spellbook(c)))
                        .resolve(ctx -> {
                            var back = ctx.targets().stream().filter(c -> c != null && ctx.isStillValidTarget(c)).toList();
                            back.forEach(ctx::returnToHand);
                            var added = back.stream().filter(c -> c.zone() == ZoneType.HAND).toList();
                            added.forEach(ctx::reveal);
                            if (!added.isEmpty() && up(ctx.source())) ctx.setCardCounter(ctx.source(), WOP, 1);
                        }).build(),
                on("judgement", EffectType.TRIGGER).destroysSpellTraps(ctx -> true).optional().canMissTiming()
                        .when((ctx, e) -> e instanceof DuelEvent.ChainLinkResolved l && l.uid() == ctx.source().uid && up(ctx.source())
                                && ctx.cardCounter(ctx.source(), WOP) == 1)
                        .condition(ctx -> up(ctx.source()) && spellbookNames(ctx.state().player(ctx.controller()).hand()) >= 4
                                && !otherCards(ctx).isEmpty())
                        .cost(Cost.chooseSet("ygocraft.select.reveal_spellbooks",
                                ctx -> ctx.state().player(ctx.controller()).hand().stream().filter(JotlScriptsB::spellbook).toList(), 4,
                                ctx -> spellbookNames(ctx.state().player(ctx.controller()).hand()) >= 4,
                                (ctx, set) -> spellbookNames(set) == 4,
                                (ctx, set) -> { set.forEach(ctx::reveal); ctx.setCardCounter(ctx.source(), WOP, 0); }))
                        .resolve(ctx -> ctx.destroyAll(otherCards(ctx))).build()));

        // Noble Knight Drystan
        r.register(SimpleScript.of(53550467L,
                on("no_attack", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_ATTACKED, JotlScriptsB::guardedByDrystan).build(),
                on("no_target", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_TARGETED_BY_OPPONENT, JotlScriptsB::guardedByDrystan).build(),
                on("strike", EffectType.TRIGGER).hardOncePerTurn().destroysTargets().destroysSpellTraps(ctx -> true)
                        .threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .when((ctx, e) -> up(ctx.source()) && (e instanceof DuelEvent.Equipped q && q.monsterUid() == ctx.source().uid && nobleArms(ctx, q.equipUid())
                                || e instanceof DuelEvent.EquipMoved m && m.toUid() == ctx.source().uid && nobleArms(ctx, m.equipUid())))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.isFaceUp()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.destroy(t);
                        }).build()));

        // Madolche Chickolates
        r.register(SimpleScript.of(26570480L, ReduScriptsC.flee(),
                on("glaze", EffectType.TRIGGER).optional().canMissTiming().oncePerTurn()
                        .when((ctx, e) -> up(ctx.source()) && ctx.state().damageTiming() == null && e instanceof DuelEvent.PositionChanged p
                                && madolcheTurned(ctx, p))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && canDefend(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !canDefend(t)) return;
                            ctx.changePosition(t, BattlePosition.FACE_UP_DEFENSE);
                            if (t.position() != BattlePosition.FACE_UP_DEFENSE || Filters.isArchetype(t, "Madolche")) return;
                            ctx.forbidAttackUntilTurn(t, Integer.MAX_VALUE);
                            ctx.negateEffects(t);
                        }).build()));

        // The Atmosphere
        CardFilter mine = (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller();
        CardFilter buried = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster();
        r.register(SimpleScript.of(14466224L,
                on("only", EffectType.CONTINUOUS).restriction(RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false).build(),
                on("where", EffectType.CONTINUOUS).restriction(RestrictionKind.PROCEDURE_BANISHES_HAND_FIELD_GRAVEYARD, (ctx, c) -> false).build(),
                on("procedure", EffectType.CONTINUOUS).cannotNormalSummon().procedure(SummonProcedure.banishingEach(mine, mine, buried)).build(),
                on("swallow", EffectType.IGNITION).oncePerTurn().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .condition(ctx -> up(ctx.source()) && swallowed(ctx).isEmpty()
                                && ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0), me = ctx.source();
                            if (ctx.isStillValidTarget(t) && up(t) && up(me) && swallowed(ctx).isEmpty() && ctx.equipMonster(t, me))
                                ctx.setCardCounter(t, ATMO, 1);
                        }).build(),
                on("grow", EffectType.CONTINUOUS).scalingAura(Filters.self(),
                        ctx -> swallowed(ctx).stream().mapToInt(c -> Math.max(0, c.data.monster().atk())).sum(),
                        ctx -> swallowed(ctx).stream().mapToInt(c -> Math.max(0, c.data.monster().def())).sum()).build()));

        // Super Defense Robot Elephan — « pas de Matériel Xyz sauf pour un Xyz Machine » : texte lu par MaterialRules.
        r.register(SimpleScript.of(45496268L,
                on("call", EffectType.TRIGGER).optional().canMissTiming().specialSummons()
                        .when((ctx, e) -> summoned(ctx, e) && normalOrTribute((DuelEvent.Summoned) e))
                        .condition(ctx -> !robotsInHand(ctx).isEmpty() && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                        .resolve(ctx -> {
                            var found = robotsInHand(ctx);
                            if (found.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                        }).build(),
                on("level", EffectType.IGNITION).oncePerTurn().condition(ctx -> up(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && robot(c) && ctx.level(c) != 8))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && up(t)) ctx.setLevelThisTurn(t, 8);
                        }).build()));

        // Masked Chameleon
        CardFilter flat = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                && !c.data.monster().isLink() && c.data.monster().def() == 0 && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE);
        r.register(SimpleScript.of(53573406L,
                on("shy", EffectType.CONTINUOUS).restriction(RestrictionKind.NORMAL_SUMMON_REQUIRES,
                        (ctx, c) -> ctx.state().player(ctx.controller()).monsters().stream().noneMatch(m -> m.isFaceUp() && ctx.level(m) >= 5)).build(),
                on("revive", EffectType.TRIGGER).optional().canMissTiming().specialSummons()
                        .when((ctx, e) -> summoned(ctx, e) && normalOrTribute((DuelEvent.Summoned) e))
                        .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                        .cost(Cost.of(ctx -> !ctx.specialSummonedOutsideExtraThisTurn(ctx.controller()),
                                ctx -> ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_NON_EXTRA, CardFilter.ANY)))
                        .target(Targeting.exactly(1, flat))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0
                                    && ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_DEFENSE)) ctx.negateEffects(t);
                        }).build()));

        // Coach Captain Bearman — « pas de Matériel Xyz sauf pour un Guerrier FEU » : texte lu par MaterialRules.
        r.register(SimpleScript.of(67136033L,
                on("free", EffectType.CONTINUOUS).restriction(RestrictionKind.MAY_NORMAL_SUMMON_WITHOUT_TRIBUTES_IF, (ctx, c) -> true).build(),
                on("mark", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (summoned(ctx, e) && ((DuelEvent.Summoned) e).type() == SummonType.NORMAL && ctx.tributesOf(ctx.source()).isEmpty())
                        ctx.setCardCounter(ctx.source(), UNTRIBUTED, 1);
                }).build(),
                on("weak", EffectType.CONTINUOUS).originalStats(
                        ctx -> ctx.cardCounter(ctx.source(), UNTRIBUTED) == 1 ? 1300 : ctx.source().originalAtk(),
                        ctx -> ctx.source().originalDef()).build(),
                on("drill", EffectType.IGNITION).oncePerTurn().condition(ctx -> up(ctx.source()) && !beastRecruits(ctx).isEmpty())
                        .resolve(ctx -> beastRecruits(ctx).forEach(c -> ctx.setLevelThisTurn(c, 8))).build()));

        // Corrupted Keys
        r.register(SimpleScript.of(67949763L, on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .condition(ctx -> ctx.state().player(ctx.controller()).monsters().size() <= 2)
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && c.data.isMonster()
                        && c.data.monster().isXyz()))
                .resolve(JotlScriptsB::keys).build()));

        // Cockadoodledoo — Niveau 3 (aucun monstre) ou 4 (adversaire a un monstre, vous aucune carte).
        r.register(SimpleScript.of(42338879L,
                on("procedure", EffectType.CONTINUOUS).handSpecialSummon(ctx -> {
                    var me = ctx.state().player(ctx.controller());
                    var them = ctx.state().player(ctx.opponent());
                    return me.monsters().isEmpty() && (them.monsters().isEmpty() || me.spellTraps().isEmpty());
                }).alsoNormalSummonable().build(),
                on("crow", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (summoned(ctx, e) && ctx.summonedByOwnProcedure(ctx.source()))
                        ctx.setCardCounter(ctx.source(), EffectContext.LEVEL_COUNTER,
                                (ctx.state().player(ctx.opponent()).monsters().isEmpty() ? 3 : 4) - ctx.source().data.monster().level());
                }).build(),
                on("gone", EffectType.CONTINUOUS).restriction(RestrictionKind.BANISHED_WHEN_IT_LEAVES, Filters.self()).build()));

        // Herald of Pure Light
        r.register(SimpleScript.of(1249315L, on("call", EffectType.IGNITION).hardOncePerTurn()
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.detach(1))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster())
                        .chosenAfterCost())
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    ctx.returnToHand(t);
                    if (t.zone() != ZoneType.HAND) return;
                    ctx.reveal(t);
                    ctx.andThen(next -> {
                        var hand = List.copyOf(next.state().player(next.controller()).hand());
                        if (!hand.isEmpty())
                            next.shuffleIntoDeckOf(next.select("ygocraft.select.hand_to_deck", hand, 1, 1).getFirst(), next.controller());
                    });
                }).build()));

        // Confronting the "C"
        r.register(SimpleScript.of(15721123L,
                on("pounce", EffectType.TRIGGER).fromHand().optional().canMissTiming().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.player() == ctx.opponent() && s.type().isSpecial()
                                && ctx.state().damageTiming() == null && ctx.state().card(s.uid()) != null && ctx.arrivedFrom(ctx.state().card(s.uid())) == ZoneType.EXTRA_DECK)
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0
                                && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.HAND
                                    && ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source())))
                                ctx.setCardCounter(ctx.source(), C_IMMUNE, 1);
                        }).build(),
                on("shell", EffectType.CONTINUOUS).restriction(RestrictionKind.UNAFFECTED_BY_TARGETING_MONSTER_EFFECTS,
                        (ctx, c) -> c == ctx.source() && ctx.cardCounter(c, C_IMMUNE) == 1).build()));

        // Junk Blader
        r.register(SimpleScript.of(51855378L, on("sharpen", EffectType.IGNITION).condition(ctx -> up(ctx.source()))
                .cost(Cost.choose("ygocraft.select.banish_cost",
                        ctx -> ctx.banishableGraveyardMonsters((x, c) -> Filters.isArchetype(c, "Junk")), 1,
                        (ctx, l) -> ctx.banish(l.getFirst())))
                .resolve(ctx -> { if (up(ctx.source())) ctx.modifyStatsUntil(ctx.source(), 400, 0, EffectContext.Until.END_OF_TURN); })
                .build()));

        // Sixth Sense
        r.register(SimpleScript.of(3280747L, on("activate", EffectType.CARD_ACTIVATION).drawsCards()
                .condition(ctx -> ctx.state().player(ctx.controller()).deck().size() >= 6)
                .resolve(ctx -> {
                    var numbers = new ArrayList<>(List.of(1, 2, 3, 4, 5, 6));
                    var guessed = new ArrayList<Integer>();
                    for (int i = 0; i < 2; i++) {
                        int pick = ctx.chooseOption(ctx.controller(), "ygocraft.select.sixth_sense",
                                numbers.stream().map(n -> "ygocraft.option.number_" + n).toList());
                        guessed.add(numbers.remove(pick));
                    }
                    int die = ctx.rollDieFor(ctx.opponent());
                    if (guessed.contains(die)) ctx.draw(ctx.controller(), die);
                    else ctx.sendTopOfDeckToGraveyard(ctx.controller(), die);
                }).build()));

        // Sargasso the D.D. Battlefield
        r.register(SimpleScript.of(1127737L,
                on("activate", EffectType.CARD_ACTIVATION).build(),
                on("toll", EffectType.TRIGGER).inflictsDamage(DamageThreat.BOTH)
                        .when((ctx, e) -> up(ctx.source(), true) && xyzSummon(e))
                        .resolve(ctx -> {
                            if (!up(ctx.source(), true)) return;
                            for (DuelEvent e : ctx.triggerEvents())
                                if (xyzSummon(e)) ctx.inflictDamage(((DuelEvent.Summoned) e).player(), 500);
                        }).build(),
                on("tide", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && up(ctx.source(), true)
                            && ctx.state().player(ctx.state().turnPlayer()).monsters().stream()
                            .anyMatch(c -> c.isFaceUp() && c.data.isMonster() && c.data.monster().isXyz()))
                        ctx.inflictDamage(ctx.state().turnPlayer(), 500);
                }).build()));
    }

    private static void keys(EffectContext ctx) {
        var me = ctx.state().player(ctx.controller());
        CardInstance t = ctx.target(0);
        if (me.monsters().size() > 2) return;
        boolean linked = ctx.isStillValidTarget(t) && up(t);
        var data = CardData.monster(MIRAGE_TOKEN, "Umbral Horror Mirage Token", new MonsterData(MonsterFrame.NORMAL, Set.of(),
                Attribute.DARK, MonsterRace.FIEND, 1, linked ? Math.max(0, ctx.effectiveAtk(t)) : 0, 0), "");
        BattlePosition pos = ctx.chooseOption(ctx.controller(), "ygocraft.select.position",
                List.of("ygocraft.option.attack", "ygocraft.option.defense")) == 1 ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK;
        List<CardInstance> before = List.copyOf(me.monsters());
        for (int i = 0; i < 3; i++) if (!ctx.specialSummonToken(data, ctx.controller(), pos)) break;
        List<CardInstance> tokens = me.monsters().stream().filter(c -> !before.contains(c)).toList();
        if (tokens.isEmpty()) return;
        ctx.restrictUntilEndOfTurn(RestrictionKind.CANNOT_ATTACK_DIRECTLY, (x, c) -> tokens.contains(c), Integer.MAX_VALUE);
        tokens.forEach(ctx::forbidTributeExceptSummon);
        if (!linked) return;
        int uid = t.uid;
        ctx.watchEvents(Integer.MAX_VALUE, (x, e) -> {
            if (!(e instanceof DuelEvent.CardMoved m && m.uid() == uid && m.from().isOnField() && !m.to().isOnField())) return false;
            x.destroyAll(tokens.stream().filter(c -> c.zone() == ZoneType.MONSTER_ZONE).toList());
            return true;
        });
    }

    // ------------------------------------------------------------------ aides

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean up(CardInstance c, boolean anyZone) { return anyZone && c.zone().isOnField() && c.isFaceUp(); }

    private static boolean summoned(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid;
    }

    private static boolean normalOrTribute(DuelEvent.Summoned s) { return s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE; }

    private static boolean xyzSummon(DuelEvent e) { return e instanceof DuelEvent.Summoned s && s.type() == SummonType.XYZ; }

    private static List<CardInstance> deckCards(EffectContext ctx, java.util.function.Predicate<CardInstance> f) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(f).toList();
    }

    private static boolean spellbook(CardInstance c) { return c.data.isSpell() && Filters.isArchetype(c, "Spellbook"); }

    private static long spellbookNames(List<CardInstance> cards) {
        return cards.stream().filter(JotlScriptsB::spellbook).map(c -> c.data.name()).distinct().count();
    }

    private static boolean bySpellbook(EffectContext ctx) {
        CardInstance by = ctx.specialSummonedByEffectOf(ctx.source());
        return by != null && (by.data.isMonster() && by.data.monster().race() == MonsterRace.SPELLCASTER || spellbook(by));
    }

    private static List<CardInstance> otherCards(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c != ctx.source()).toList();
    }

    private static boolean guardedByDrystan(EffectContext ctx, CardInstance c) {
        CardInstance self = ctx.source();
        return up(self) && c != self && c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller() && ctx.effectiveAtk(c) < 1800
                && ctx.state().player(ctx.controller()).monsters().stream()
                .anyMatch(m -> m != self && m.isFaceUp() && Filters.isArchetype(m, "Noble Knight"));
    }

    private static boolean nobleArms(EffectContext ctx, int uid) {
        CardInstance c = ctx.state().card(uid);
        return c != null && c.data.isSpell() && c.data.spellType() == SpellType.EQUIP && Filters.isArchetype(c, "Noble Arms");
    }

    /** Position changée (attaque ↔ défense, face recto à l'arrivée) d'un « Madolche » que vous contrôlez. */
    private static boolean madolcheTurned(EffectContext ctx, DuelEvent.PositionChanged p) {
        CardInstance c = ctx.state().card(p.uid());
        if (c == null || !up(c) || c.controller() != ctx.controller() || !Filters.isArchetype(c, "Madolche")) return false;
        return p.from() == BattlePosition.FACE_UP_ATTACK && p.position() == BattlePosition.FACE_UP_DEFENSE
                || p.from().isDefense() && p.position() == BattlePosition.FACE_UP_ATTACK;
    }

    private static boolean canDefend(CardInstance c) {
        return c.position() != BattlePosition.FACE_UP_DEFENSE && !(c.data.isMonster() && c.data.monster().isLink());
    }

    private static List<CardInstance> swallowed(EffectContext ctx) {
        CardInstance me = ctx.source();
        var out = new ArrayList<CardInstance>();
        for (int p = 0; p < 2; p++)
            for (CardInstance c : ctx.state().player(p).spellTraps())
                if (c.equippedToUid() != null && c.equippedToUid() == me.uid && c.data.isMonster() && ctx.cardCounter(c, ATMO) == 1) out.add(c);
        return out;
    }

    private static boolean robot(CardInstance c) {
        return c.data.isMonster() && (Filters.isArchetype(c, "Super Defense Robot") || Filters.hasName(c, "Orbital 7"));
    }

    private static List<CardInstance> robotsInHand(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream().filter(c -> robot(c) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> beastRecruits(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream()
                .filter(c -> c.isFaceUp() && c.data.isMonster() && ctx.race(c) == MonsterRace.BEAST_WARRIOR && ctx.level(c) == 4).toList();
    }
}
