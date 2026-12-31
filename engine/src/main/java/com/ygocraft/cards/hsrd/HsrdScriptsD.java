package com.ygocraft.cards.hsrd;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.chain.ChainLink;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Stream;

/** High-Speed Riders, lot D : « PSY-Frame ». */
final class HsrdScriptsD {
    private HsrdScriptsD() {}

    private static final String PSY = "PSY-Frame", DRIVER = "PSY-Frame Driver";

    static void register(CardScriptRegistry r) {
        // PSY-Framegear Alpha
        card(r, 75425043L, procedure(), byCardEffect(), on("alpha", EffectType.TRIGGER).optional().canMissTiming().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.player() == ctx.opponent()
                        && s.type() != com.ygocraft.engine.summon.SummonType.FLIP && s.type() != com.ygocraft.engine.summon.SummonType.SET
                        && ctx.state().battleStep() != BattleStep.DAMAGE)
                .condition(ctx -> canGear(ctx) && drivers(ctx).stream().anyMatch(d -> !alphaSearch(ctx, d).isEmpty()))
                .resolve(ctx -> {
                    if (!gear(ctx, drivers(ctx).stream().filter(d -> !alphaSearch(ctx, d).isEmpty()).toList())) return;
                    List<CardInstance> found = alphaSearch(ctx, null);
                    if (found.isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
                    ctx.returnToHand(c);
                    ctx.reveal(c);
                    ctx.shuffleDeck(ctx.controller());
                }));

        // PSY-Framegear Beta
        card(r, 2810642L, procedure(), byCardEffect(), on("beta", EffectType.TRIGGER).optional().specialSummons()
                .threatensMonsters(MonsterThreat.ANY_MONSTER)
                .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && ctx.state().card(a.attackerUid()) != null
                        && ctx.state().card(a.attackerUid()).controller() == ctx.opponent())
                .condition(ctx -> canGear(ctx) && !drivers(ctx).isEmpty() && ctx.attacker() != null)
                .resolve(ctx -> {
                    CardInstance attacker = ctx.attacker();
                    if (!gear(ctx, drivers(ctx))) return;
                    if (attacker != null && attacker.zone() == ZoneType.MONSTER_ZONE && ctx.destroy(attacker)) ctx.endBattlePhase();
                }));

        // PSY-Framegear Gamma / Delta / Epsilon
        card(r, 38814750L, procedure(), byCardEffect(), negator("gamma", (ctx, l) -> monsterEffect(l))
                .threatensMonsters(MonsterThreat.NEGATED_MONSTER));
        card(r, 74203495L, procedure(), byCardEffect(), spellTrapNegator("delta", (ctx, l) -> l.effect().type() == EffectType.CARD_ACTIVATION
                && l.source().data.isSpell()));
        card(r, 1697104L, procedure(), byCardEffect(), spellTrapNegator("epsilon", (ctx, l) -> l.effect().type() == EffectType.CARD_ACTIVATION
                && l.source().data.isTrap()));

        // PSY-Framelord Zeta
        card(r, 37192109L,
                on("zeta_banish", EffectType.QUICK).oncePerTurn().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .condition(ctx -> up(ctx.source()) && ctx.canBanish())
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()
                                && c.position() == BattlePosition.FACE_UP_ATTACK && ctx.wasSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0), me = ctx.source();
                            if (!up(me) || !ctx.isStillValidTarget(t) || t.zone() != ZoneType.MONSTER_ZONE || !ctx.canBanish()) return;
                            ctx.banishUntilNextStandbyFreeingZone(t, ctx.controller());
                            ctx.banishUntilNextStandbyFreeingZone(me, ctx.controller());
                        }),
                on("grave_zeta", EffectType.IGNITION)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c != ctx.source() && psy(c)))
                        .resolve(ctx -> {
                            CardInstance me = ctx.source(), t = ctx.target(0);
                            if (me.zone() != ZoneType.GRAVEYARD) return;
                            ctx.returnToHand(me);                                       // un Synchro retourne à l'Extra Deck
                            if (me.zone() == ZoneType.EXTRA_DECK && ctx.isStillValidTarget(t)) ctx.returnToHand(t);
                        }));

        // PSY-Framelord Omega
        card(r, 74586817L,
                on("omega_banish", EffectType.QUICK).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && mainPhase(ctx) && ctx.canBanish()
                                && !ctx.state().player(ctx.opponent()).hand().isEmpty())
                        .resolve(ctx -> {
                            CardInstance me = ctx.source();
                            List<CardInstance> hand = ctx.state().player(ctx.opponent()).hand();
                            if (!up(me) || hand.isEmpty() || !ctx.canBanish()) return;
                            CardInstance taken = hand.get(ctx.randomIndex(hand.size()));
                            ctx.banish(taken);
                            ctx.banishUntilNextStandbyFreeingZone(me, ctx.controller());
                            if (taken.zone() == ZoneType.BANISHED) ctx.returnToHandAtStandby(taken, ctx.controller(), 1);
                        }),
                on("omega_return", EffectType.TRIGGER).optional().oncePerTurn()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY
                                && ctx.state().turnPlayer() == ctx.opponent() && up(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.BANISHED))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.zone() == ZoneType.BANISHED) ctx.sendToGraveyard(t);
                        }),
                on("grave_omega", EffectType.IGNITION)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c != ctx.source()))
                        .resolve(ctx -> {
                            CardInstance me = ctx.source(), t = ctx.target(0);
                            if (me.zone() != ZoneType.GRAVEYARD || !ctx.isStillValidTarget(t) || t.zone() != ZoneType.GRAVEYARD) return;
                            ctx.shuffleIntoDeckOf(t, t.owner);
                            ctx.shuffleIntoDeckOf(me, me.owner);
                        }));

        // PSY-Frame Circuit
        Predicate<CardInstance> mine = c -> up(c) && psy(c);
        card(r, 575512L,
                on("activate", EffectType.CARD_ACTIVATION),
                on("circuit_synchro", EffectType.TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> spellUp(ctx.source()) && e instanceof DuelEvent.Summoned s && s.type().isSpecial()
                                && s.player() == ctx.controller() && ctx.state().battleStep() != BattleStep.DAMAGE
                                && ctx.state().card(s.uid()) != null && psy(ctx.state().card(s.uid()))
                                && !synchros(ctx, mine).isEmpty())
                        .resolve(ctx -> { if (spellUp(ctx.source())) synchroNow(ctx, mine); }),
                on("circuit_boost", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> spellUp(ctx.source()) && e instanceof DuelEvent.PhaseChanged p
                                && p.timing() == DamageStepTiming.START && fighter(ctx) != null
                                && !ctx.isRuleActive(RestrictionKind.NO_DISCARD_COSTS))
                        .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> ctx.state().player(ctx.controller()).hand().stream()
                                .filter(c -> c.data.isMonster() && psy(c) && c.data.monster().atk() > 0).toList(), 1, (ctx, l) -> {
                            ctx.setCostValue(ctx.effectiveAtk(l.getFirst()));
                            ctx.discard(l.getFirst());
                        }))
                        .resolve(ctx -> {
                            CardInstance m = fighter(ctx);
                            if (spellUp(ctx.source()) && m != null) ctx.modifyStatsUntil(m, ctx.costValue(), 0, EffectContext.Until.END_OF_TURN);
                        }));

        // PSY-Frame Overload
        card(r, 36970611L,
                on("activate", EffectType.CARD_ACTIVATION),
                on("overload", EffectType.QUICK).oncePerTurn().destroysSpellTraps(ctx -> true)
                        .condition(ctx -> spellUp(ctx.source()) && ctx.canBanish())
                        .cost(Cost.banishing(Cost.choose("ygocraft.select.banish_cost", ctx -> Stream.concat(
                                        ctx.state().player(ctx.controller()).hand().stream(),
                                        ctx.state().player(ctx.controller()).monsters().stream().filter(CardInstance::isFaceUp))
                                .filter(c -> c.data.isMonster() && psy(c)).toList(), 1, (ctx, l) -> ctx.banish(l.getFirst()))))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.zone() != ZoneType.OVERLAY).chosenAfterCost())
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (spellUp(ctx.source()) && ctx.isStillValidTarget(t) && t.zone().isOnField()) ctx.banishFaceDown(t);
                        }),
                on("grave_overload", EffectType.QUICK)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !ctx.sentToGraveyardThisTurn(ctx.source())
                                && ctx.canBanishFromGraveyard() && !overloadSearch(ctx).isEmpty())
                        .cost(Cost.banishing(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD, ctx -> ctx.banish(ctx.source()))))
                        .resolve(ctx -> {
                            List<CardInstance> found = overloadSearch(ctx);
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
                            ctx.returnToHand(c);
                            ctx.reveal(c);
                            ctx.shuffleDeck(ctx.controller());
                        }));
    }

    private static List<CardInstance> overloadSearch(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> psy(c) && !Filters.hasName(c, "PSY-Frame Overload")).toList();
    }

    private static boolean psy(CardInstance c) { return Filters.isArchetype(c, PSY); }
    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }
    private static boolean spellUp(CardInstance c) {
        return c.isFaceUp() && (c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE);
    }
    private static boolean mainPhase(EffectContext ctx) {
        return ctx.state().phase() == Phase.MAIN1 || ctx.state().phase() == Phase.MAIN2;
    }

    /** Monstre « PSY-Frame » à vous qui combat un monstre adverse. */
    private static CardInstance fighter(EffectContext ctx) {
        CardInstance a = ctx.attacker(), t = ctx.attackTarget();
        if (a == null || t == null) return null;
        CardInstance m = a.controller() == ctx.controller() ? a : t;
        return m.controller() == ctx.controller() && up(m) && psy(m) ? m : null;
    }

    private static boolean monsterEffect(ChainLink l) {
        return l.effect().type() != EffectType.CARD_ACTIVATION && !l.effect().key().startsWith(com.ygocraft.engine.DuelEngine.PEND)
                && !l.effect().key().equals(com.ygocraft.engine.DuelEngine.SCALE_KEY) && (l.source().data.isMonster() || l.source().isTrapMonster());
    }

    private static boolean canGear(EffectContext ctx) {
        var me = ctx.state().player(ctx.controller());
        return ctx.source().zone() == ZoneType.HAND && me.monsters().isEmpty() && me.freeMonsterZone() >= 0
                && ctx.canBeSpecialSummoned(ctx.source());
    }

    private static List<CardInstance> drivers(EffectContext ctx) {
        var me = ctx.state().player(ctx.controller());
        return Stream.of(me.hand(), me.deck(), me.graveyard()).flatMap(List::stream)
                .filter(c -> Filters.hasName(c, DRIVER) && ctx.canBeSpecialSummoned(c)).toList();
    }

    /** « PSY-Frame » du Deck, sauf Alpha et le Driver {@code taken} qui sera Invoqué. */
    private static List<CardInstance> alphaSearch(EffectContext ctx, CardInstance taken) {
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> c != taken && psy(c) && !Filters.hasName(c, "PSY-Framegear Alpha")).toList();
    }

    /** Invoque ensemble cette carte et 1 Driver ; les deux sont bannis face recto en End Phase. */
    private static boolean gear(EffectContext ctx, List<CardInstance> found) {
        CardInstance me = ctx.source();
        var p = ctx.state().player(ctx.controller());
        if (me.zone() != ZoneType.HAND || found.isEmpty() || !ctx.canBeSpecialSummoned(me)) return false;
        if (p.monsters().stream().filter(m -> m.sequence() < 5).count() > 3) return false;   // il faut 2 Zones libres
        CardInstance driver = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
        boolean fromDeck = driver.zone() == ZoneType.DECK;
        List<CardInstance> both = List.of(driver, me);
        List<BattlePosition> positions = new ArrayList<>();
        for (CardInstance c : both) positions.add(ctx.choosePosition(c));
        if (!ctx.specialSummonTogether(both, ctx.controller(), positions)) return false;
        if (fromDeck) ctx.shuffleDeck(ctx.controller());
        int[][] life = both.stream().map(c -> new int[]{c.uid, c.incarnation()}).toArray(int[][]::new);
        ctx.atEndPhase(end -> {
            for (int[] x : life) {
                CardInstance c = end.state().card(x[0]);
                if (c != null && up(c) && c.incarnation() == x[1]) end.banish(c);
            }
        });
        return true;
    }

    private static EffectDefinition.Builder spellTrapNegator(String key, java.util.function.BiPredicate<EffectContext, ChainLink> kind) {
        return negator(key, kind).destroysSpellTraps(ctx -> true);
    }

    private static EffectDefinition.Builder negator(String key, java.util.function.BiPredicate<EffectContext, ChainLink> kind) {
        return on(key, EffectType.QUICK).fromHand().specialSummons().allowedInDamageStep()
                .condition(ctx -> {
                    ChainLink l = ctx.respondingTo();
                    return l != null && l.controller() == ctx.opponent() && kind.test(ctx, l) && canGear(ctx) && !drivers(ctx).isEmpty();
                })
                .resolve(ctx -> {
                    ChainLink l = ctx.respondingTo();
                    if (!gear(ctx, drivers(ctx)) || l == null || !ctx.negateActivationOnly(l)) return;
                    CardInstance by = l.source();
                    if (ctx.sourceStillThere(l) != null && (by.zone().isOnField() || by.zone() == ZoneType.HAND)) ctx.destroy(by);
                });
    }

    /** « Cannot be Normal Summoned/Set. Must be Special Summoned by a card effect » : aucune procédure propre. */
    private static EffectDefinition.Builder procedure() { return on("procedure", EffectType.CONTINUOUS).cannotNormalSummon(); }
    private static EffectDefinition.Builder byCardEffect() {
        return on("by_effect", EffectType.CONTINUOUS).restriction(RestrictionKind.FREELY_SPECIAL_SUMMONABLE, Filters.self());
    }

    private static List<CardInstance> synchros(EffectContext ctx, Predicate<CardInstance> material) {
        return ctx.state().player(ctx.controller()).extraDeck().stream()
                .filter(c -> c.data.isMonster() && c.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.SYNCHRO
                        && ctx.synchroMaterialSets(c).stream().anyMatch(s -> s.stream().allMatch(material))).toList();
    }

    private static void synchroNow(EffectContext ctx, Predicate<CardInstance> material) {
        List<CardInstance> options = synchros(ctx, material);
        if (options.isEmpty()) return;
        CardInstance m = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
        List<List<CardInstance>> sets = new ArrayList<>(ctx.synchroMaterialSets(m).stream()
                .filter(s -> s.stream().allMatch(material)).toList());
        List<CardInstance> chosen = new ArrayList<>();
        while (sets.stream().noneMatch(s -> s.size() == chosen.size())) {
            var next = sets.stream().flatMap(List::stream).distinct().filter(c -> !chosen.contains(c)).toList();
            CardInstance pick = next.size() == 1 ? next.getFirst() : ctx.select("ygocraft.select.synchro_material", next, 1, 1).getFirst();
            chosen.add(pick);
            sets.removeIf(s -> !s.contains(pick));
        }
        ctx.synchroSummon(m, chosen, ctx.choosePosition(m));
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void card(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Stream.of(effects).map(EffectDefinition.Builder::build).toList()));
    }
}
