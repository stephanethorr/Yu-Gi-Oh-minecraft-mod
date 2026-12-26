package com.ygocraft.cards.dt07;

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
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** Duel Terminal 7a, lot F : Constellar et Evilswarm. */
final class Dt07ScriptsF {
    private Dt07ScriptsF() {}

    static void register(CardScriptRegistry r) {
        // Sheratan — Invoqué Normalement : cherche un « Constellar ».
        add(r, 78486968L, search("search", (ctx, e) -> normalSummoned(ctx, e)));
        // Zubeneschamali — Invoqué Normalement ou Spécialement : cherche un « Constellar ».
        add(r, 14759024L, search("search", (ctx, e) -> normalSummoned(ctx, e)
                || e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial()));
        // Aldebaran / Algiedi / Virgo — Invoqué Normalement : Invoque un « Constellar » de ce Niveau depuis la main.
        add(r, 15871676L, summonFromHand(3, null));
        add(r, 41269771L, summonFromHand(4, null));
        add(r, 40143123L, summonFromHand(5, BattlePosition.FACE_UP_DEFENSE));
        // Pollux — le tour où il est Invoqué Normalement : une Invocation Normale « Constellar » en plus (une fois par tour).
        add(r, 78364470L, on("extra", EffectType.CONTINUOUS).restriction(RestrictionKind.EXTRA_NORMAL_SUMMON,
                (ctx, c) -> c != ctx.source() && constellar(c) && ctx.normalOrFlipSummonedThisTurn(ctx.source())).build());

        // Zahak — détruit face recto par l'adversaire : détruit 1 monstre Invoqué Spécialement de Niveau 5 ou plus.
        CardFilter bigSpecial = (ctx, c) -> up(c) && ctx.level(c) >= 5 && ctx.wasSpecialSummoned(c);
        add(r, 3536537L, on("revenge", EffectType.TRIGGER).allowedInDamageStep().destroysTargets().threatensMonsters()
                .when((ctx, e) -> destroyedByOpponent(ctx, e) && ctx.wasFaceUpWhenItLeftTheField(ctx.source()))
                .target(Targeting.exactly(1, bigSpecial))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build());

        // Ketos / O'lantern — Sacrifiez cette carte, ciblez, détruisez.
        add(r, 40921545L, tributeToDestroy((ctx, c) -> spellTrap(c) && c.controller() == ctx.opponent()).destroysSpellTraps(ctx -> true).build());
        add(r, 72429240L, tributeToDestroy((ctx, c) -> up(c) && c.controller() == ctx.opponent()).threatensMonsters().build());

        // Mandragora — Invocation depuis la main si l'adversaire contrôle plus de monstres.
        add(r, 8814959L, on("procedure", EffectType.CONTINUOUS).handSpecialSummon(ctx ->
                ctx.state().player(ctx.opponent()).monsters().size() > ctx.state().player(ctx.controller()).monsters().size()).build());

        // Hraesvelg — FLIP : renvoie 1 carte face recto adverse dans la main.
        add(r, 35209994L, on("flip", EffectType.FLIP)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.isFaceUp() && c.controller() == ctx.opponent()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build());

        // Hyades — détachez 1 : tous les monstres adverses en Défense face recto.
        add(r, 47579719L, on("stand", EffectType.IGNITION).oncePerTurn().cost(Cost.detach(1))
                .condition(ctx -> up(ctx.source()) && !notInDefense(ctx).isEmpty())
                .resolve(ctx -> notInDefense(ctx).forEach(c -> ctx.changePosition(c, BattlePosition.FACE_UP_DEFENSE))).build());

        // Pleiades — effet Rapide : détachez 1, renvoyez 1 carte du Terrain dans la main.
        add(r, 73964868L, on("bounce", EffectType.QUICK).oncePerTurn().cost(Cost.detach(1))
                .condition(ctx -> up(ctx.source()))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build());

        // Evilswarm Nightmare — l'adversaire Invoque Spécialement : détachez 1, ces monstres passent face verso.
        add(r, 359563L, on("sleep", EffectType.TRIGGER).optional().canMissTiming().cost(Cost.detach(1))
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.player() == ctx.opponent() && s.type().isSpecial() && up(ctx.source()))
                .condition(ctx -> up(ctx.source()) && ctx.faceDownAllowed())
                .resolve(ctx -> ctx.triggerEvents().stream()
                        .filter(e -> e instanceof DuelEvent.Summoned s && s.player() == ctx.opponent() && s.type().isSpecial())
                        .map(e -> ctx.state().card(((DuelEvent.Summoned) e).uid()))
                        .filter(c -> c != null && up(c))
                        .forEach(c -> ctx.changePosition(c, BattlePosition.FACE_DOWN_DEFENSE))).build());

        // Evilswarm Bahamut — détachez 1, ciblez ; défaussez 1 « lswarm » et prenez le contrôle.
        add(r, 36757171L, on("steal", EffectType.IGNITION).oncePerTurn().makesDiscard().cost(Cost.detach(1))
                .condition(ctx -> up(ctx.source()) && !swarmInHand(ctx).isEmpty() && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent()))
                .resolve(ctx -> {
                    List<CardInstance> mine = swarmInHand(ctx);
                    if (mine.isEmpty()) return;
                    ctx.discard(ctx.select("ygocraft.select.discard_swarm", mine, 1, 1).getFirst());
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.takeControl(t, null);
                }).build());

        // Constellar Star Chart — un Xyz « Constellar » est Invoqué Spécialement chez vous : piochez 1.
        r.register(SimpleScript.of(35631584L,
                on("activate", EffectType.CARD_ACTIVATION).build(),
                on("chart", EffectType.TRIGGER).optional().canMissTiming().oncePerTurn().drawsCards()
                        .when((ctx, e) -> {
                            if (ctx.source().zone() != ZoneType.SPELL_TRAP_ZONE || !ctx.source().isFaceUp()
                                    || !(e instanceof DuelEvent.Summoned s) || s.player() != ctx.controller() || !s.type().isSpecial()) return false;
                            CardInstance c = ctx.state().card(s.uid());
                            return c != null && constellar(c) && c.data.monster().isXyz();
                        })
                        .resolve(ctx -> { if (ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE) ctx.draw(ctx.controller(), 1); }).build()));

        // Infestation Infection — remettez 1 « lswarm » dans le Deck, ajoutez-en 1.
        r.register(SimpleScript.of(35419032L,
                on("activate", EffectType.CARD_ACTIVATION).build(),
                on("infect", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().isFaceUp())
                        .cost(Cost.choose("ygocraft.select.shuffle_into_deck", Dt07ScriptsF::infectable, 1,
                                (ctx, chosen) -> chosen.forEach(c -> ctx.shuffleIntoDeckOf(c, c.owner))))
                        .resolve(ctx -> {
                            if (ctx.source().zone() != ZoneType.SPELL_TRAP_ZONE || !ctx.source().isFaceUp()) return;
                            fetch(ctx, c -> c.data.isMonster() && swarm(c));
                        }).build()));

        // Constellar Kaus — jamais Matériel Synchro ; deux fois par tour : Niveau +1 ou -1 d'un « Constellar ».
        r.register(SimpleScript.of(70908596L,
                on("no_synchro", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_SYNCHRO_MATERIAL, Filters.self()).build(),
                on("adjust_level", EffectType.IGNITION)
                        .condition(ctx -> up(ctx.source()) && !ctx.usedThisTurn("kaus2"))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && constellar(c) && ctx.level(c) >= 1))
                        .cost(Cost.declaring(Cost.of(ctx -> true, ctx -> ctx.markUsedThisTurn(ctx.usedThisTurn("kaus1") ? "kaus2" : "kaus1")),
                                "ygocraft.select.level_change", ctx -> List.of("ygocraft.option.level_up", "ygocraft.option.level_down")))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                            int delta = ctx.costValue() == 0 ? 1 : -1;
                            if (delta < 0 && ctx.level(t) <= 1) return;
                            ctx.setCardCounter(t, EffectContext.LEVEL_COUNTER, ctx.cardCounter(t, EffectContext.LEVEL_COUNTER) + delta);
                        }).build()));
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition e) { r.register(SimpleScript.of(id, e)); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean spellTrap(CardInstance c) { return c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE; }

    private static boolean constellar(CardInstance c) { return Filters.isArchetype(c, "Constellar"); }

    private static boolean swarm(CardInstance c) { return Filters.isArchetype(c, "lswarm"); }

    private static boolean normalSummoned(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE);
    }

    /** « destroyed by your opponent's card (by battle or card effect) and sent to your Graveyard ». */
    private static boolean destroyedByOpponent(EffectContext ctx, DuelEvent e) {
        CardInstance me = ctx.source();
        return e instanceof DuelEvent.CardDestroyed d && d.uid() == me.uid && me.zone() == ZoneType.GRAVEYARD
                && me.owner == ctx.controller() && ctx.controllerWhenItLeftTheField(me) == me.owner
                && ctx.destroyedOnFieldByOpponentThisTurn(me);
    }

    private static List<CardInstance> deckMatching(EffectContext ctx, Predicate<CardInstance> f) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(f).toList();
    }

    private static void fetch(EffectContext ctx, Predicate<CardInstance> wanted) {
        List<CardInstance> found = deckMatching(ctx, wanted);
        if (found.isEmpty()) return;
        ctx.select("ygocraft.select.search_deck", found, 1, 1).forEach(ctx::returnToHand);
        ctx.shuffleDeck(ctx.controller());
    }

    private static EffectDefinition search(String key, com.ygocraft.engine.effect.EffectParts.TriggerWhen when) {
        Predicate<CardInstance> wanted = c -> c.data.isMonster() && constellar(c);
        return on(key, EffectType.TRIGGER).optional().canMissTiming().when(when)
                .condition(ctx -> !deckMatching(ctx, wanted).isEmpty())
                .resolve(ctx -> fetch(ctx, wanted)).build();
    }

    private static EffectDefinition summonFromHand(int level, BattlePosition forced) {
        java.util.function.Function<EffectContext, List<CardInstance>> options = ctx -> ctx.state().player(ctx.controller()).hand().stream()
                .filter(c -> c.data.isMonster() && constellar(c) && ctx.level(c) == level
                        && ctx.canBeSpecialSummoned(c, forced == null ? BattlePosition.FACE_UP_ATTACK : forced)).toList();
        return on("call", EffectType.TRIGGER).optional().canMissTiming().specialSummons()
                .when((ctx, e) -> normalSummoned(ctx, e))
                .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 && !options.apply(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = options.apply(ctx);
                    if (found.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    ctx.specialSummon(c, ctx.controller(), forced == null ? ctx.choosePosition(c) : forced);
                }).build();
    }

    private static EffectDefinition.Builder tributeToDestroy(CardFilter what) {
        return on("snipe", EffectType.IGNITION).destroysTargets().cost(Cost.tributeSelf())
                .condition(ctx -> up(ctx.source()))
                .target(Targeting.exactly(1, what))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); });
    }

    private static List<CardInstance> notInDefense(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).monsters().stream().filter(c -> c.position() != BattlePosition.FACE_UP_DEFENSE).toList();
    }

    private static List<CardInstance> swarmInHand(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream().filter(c -> c.data.isMonster() && swarm(c)).toList();
    }

    /** « lswarm » de la main ou face recto de votre côté, qui vont dans le Main Deck. */
    private static List<CardInstance> infectable(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>(swarmInHand(ctx));
        ctx.state().player(ctx.controller()).monsters().stream()
                .filter(c -> c.isFaceUp() && swarm(c) && !c.data.monster().frame().isExtraDeck()).forEach(out::add);
        return out;
    }
}
