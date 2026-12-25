package com.ygocraft.cards.dt05b;

import com.ygocraft.cards.mrl.MrlScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterFrame;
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
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;

import static com.ygocraft.engine.effect.EffectType.*;

/** Duel Terminal 5b, lot B : Gishki, Gusto et Steelswarm. */
final class Dt05bScriptsB {
    private Dt05bScriptsB() {}

    static void register(CardScriptRegistry r) {
        gishki(r);
        gusto(r);
        steelswarm(r);
    }

    // ------------------------------------------------------------------ Gishki

    private static void gishki(CardScriptRegistry r) {
        // Gishki Abyss
        add(r, 67111213L, on("dive", TRIGGER).optional()
                .when((ctx, e) -> summonedSelf(ctx, e))
                .condition(ctx -> me(ctx).deck().stream().anyMatch(Dt05bScriptsB::abyssSearch))
                .resolve(ctx -> dt5bSearch(ctx, Dt05bScriptsB::abyssSearch)));

        // Gishki Vanity — ce tour, pas de réponse adverse à un Rituel Gishki (Invocation ou Magie).
        add(r, 93506862L, on("veil", IGNITION).fromHand()
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND)
                .cost(Cost.of(ctx -> true, ctx -> ctx.discard(ctx.source())))
                .resolve(ctx -> ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_ACTIVATED,
                        (x, c) -> c.controller() != x.controller() && gishkiRitualMoment(x))));

        // Gishki Marker
        add(r, 39905966L, on("mark", TRIGGER).optional()
                .when((ctx, e) -> summonedSelf(ctx, e))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                        && gishki(c) && (ritualMonster(c) || ritualSpell(c))))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }));

        // Gishki Chain — « Look » obligatoire, « reveal » facultatif.
        add(r, 66399675L, on("chain", TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.NORMAL)
                .resolve(ctx -> {
                    List<CardInstance> top = List.copyOf(me(ctx).deck().subList(0, Math.min(3, me(ctx).deck().size())));
                    if (top.isEmpty()) return;
                    List<CardInstance> rituals = top.stream().filter(c -> ritualMonster(c) || ritualSpell(c)).toList();
                    List<CardInstance> taken = ctx.select("ygocraft.select.add_to_hand", rituals, 0, Math.min(1, rituals.size()));
                    List<CardInstance> rest = new ArrayList<>(top);
                    rest.removeAll(taken);
                    List<CardInstance> order = rest.size() > 1 ? ctx.select("ygocraft.select.big_eye", rest, rest.size(), rest.size()) : rest;
                    taken.forEach(c -> { ctx.reveal(c); ctx.returnToHand(c); });
                    ctx.reorderDeckTop(ctx.controller(), order);
                }));

        // Gishki Ariel
        add(r, 92784374L, on("flip", FLIP).optional()
                .resolve(ctx -> dt5bSearch(ctx, c -> c.data.isMonster() && gishki(c))));

        // Gishki Shadow
        add(r, 29888389L,
                on("whole", CONTINUOUS).restriction(RestrictionKind.RITUAL_WHOLE_TRIBUTE,
                        (ctx, c) -> ctx.hasAttribute(c, Attribute.WATER) && c.data.isMonster()),
                on("seek", IGNITION).fromHand()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && me(ctx).deck().stream().anyMatch(c -> gishki(c) && ritualSpell(c)))
                        .cost(Cost.of(ctx -> true, ctx -> ctx.discard(ctx.source())))
                        .resolve(ctx -> dt5bSearch(ctx, c -> gishki(c) && ritualSpell(c))));

        // Evigishki Mind Augus
        add(r, 11877465L, on("tide", TRIGGER).optional()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.RITUAL)
                .target(Targeting.upTo(5, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD))
                .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).toList()
                        .forEach(c -> ctx.shuffleIntoDeckOf(c, c.owner))));

        // Evigishki Soul Ogre
        add(r, 57272170L, on("drown", IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> me(ctx).hand().stream()
                        .filter(c -> c.data.isMonster() && gishki(c)).toList(), 1, (ctx, l) -> ctx.discard(l.getFirst())))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.isFaceUp() && c.controller() == ctx.opponent()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t)) ctx.shuffleIntoDeckOf(t, t.owner);
                }));

        // Gishki Aquamirror
        SimpleScript mirror = MrlScripts.ritualSpell(46159582L, d -> d.name().contains("Gishki") || d.name().contains("Evigishki"), true);
        List<EffectDefinition> effects = new ArrayList<>(mirror.effects());
        effects.add(on("grave_mirror", IGNITION)
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD)
                .cost(Cost.of(ctx -> true, ctx -> ctx.shuffleIntoDeckOf(ctx.source(), ctx.source().owner)))
                .target(Targeting.exactly(1, (ctx, c) -> mineInGrave(ctx, c) && gishki(c) && ritualMonster(c)))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build());
        r.register(new SimpleScript(46159582L, effects));

        // Aquamirror Meditation
        add(r, 46337945L, on("activate", CARD_ACTIVATION)
                .cost(Cost.choose("ygocraft.select.reveal", ctx -> me(ctx).hand().stream().filter(Dt05bScriptsB::ritualSpell).toList(), 1,
                        (ctx, l) -> ctx.reveal(l.getFirst())))
                .target(Targeting.exactly(2, (ctx, c) -> mineInGrave(ctx, c) && c.data.isMonster() && gishki(c)))
                .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).toList().forEach(ctx::returnToHand)));
    }

    /** Une Magie Rituelle « Gishki » est activée (chaîne en cours) ou un monstre « Gishki » vient d'être Invoqué par Rituel. */
    private static boolean gishkiRitualMoment(EffectContext x) {
        return x.state().chain().links().stream().anyMatch(l -> l.effect().type() == CARD_ACTIVATION
                && gishki(l.source()) && ritualSpell(l.source()))
                || x.state().chain().isEmpty() && x.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.Summoned s
                && s.type() == SummonType.RITUAL && gishki(x.state().card(s.uid())));
    }

    // ------------------------------------------------------------------ Gusto

    private static void gusto(CardScriptRegistry r) {
        // Gusto Gulldo
        add(r, 65277087L, dt5bRecruit("call", c -> gusto(c) && c.data.monster().level() <= 2)
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                        && m.to() == ZoneType.GRAVEYARD));

        // Gusto Egul
        add(r, 91662792L, dt5bRecruit("call", c -> gusto(c) && c.data.monster().level() <= 4 && !c.data.monster().isTuner())
                .allowedInDamageStep().when((ctx, e) -> byBattleToGrave(ctx, e)));

        // Winda — détruite par un monstre attaquant de l'adversaire, envoyée à VOTRE Cimetière (noté à la déclaration).
        add(r, 54455435L,
                on("seen", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.AttackDeclared a)
                        ctx.setCardCounter(ctx.source(), "winda", a.targetUid() == ctx.source().uid
                                && ctx.state().card(a.attackerUid()).controller() != ctx.source().controller() ? 1 : 0);
                }),
                dt5bRecruit("call", c -> gusto(c) && c.data.monster().isTuner()).allowedInDamageStep()
                        .when((ctx, e) -> byBattleToGrave(ctx, e) && ctx.source().owner == ctx.controller()
                                && ctx.previousCardCounter(ctx.source(), "winda") == 1));

        // Gusto Thunbolt — à la fin de la Battle Phase du tour où il est mort au combat.
        add(r, 28066831L, dt5bRecruit("storm", c -> windPsychic(c))
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.BATTLE && p.step() == BattleStep.END
                        && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.wasDestroyedByBattleThisTurn(ctx.source()))
                .cost(Cost.choose("ygocraft.select.banish_from_grave", ctx -> me(ctx).graveyard().stream()
                        .filter(c -> c.data.isMonster() && gusto(c)).toList(), 1, (ctx, l) -> ctx.banish(l.getFirst()))));

        // Caam
        add(r, 91449144L, on("breeze", IGNITION).oncePerTurn().drawsCards()
                .condition(ctx -> up(ctx.source()) && !me(ctx).deck().isEmpty())
                .cost(shuffleGustos())
                .resolve(ctx -> ctx.draw(ctx.controller(), 1)));

        // Windaar
        add(r, 27944249L, on("sage", TRIGGER).optional().allowedInDamageStep().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && up(ctx.source())
                        && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == d.uid()
                        && c.zone() == ZoneType.GRAVEYARD))
                .condition(ctx -> room(ctx))
                .target(Targeting.exactly(1, (ctx, c) -> mineInGrave(ctx, c) && c.data.isMonster() && gusto(c) && ctx.levelAtMost(c, 3)
                        && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t)) ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                }));

        // Daigusto Gulldos
        add(r, 84766279L, on("gale", IGNITION).oncePerTurn().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .condition(ctx -> up(ctx.source()))
                .cost(shuffleGustos())
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.destroy(t);
                }));

        // Daigusto Eguls — End Phase de votre tour.
        add(r, 10755984L, on("talon", TRIGGER).optional().oncePerTurn().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .destroysSpellTraps(ctx -> true)
                .when((ctx, e) -> up(ctx.source()) && e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && p.timing() == null
                        && ctx.state().turnPlayer() == ctx.controller())
                .cost(Cost.choose("ygocraft.select.banish_from_grave", ctx -> me(ctx).graveyard().stream()
                        .filter(c -> c.data.isMonster() && ctx.hasAttribute(c, Attribute.WIND)).toList(), 1, (ctx, l) -> ctx.banish(l.getFirst())))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && !c.isFaceUp() && c.controller() == ctx.opponent()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && !t.isFaceUp()) ctx.destroy(t);
                }));

        // Contact with Gusto
        add(r, 83544697L, on("activate", CARD_ACTIVATION).threatensMonsters(MonsterThreat.TARGETED_MONSTER).destroysSpellTraps(ctx -> true)
                .target(new Targeting(3, 3, (ctx, c) -> mineInGrave(ctx, c) && c.data.isMonster() && gusto(c)
                        || c.zone().isOnField() && c != ctx.source() && c.controller() == ctx.opponent())
                        .withSetRule((ctx, s) -> s.stream().filter(c -> c.zone() == ZoneType.GRAVEYARD).count() == 2))
                .resolve(ctx -> {
                    List<CardInstance> still = ctx.targets().stream().filter(ctx::isStillValidTarget).toList();
                    List<CardInstance> mine = still.stream().filter(c -> c.zone() == ZoneType.GRAVEYARD).toList();
                    if (mine.size() != 2) return;
                    mine.forEach(c -> ctx.shuffleIntoDeckOf(c, c.owner));
                    ctx.then();
                    still.stream().filter(c -> c.zone().isOnField()).forEach(ctx::destroy);
                }));

        // Blessings for Gusto — les 2 premiers choisis sont mélangés, le 3e Invoqué.
        add(r, 82422049L, on("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> room(ctx))
                .target(new Targeting(3, 3, (ctx, c) -> mineInGrave(ctx, c) && c.data.isMonster() && gusto(c))
                        .withSetRule((ctx, s) -> ctx.canBeSpecialSummoned(s.getLast())))
                .resolve(ctx -> {
                    List<CardInstance> t = ctx.targets();
                    CardInstance third = t.getLast();
                    if (!ctx.isStillValidTarget(t.get(0)) || !ctx.isStillValidTarget(t.get(1))) return;
                    BattlePosition pos = ctx.isStillValidTarget(third) && room(ctx) && ctx.canBeSpecialSummoned(third)
                            ? ctx.choosePosition(third) : null;
                    ctx.shuffleIntoDeckOf(t.get(0), t.get(0).owner);
                    ctx.shuffleIntoDeckOf(t.get(1), t.get(1).owner);
                    ctx.then();
                    if (pos != null) ctx.specialSummon(third, ctx.controller(), pos);
                }));
    }

    /** « Shuffle 2 "Gusto" monsters from your Graveyard into the Main Deck » (coût). */
    private static Cost shuffleGustos() {
        return Cost.choose("ygocraft.select.shuffle_into_deck", ctx -> me(ctx).graveyard().stream()
                        .filter(c -> c.data.isMonster() && gusto(c) && !c.data.isExtraDeck()).toList(), 2,
                (ctx, l) -> l.forEach(c -> ctx.shuffleIntoDeckOf(c, c.owner)));
    }

    /** Recruteur : Invoque Spécialement depuis le Deck 1 monstre accepté. */
    private static EffectDefinition.Builder dt5bRecruit(String key, Predicate<CardInstance> which) {
        return on(key, TRIGGER).optional().specialSummons()
                .condition(ctx -> room(ctx) && !dt5bRecruits(ctx, which).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = dt5bRecruits(ctx, which);
                    if (!room(ctx) || found.isEmpty()) return;
                    CardInstance pick = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    ctx.specialSummon(pick, ctx.controller(), ctx.choosePosition(pick));
                    ctx.shuffleDeck(ctx.controller());
                });
    }

    private static List<CardInstance> dt5bRecruits(EffectContext ctx, Predicate<CardInstance> which) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && which.test(c) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static boolean windPsychic(CardInstance c) {
        return c.data.monster().attribute() == Attribute.WIND && c.data.monster().race() == MonsterRace.PSYCHIC && c.data.monster().def() <= 1500;
    }

    // ------------------------------------------------------------------ Steelswarm

    private static void steelswarm(CardScriptRegistry r) {
        // Steelswarm Cell
        add(r, 54338958L, locked(
                on("procedure", CONTINUOUS).handSpecialSummon((ctx, mats) -> mats.isEmpty() && me(ctx).monsters().isEmpty())));

        // Steelswarm Scout
        add(r, 90727556L, locked(on("grave_scout", IGNITION).specialSummons()
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.atStartOfMainPhase1() && room(ctx)
                        && ctx.state().allCards().stream().noneMatch(c -> c.controller() == ctx.controller()
                                && c.zone().isOnField() && c.zone() != ZoneType.MONSTER_ZONE) && !ctx.specialSummonedThisTurn(ctx.controller())
                        && ctx.canBeSpecialSummoned(ctx.source()))
                .resolve(ctx -> {
                    if (ctx.source().zone() == ZoneType.GRAVEYARD && room(ctx))
                        ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                    ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON, (c2, x) -> false);
                })));

        // Steelswarm Gatekeeper
        add(r, 26722601L, on("gate", CONTINUOUS).onEvent((ctx, e) -> {
            if (up(ctx.source()) && e instanceof DuelEvent.Summoned s && s.type() == SummonType.TRIBUTE && s.player() == ctx.controller()
                    && ctx.state().turnPlayer() == ctx.controller() && steel(ctx.state().card(s.uid())))
                ctx.allowSecondNormalSummon();
        }));

        // Steelswarm Caller
        add(r, 53116300L, dt5bRecruit("call", c -> steel(c) && c.data.monster().level() <= 4)
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.type() == SummonType.TRIBUTE && steel(ctx.state().card(s.uid()))
                        && ctx.tributedForSummonOf(ctx.source(), ctx.state().card(s.uid()))));

        // Steelswarm Mantis
        add(r, 85505315L, tributeTrigger("raise", 1).optional().specialSummons()
                .cost(Cost.payLp(1000))
                .target(Targeting.exactly(1, (ctx, c) -> mineInGrave(ctx, c) && c.data.isMonster() && steel(c) && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && room(ctx)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                }));

        // Steelswarm Moth
        add(r, 22009013L, tributeTrigger("scatter", 1).optional()
                .cost(Cost.payLp(1000))
                .target(Targeting.upTo(2, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()))
                .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).toList().forEach(ctx::returnToHand)));

        // Steelswarm Girastag
        add(r, 58494728L,
                on("one_tribute", CONTINUOUS).restriction(RestrictionKind.MAY_TRIBUTE_ONE_IF, (ctx, c) -> steel(c)),
                tributeTrigger("horn", 1).optional()
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t)) return;
                            ctx.sendToGraveyard(t);
                            ctx.gainLifePoints(ctx.controller(), 1000);
                        }));

        // Steelswarm Caucastag
        add(r, 84488827L, tributeTrigger("ruin", 2).threatensMonsters(MonsterThreat.ANY_MONSTER).destroysSpellTraps(ctx -> true)
                .cost(Cost.declaring("ygocraft.select.effect", ctx -> List.of("ygocraft.option.destroy_monsters", "ygocraft.option.destroy_spells_traps")))
                .resolve(ctx -> {
                    List<CardInstance> doomed = ctx.state().allCards().stream().filter(c -> ctx.costValue() == 0
                            ? c.zone() == ZoneType.MONSTER_ZONE && c != ctx.source()
                            : c.zone().isOnField() && c.zone() != ZoneType.MONSTER_ZONE).toList();
                    ctx.destroyAll(doomed);
                }));

        // First Step Towards Infestation
        add(r, 19932396L, on("activate", CARD_ACTIVATION).drawsCards()
                .condition(ctx -> !me(ctx).deck().isEmpty())
                .cost(returnTributed())
                .resolve(ctx -> ctx.draw(ctx.controller(), 1)));

        // Infestation Wave
        add(r, 18816758L, on("activate", CARD_ACTIVATION).threatensMonsters(MonsterThreat.TARGETED_MONSTER).destroysSpellTraps(ctx -> true)
                .cost(returnTributed())
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }));
    }

    /** Cell et Scout : Sacrifice réservé aux « Steelswarm », pas de Matériel Synchro. */
    private static EffectDefinition.Builder[] locked(EffectDefinition.Builder first) {
        return new EffectDefinition.Builder[] {first,
                on("only_swarm", CONTINUOUS).restriction(RestrictionKind.TRIBUTABLE_ONLY_FOR, (ctx, c) -> steel(c)),
                on("no_effect_tribute", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_TRIBUTED_BY_EFFECTS, Filters.self()),
                on("no_synchro", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_SYNCHRO_MATERIAL, Filters.self())};
    }

    /** « When this card is Tribute Summoned by Tributing {@code n}+ "Steelswarm" monster(s) ». */
    private static EffectDefinition.Builder tributeTrigger(String key, int n) {
        return on(key, TRIGGER).when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                && s.type() == SummonType.TRIBUTE && ctx.tributesOf(ctx.source()).size() >= n
                && ctx.tributesOf(ctx.source()).stream().allMatch(Dt05bScriptsB::steel));
    }

    private static Cost returnTributed() {
        return Cost.choose("ygocraft.select.return_hand", ctx -> me(ctx).monsters().stream()
                .filter(c -> c.isFaceUp() && steel(c) && ctx.wasTributeSummoned(c)).toList(), 1, (ctx, l) -> ctx.returnToHand(l.getFirst()));
    }

    // ------------------------------------------------------------------ aides

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Stream.of(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean up(CardInstance c) { return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean room(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    private static boolean gishki(CardInstance c) { return Filters.isArchetype(c, "Gishki"); }

    private static boolean gusto(CardInstance c) { return Filters.isArchetype(c, "Gusto"); }

    private static boolean steel(CardInstance c) { return c != null && c.data.isMonster() && Filters.isArchetype(c, "Steelswarm"); }

    private static boolean ritualMonster(CardInstance c) { return c.data.isMonster() && c.data.monster().frame() == MonsterFrame.RITUAL; }

    private static boolean ritualSpell(CardInstance c) { return c.data.isSpell() && c.data.spellType() == com.ygocraft.engine.card.SpellType.RITUAL; }

    private static boolean mineInGrave(EffectContext ctx, CardInstance c) { return c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller(); }

    private static boolean abyssSearch(CardInstance c) {
        return c.data.isMonster() && gishki(c) && c.data.monster().def() <= 1000 && !Filters.hasName(c, "Gishki Abyss");
    }

    private static boolean summonedSelf(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() != SummonType.SET;
    }

    private static boolean byBattleToGrave(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid && ctx.source().zone() == ZoneType.GRAVEYARD;
    }

    private static void dt5bSearch(EffectContext ctx, Predicate<CardInstance> which) {
        List<CardInstance> found = me(ctx).deck().stream().filter(which).toList();
        if (found.isEmpty()) return;
        ctx.returnToHand(ctx.selectRevealed("ygocraft.select.add_to_hand", found, 1, 1).getFirst());
        ctx.shuffleDeck(ctx.controller());
    }
}
