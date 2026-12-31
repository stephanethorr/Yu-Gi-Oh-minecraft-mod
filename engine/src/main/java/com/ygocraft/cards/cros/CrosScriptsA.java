package com.ygocraft.cards.cros;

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
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

/** Crossed Souls, lot A : les Pendules « Zefra » et leurs cartes, Abyss Stungray, Jar of Avarice. */
final class CrosScriptsA {
    private CrosScriptsA() {}

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void card(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean zefra(CardInstance c) { return Filters.isArchetype(c, "Zefra"); }

    private static boolean arch(CardInstance c, String a) { return zefra(c) || Filters.isArchetype(c, a); }

    private static boolean inPendulumZone(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.SPELL_TRAP_ZONE && ctx.state().player(c.controller()).pendulumScales().contains(c);
    }

    private static List<CardInstance> scales(EffectContext ctx) { return me(ctx).pendulumScales(); }

    private static boolean room(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    private static List<CardInstance> deck(EffectContext ctx, CardFilter f) {
        return me(ctx).deck().stream().filter(c -> f.test(ctx, c)).toList();
    }

    /** « You cannot Pendulum Summon monsters, except "X" and "Zefra" monsters. This effect cannot be negated. » */
    private static EffectDefinition.Builder lock(String archetype) {
        return on("pend_lock_unnegatable", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.CONTROLLER_CANNOT_PENDULUM_SUMMON_MATCHING, (ctx, c) -> !arch(c, archetype));
    }

    /** Invocation de la source par l'un de ces types. */
    private static boolean summoned(EffectContext ctx, DuelEvent e, SummonType... types) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && List.of(types).contains(s.type());
    }

    private static boolean sentToGrave(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD
                && ctx.source().zone() == ZoneType.GRAVEYARD;
    }

    /** Thuban / Zefraxciton : 1 autre carte à vous (Zone Monstre ou Pendule) et 1 carte adverse face recto / Posée. */
    private static EffectDefinition.Builder breaker(String key, boolean faceUp) {
        CardFilter mine = (ctx, c) -> c != ctx.source() && c.controller() == ctx.controller() && c.isFaceUp()
                && (c.zone() == ZoneType.MONSTER_ZONE || inPendulumZone(ctx, c)) && arch(c, "tellarknight");
        CardFilter theirs = (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent() && c.isFaceUp() == faceUp;
        return on(key, EffectType.TRIGGER).optional().hardOncePerTurn().destroysTargets().threatensMonsters()
                .when((ctx, e) -> summoned(ctx, e, SummonType.NORMAL, SummonType.TRIBUTE, SummonType.FLIP, SummonType.PENDULUM))
                .target(Targeting.oneEach(mine, theirs))
                .resolve(ctx -> {
                    List<CardInstance> t = new ArrayList<>();
                    for (CardInstance c : ctx.targets()) if (ctx.isStillValidTarget(c) && c.zone().isOnField()) t.add(c);
                    if (!t.isEmpty()) ctx.destroyAll(t);
                });
    }

    private static boolean zefraCardInMyZone(EffectContext ctx) { return scales(ctx).stream().anyMatch(CrosScriptsA::zefra); }

    /** Zefraniu : la destruction « while in your Monster Zone ». */
    private static boolean destroyedFromMyMonsterZone(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                && ctx.zoneWhenItLeftTheField(ctx.source()) == ZoneType.MONSTER_ZONE
                && ctx.controllerWhenItLeftTheField(ctx.source()) == ctx.controller();
    }

    /** Zefraxa : une carte « Nekroz » / « Zefra » face recto à vous, détruite en Zone Monstre ou Pendule (pas la source). */
    private static boolean lostForZefraxa(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.CardDestroyed d)) return false;
        CardInstance c = ctx.state().card(d.uid());
        if (c == null || c == ctx.source() || !arch(c, "Nekroz") || c.data.name().equals(ctx.source().data.name())) return false;
        ZoneType from = ctx.zoneWhenItLeftTheField(c);
        return (from == ZoneType.MONSTER_ZONE || from == ZoneType.SPELL_TRAP_ZONE && c.isPendulumCard())
                && ctx.wasFaceUpWhenItLeftTheField(c) && ctx.controllerWhenItLeftTheField(c) == ctx.controller();
    }

    private static boolean canZefraxa(EffectContext ctx) {
        CardInstance s = ctx.source();
        return (s.zone() == ZoneType.HAND || s.zone() == ZoneType.GRAVEYARD) && room(ctx) && ctx.canBeSpecialSummoned(s);
    }

    // ------------------------------------------------------------------ Zefrasaber : Rituel « Nekroz » à Niveaux exacts

    private static List<CardInstance> rituals(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> c.data.isMonster() && c.data.monster().frame() == MonsterFrame.RITUAL
                && Filters.isArchetype(c, "Nekroz") && c != ctx.source() && ctx.ritualAllowed(c)).toList();
    }

    private static List<CardInstance> tributePool(EffectContext ctx, CardInstance ritual) {
        List<CardInstance> pool = new ArrayList<>();
        for (CardInstance c : me(ctx).monsters()) if (c != ctx.source()) pool.add(c);
        for (CardInstance c : me(ctx).hand()) if (c != ritual && c != ctx.source()) pool.add(c);
        pool.removeIf(c -> !c.data.isMonster() || !c.data.monster().hasLevel() || !ctx.canBeTributed(c));
        pool.addAll(ctx.graveRitualTributes());
        pool.addAll(ctx.ritualGraveyardMaterials(ritual));
        return pool;
    }

    /** Un ensemble de Sacrifices de Niveaux exacts (la source, sacrifiée en coût, libère sa zone), ou {@code null}. */
    private static List<CardInstance> solve(EffectContext ctx, CardInstance ritual, List<CardInstance> pool, int from, List<CardInstance> picked) {
        int sum = picked.stream().mapToInt(ctx::level).sum();
        if (!picked.isEmpty() && sum == ctx.level(ritual)) return validTributes(ctx, ritual, picked) ? List.copyOf(picked) : null;
        if (sum > ctx.level(ritual)) return null;
        for (int i = from; i < pool.size(); i++) {
            picked.add(pool.get(i));
            List<CardInstance> found = solve(ctx, ritual, pool, i + 1, picked);
            picked.removeLast();
            if (found != null) return found;
        }
        return null;
    }

    private static boolean validTributes(EffectContext ctx, CardInstance ritual, List<CardInstance> set) {
        if (set.stream().anyMatch(t -> com.ygocraft.engine.summon.MaterialRules.ritualForbids(ritual.data, t.data, ctx.level(t)))) return false;
        boolean freesZone = ctx.source().zone() == ZoneType.MONSTER_ZONE || set.stream().anyMatch(t -> t.zone() == ZoneType.MONSTER_ZONE);
        return (freesZone || room(ctx))
                && (set.size() == 1 && ctx.ritualAlone(set.getFirst(), ritual) || set.stream().mapToInt(ctx::level).sum() == ctx.level(ritual));
    }

    private static List<CardInstance> solve(EffectContext ctx, CardInstance ritual) {
        List<CardInstance> pool = tributePool(ctx, ritual);
        for (CardInstance c : pool) if (ctx.ritualAlone(c, ritual) && validTributes(ctx, ritual, List.of(c))) return List.of(c);
        return solve(ctx, ritual, pool, 0, new ArrayList<>());
    }

    private static boolean canZefrasaber(EffectContext ctx) {
        return ctx.tributesAllowed() && rituals(ctx).stream().anyMatch(r -> solve(ctx, r) != null);
    }

    /** « You can Tribute this card from your hand or face-up from your side of the field » : une clé par zone, « 1 par tour » partagé. */
    private static EffectDefinition.Builder saber(String key, ZoneType from) {
        return on(key, EffectType.IGNITION).hardOncePerTurn().specialSummons()
                .condition(ctx -> ctx.source().zone() == from && (from == ZoneType.HAND || ctx.source().isFaceUp()) && canZefrasaber(ctx))
                .cost(Cost.tributeSelfFromHandOrField())
                .resolve(ctx -> {
                    List<CardInstance> options = rituals(ctx).stream().filter(m -> solve(ctx, m) != null).toList();
                    if (options.isEmpty() || !ctx.tributesAllowed()) return;
                    CardInstance ritual = ctx.select("ygocraft.select.ritual_monster", options, 1, 1).getFirst();
                    List<CardInstance> pool = tributePool(ctx, ritual), tributes = null;
                    for (int attempt = 0; attempt < 8 && tributes == null; attempt++) {
                        List<CardInstance> pick = ctx.select("ygocraft.select.ritual_tributes", pool, 1, pool.size());
                        if (validTributes(ctx, ritual, pick)) tributes = pick;
                    }
                    if (tributes == null) tributes = solve(ctx, ritual);
                    BattlePosition pos = ctx.choosePosition(ritual);
                    if (ctx.ritualSummon(ritual, tributes, true)) ctx.summonedInPosition(ritual, pos);
                });
    }

    // ------------------------------------------------------------------ Oracle of Zefra

    private static boolean zefraSummon(EffectContext ctx, DuelEvent e, SummonType type) {
        if (!(e instanceof DuelEvent.Summoned s) || s.player() != ctx.controller() || ctx.source().zone() != ZoneType.FIELD_ZONE
                || !ctx.source().isFaceUp()) return false;
        CardInstance m = ctx.state().card(s.uid());
        if (m == null || !m.data.isMonster()) return false;
        MonsterFrame frame = m.data.monster().frame();
        boolean kind = switch (type) {
            case RITUAL -> frame == MonsterFrame.RITUAL && s.type() == SummonType.RITUAL;
            case FUSION -> frame == MonsterFrame.FUSION;
            case SYNCHRO -> frame == MonsterFrame.SYNCHRO;
            default -> m.data.monster().isXyz();
        };
        return kind && ctx.summonMaterialData(m).stream().anyMatch(d -> d.isMonster() && zefraName(d));
    }

    private static boolean zefraName(CardData d) { return d.name().contains("Zefra"); }

    private static EffectDefinition.Builder oracle(String key, SummonType type) {
        return on(key, EffectType.TRIGGER).optional().oncePerTurn().when((ctx, e) -> zefraSummon(ctx, e, type));
    }

    // ------------------------------------------------------------------ Chosen of Zefra

    private static long zefraNamesInExtra(EffectContext ctx) {
        return me(ctx).extraDeck().stream().filter(c -> c.isFaceUp() && c.data.isMonster() && zefra(c))
                .map(c -> c.data.name()).distinct().count();
    }

    private static int faceUpInExtraDecks(EffectContext ctx) {
        int n = 0;
        for (int p = 0; p < 2; p++) n += (int) ctx.state().player(p).extraDeck().stream().filter(CardInstance::isFaceUp).count();
        return n;
    }

    private static List<CardInstance> opponentStuff(EffectContext ctx) {
        PlayerState foe = ctx.state().player(ctx.opponent());
        List<CardInstance> out = new ArrayList<>(foe.hand());
        for (CardInstance c : ctx.state().allCards())
            if (c.controller() == ctx.opponent() && c.zone().isOnField()) out.add(c);
        out.addAll(foe.graveyard());
        return out;
    }

    static void register(CardScriptRegistry r) {
        // Satellarknight Zefrathuban / Stellarknight Zefraxciton
        card(r, 96223501L, lock("tellarknight"), breaker("thuban", true));
        card(r, 22617205L, lock("tellarknight"), breaker("xciton", false));

        // Shaddoll Zefranaga : ciblage d'une carte d'une zone Pendule, avec « Zefra » dans la vôtre à l'activation ET à la résolution.
        card(r, 58016954L, lock("Shaddoll"),
                on("grave_naga", EffectType.TRIGGER).optional().hardOncePerTurn()
                        .when((ctx, e) -> summoned(ctx, e, SummonType.PENDULUM) || sentToGrave(ctx, e))
                        .condition(CrosScriptsA::zefraCardInMyZone)
                        .target(Targeting.exactly(1, (ctx, c) -> inPendulumZone(ctx, c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (zefraCardInMyZone(ctx) && ctx.isStillValidTarget(t) && inPendulumZone(ctx, t)) ctx.returnToHand(t);
                        }));

        // Shaddoll Zefracore
        CardFilter otherZefra = (ctx, c) -> inPendulumZone(ctx, c) && c.controller() == ctx.controller() && zefra(c)
                && !c.data.name().equals(ctx.source().data.name()) && ctx.canBeSpecialSummoned(c);
        card(r, 95401059L, lock("Shaddoll"),
                on("grave_core", EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> summoned(ctx, e, SummonType.PENDULUM) || sentToGrave(ctx, e))
                        .condition(CrosScriptsA::room)
                        .target(Targeting.exactly(1, otherZefra))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && room(ctx) && ctx.canBeSpecialSummoned(t))
                                ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }));

        // Zefraxi, Treasure of the Yang Zing
        CardFilter notTuner = (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && c.controller() == ctx.controller()
                && arch(c, "Yang Zing") && !ctx.isTuner(c) && !c.data.name().equals(ctx.source().data.name());
        card(r, 21495657L, lock("Yang Zing"),
                on("zefraxi", EffectType.TRIGGER).optional().hardOncePerTurn()
                        .when((ctx, e) -> summoned(ctx, e, SummonType.PENDULUM)
                                || e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && ctx.wasSummonedFromDeck(ctx.source()))
                        .target(Targeting.exactly(1, notTuner))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.zone() == ZoneType.MONSTER_ZONE && t.isFaceUp()) {
                                int uid = t.uid, life = t.incarnation();
                                ctx.restrictThisTurn(RestrictionKind.TREATED_AS_TUNER, (c2, c) -> c.uid == uid && c.incarnation() == life);
                            }
                            CardInstance me = ctx.source();
                            if (me.zone() == ZoneType.MONSTER_ZONE && me.isFaceUp()) ctx.deckBottomWhenItLeaves(me);
                        }));

        // Zefraniu, Secret of the Yang Zing
        CardFilter zingSpellTrap = (ctx, c) -> !c.data.isMonster() && arch(c, "Yang Zing");
        card(r, 58990362L, lock("Yang Zing"),
                on("zefraniu", EffectType.TRIGGER).optional().canMissTiming().hardOncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> summoned(ctx, e, SummonType.PENDULUM) || destroyedFromMyMonsterZone(ctx, e))
                        .condition(ctx -> !deck(ctx, zingSpellTrap).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> pool = deck(ctx, zingSpellTrap);
                            if (pool.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.add_to_hand", pool, 1, 1).getFirst();
                            ctx.returnToHand(c);
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Zefrasaber, Swordmaster of the Nekroz
        card(r, 84388461L, lock("Nekroz"), saber("saber#hand", ZoneType.HAND).fromHand(), saber("saber#field", ZoneType.MONSTER_ZONE));

        // Zefraxa, Flame Beast of the Nekroz : depuis la main ou le Cimetière.
        card(r, 20773176L, lock("Nekroz"),
                on("grave_zefraxa", EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep().specialSummons().fromHand()
                        .when((ctx, e) -> canZefraxa(ctx) && lostForZefraxa(ctx, e))
                        .condition(CrosScriptsA::canZefraxa)
                        .resolve(ctx -> { if (canZefraxa(ctx)) ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source())); }));

        // Ritual Beast Tamer Zeframpilica
        CardFilter beast = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                && arch(c, "Ritual Beast") && !c.data.name().equals(ctx.source().data.name()) && ctx.canBeSpecialSummoned(c);
        card(r, 57777714L, lock("Ritual Beast"),
                on("name_once", EffectType.CONTINUOUS).restriction(RestrictionKind.SPECIAL_SUMMON_ONCE_PER_TURN_BY_NAME, Filters.self()),
                on("zeframpilica", EffectType.TRIGGER).optional().canMissTiming().specialSummons()
                        .when((ctx, e) -> summoned(ctx, e, SummonType.NORMAL, SummonType.TRIBUTE, SummonType.PENDULUM))
                        .condition(CrosScriptsA::room)
                        .target(Targeting.exactly(1, beast))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && room(ctx) && ctx.canBeSpecialSummoned(t)
                                    && ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t)))
                                ctx.destroyAtEndPhaseOfTurn(ctx.state().card(t.uid), ctx.state().turnNumber());
                        }));

        // Ritual Beast Tamer Zefrawendi
        CardFilter faceUpZefra = (ctx, c) -> c.isFaceUp() && c.data.isMonster() && zefra(c) && !c.data.name().equals(ctx.source().data.name());
        card(r, 23166823L, lock("Ritual Beast"),
                on("name_once", EffectType.CONTINUOUS).restriction(RestrictionKind.SPECIAL_SUMMON_ONCE_PER_TURN_BY_NAME, Filters.self()),
                on("zefrawendi", EffectType.TRIGGER).optional().canMissTiming()
                        .when((ctx, e) -> summoned(ctx, e, SummonType.NORMAL, SummonType.TRIBUTE, SummonType.PENDULUM))
                        .condition(ctx -> me(ctx).extraDeck().stream().anyMatch(c -> faceUpZefra.test(ctx, c)))
                        .resolve(ctx -> {
                            List<CardInstance> pool = me(ctx).extraDeck().stream().filter(c -> faceUpZefra.test(ctx, c)).toList();
                            if (pool.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.add_to_hand", pool, 1, 1).getFirst();
                            ctx.returnToHand(c);
                        }));

        // Zefra Path
        card(r, 5255013L,
                on("activate", EffectType.CARD_ACTIVATION)
                        .condition(ctx -> {
                            List<CardInstance> s = scales(ctx);
                            return s.size() == 2 && s.stream().allMatch(CrosScriptsA::zefra)
                                    && Math.min(ctx.pendulumScale(s.get(0)), ctx.pendulumScale(s.get(1))) == 1
                                    && Math.max(ctx.pendulumScale(s.get(0)), ctx.pendulumScale(s.get(1))) == 7;
                        })
                        .resolve(ctx -> {
                            for (CardInstance m : List.copyOf(me(ctx).monsters()))
                                if (!(m.isFaceUp() && zefra(m))) ctx.shuffleIntoDeckOf(m, m.owner);
                        }),
                on("path_own", EffectType.CONTINUOUS).restriction(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING,
                        (ctx, c) -> c.zone() != ZoneType.HAND && c.zone() != ZoneType.EXTRA_DECK),
                on("path_foe", EffectType.CONTINUOUS).restriction(RestrictionKind.OPPONENT_SPECIAL_SUMMON_BLOCKED,
                        (ctx, c) -> c.zone() != ZoneType.HAND && c.zone() != ZoneType.EXTRA_DECK),
                on("path_ward", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_TARGETED,
                        (ctx, c) -> c == ctx.source() && !scales(ctx).isEmpty()),
                on("path_break", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.CardDestroyed d) || ctx.source().zone() != ZoneType.SPELL_TRAP_ZONE) return;
                    CardInstance c = ctx.state().card(d.uid());
                    if (c != null && c != ctx.source() && c.isPendulumCard() && ctx.zoneWhenItLeftTheField(c) == ZoneType.SPELL_TRAP_ZONE
                            && ctx.controllerWhenItLeftTheField(c) == ctx.controller()) ctx.destroy(ctx.source());
                }));

        // Oracle of Zefra
        CardFilter zefraMonster = (ctx, c) -> c.data.isMonster() && zefra(c);
        card(r, 32354768L,
                on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn()
                        .condition(ctx -> !deck(ctx, zefraMonster).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> pool = deck(ctx, zefraMonster);
                            if (pool.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.add_to_hand", pool, 1, 1).getFirst();
                            ctx.returnToHand(c);
                            ctx.shuffleDeck(ctx.controller());
                        }),
                oracle("oracle_ritual", SummonType.RITUAL)
                        .condition(ctx -> ctx.state().allCards().stream().anyMatch(c -> c.zone() == ZoneType.MONSTER_ZONE))
                        .resolve(ctx -> {
                            List<CardInstance> pool = ctx.state().allCards().stream().filter(c -> c.zone() == ZoneType.MONSTER_ZONE).toList();
                            if (ctx.source().zone() != ZoneType.FIELD_ZONE || pool.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.shuffle_into_deck", pool, 1, 1).getFirst();
                            ctx.shuffleIntoDeckOf(c, c.owner);
                        }),
                oracle("oracle_fusion", SummonType.FUSION).specialSummons()
                        .condition(ctx -> room(ctx) && me(ctx).hand().stream().anyMatch(c -> c.data.isMonster() && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            List<CardInstance> pool = me(ctx).hand().stream().filter(c -> c.data.isMonster() && ctx.canBeSpecialSummoned(c)).toList();
                            if (ctx.source().zone() != ZoneType.FIELD_ZONE || !room(ctx) || pool.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", pool, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                        }),
                oracle("oracle_synchro", SummonType.SYNCHRO)
                        .condition(ctx -> me(ctx).deck().stream().anyMatch(c -> c.data.isMonster()))
                        .resolve(ctx -> {
                            List<CardInstance> pool = me(ctx).deck().stream().filter(c -> c.data.isMonster()).toList();
                            if (ctx.source().zone() != ZoneType.FIELD_ZONE || pool.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.deck_top", pool, 1, 1).getFirst();
                            ctx.shuffleDeck(ctx.controller());
                            ctx.reorderDeckTop(ctx.controller(), List.of(c));
                            ctx.reveal(c);
                        }),
                oracle("oracle_xyz", SummonType.XYZ).drawsCards().makesDiscard()
                        .condition(ctx -> !me(ctx).deck().isEmpty())
                        .resolve(ctx -> {
                            if (ctx.source().zone() != ZoneType.FIELD_ZONE || me(ctx).deck().isEmpty()) return;
                            ctx.draw(ctx.controller(), 1);
                            ctx.then();
                            List<CardInstance> hand = me(ctx).hand();
                            if (!hand.isEmpty()) ctx.discard(ctx.select("ygocraft.select.discard", hand, 1, 1).getFirst());
                        }));

        // Chosen of Zefra
        CardFilter mine = (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && c.controller() == ctx.controller();
        card(r, 98076754L,
                on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep(),
                on("chosen_atk", EffectType.CONTINUOUS).scalingAura(
                        (ctx, c) -> mine.test(ctx, c) && zefraNamesInExtra(ctx) >= 3, ctx -> 100 * faceUpInExtraDecks(ctx), ctx -> 0),
                on("chosen_shield", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_OPPONENT_EFFECT,
                        (ctx, c) -> c.controller() == ctx.controller() && c.zone() == ZoneType.MONSTER_ZONE && zefraNamesInExtra(ctx) >= 5),
                on("chosen_veil", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_TARGETED_BY_OPPONENT,
                        (ctx, c) -> c.controller() == ctx.controller() && c.zone() == ZoneType.MONSTER_ZONE && zefraNamesInExtra(ctx) >= 8),
                on("chosen_final", EffectType.QUICK)
                        .condition(ctx -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().isFaceUp()
                                && zefraNamesInExtra(ctx) == 10 && !opponentStuff(ctx).isEmpty())
                        .cost(Cost.sending(Cost.of(ctx -> true, ctx -> ctx.sendToGraveyard(ctx.source()))))
                        .resolve(ctx -> {
                            for (CardInstance c : opponentStuff(ctx)) ctx.shuffleIntoDeckOf(c, c.owner);
                        }));

        // Zefra Divine Strike
        CardFilter banishable = (ctx, c) -> c.isFaceUp() && c.data.isMonster() && zefra(c);
        card(r, 35561352L,
                on("activate", EffectType.CARD_ACTIVATION).threatensMonsters()
                        .condition(ctx -> {
                            var link = ctx.respondingTo();
                            return link != null && (link.effect().type() == EffectType.CARD_ACTIVATION || link.source().data.isMonster())
                                    && ctx.canBanish() && me(ctx).extraDeck().stream().anyMatch(c -> banishable.test(ctx, c));
                        })
                        .cost(Cost.choose("ygocraft.select.banish",
                                ctx -> me(ctx).extraDeck().stream().filter(c -> banishable.test(ctx, c)).toList(), 1,
                                (ctx, one) -> one.forEach(ctx::banish)))
                        .resolve(ctx -> { if (ctx.respondingTo() != null) ctx.negateActivation(ctx.respondingTo()); }));

        // Abyss Stungray : Piège-Monstre Foudre.
        MonsterData stungray = new MonsterData(MonsterFrame.EFFECT, Set.of(), Attribute.LIGHT, MonsterRace.THUNDER, 5, 1900, 0);
        card(r, 97232518L,
                on("activate", EffectType.CARD_ACTIVATION).specialSummons().condition(CrosScriptsA::room)
                        .resolve(ctx -> ctx.specialSummonAsTrapMonster(stungray, ctx.choosePosition(ctx.source()))),
                on("stung_hard", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE,
                        (ctx, c) -> c == ctx.source() && c.zone() == ZoneType.MONSTER_ZONE));

        // Jar of Avarice
        CardFilter jar = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                && !c.data.name().equals(ctx.source().data.name());
        card(r, 98954106L,
                on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().drawsCards()
                        .condition(ctx -> !me(ctx).deck().isEmpty() || me(ctx).graveyard().size() >= 5)
                        .target(Targeting.exactly(5, jar))
                        .resolve(ctx -> {
                            List<CardInstance> t = ctx.targets().stream().filter(c -> ctx.isStillValidTarget(c)
                                    && c.zone() == ZoneType.GRAVEYARD).toList();
                            if (t.size() != 5) return;
                            int moved = 0;
                            for (CardInstance c : t) {
                                CardInstance back = ctx.shuffleIntoDeckOf(c, c.owner);
                                if (back != null && (back.zone() == ZoneType.DECK || back.zone() == ZoneType.EXTRA_DECK)) moved++;
                            }
                            if (moved != 5) return;
                            ctx.then();
                            ctx.draw(ctx.controller(), 1);
                        }));
    }
}
