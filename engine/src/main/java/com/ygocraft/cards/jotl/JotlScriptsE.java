package com.ygocraft.cards.jotl;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Judgment of the Light, lot E. */
final class JotlScriptsE {
    private JotlScriptsE() {}

    static void register(CardScriptRegistry r) {
        // DZW - Chimera Clad
        r.register(SimpleScript.of(6330307L,
                on("equip", IGNITION)
                        .condition(ctx -> (ctx.source().zone() == ZoneType.HAND || up(ctx.source()))
                                && ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c != ctx.source() && c.controller() == ctx.controller()
                                && c.data.name().startsWith("Number C39")))
                        .resolve(ctx -> {
                            CardInstance me = ctx.source(), t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t) || t.controller() != ctx.controller()) return;
                            if (me.zone() == ZoneType.HAND) ctx.equipFromHand(me, t, 0, 0);
                            else if (up(me)) ctx.equipMonster(me, t);
                        }).build(),
                EffectDefinition.builder("shield", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE,
                        (ctx, c) -> ctx.equippedMonster(ctx.source()) == c).build(),
                on("mark", CONTINUOUS).onEvent((ctx, e) -> {
                    CardInstance m = ctx.equippedMonster(ctx.source());
                    if (m == null || !(e instanceof DuelEvent.AttackDeclared a)) return;
                    ctx.setCardCounter(ctx.source(), "foe", a.attackerUid() == m.uid && a.targetUid() >= 0 ? a.targetUid() + 1 : 0);
                }).build(),
                on("strike", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.END && survivor(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance t = survivor(ctx);
                            if (t == null) return;
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            ctx.setFinalAtk(t, 0);
                            if (m != null && ctx.effectiveAtk(t) == 0) ctx.chainAttack(m, t);
                        }).build()));

        // V Salamander
        r.register(SimpleScript.of(33725002L,
                on("recall", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.NORMAL)
                        .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && utopia(c) && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }).build(),
                on("equip", IGNITION)
                        .condition(ctx -> up(ctx.source()) && ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c != ctx.source() && c.controller() == ctx.controller()
                                && c.data.name().equals("Number C39: Utopia Ray V")))
                        .resolve(ctx -> {
                            CardInstance me = ctx.source(), t = ctx.target(0);
                            if (up(me) && ctx.isStillValidTarget(t) && up(t) && t.controller() == ctx.controller()) ctx.equipMonster(me, t);
                        }).build(),
                on("flare", IGNITION).oncePerTurn().threatensMonsters(MonsterThreat.ANY_MONSTER).inflictsDamage(DamageThreat.OPPONENT)
                        .condition(ctx -> ctx.equippedMonster(ctx.source()) != null
                                && !ctx.state().player(ctx.opponent()).monsters().isEmpty())
                        .cost(Cost.of(ctx -> {
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            return m != null && !m.overlayUnits().isEmpty();
                        }, ctx -> {
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            ctx.detachMaterials(m, 1);
                        }))
                        .resolve(ctx -> {
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            if (m == null || !up(m)) return;
                            ctx.negateEffects(m);
                            List<CardInstance> foes = List.copyOf(ctx.state().player(ctx.opponent()).monsters());
                            List<Integer> uids = foes.stream().map(c -> c.uid).toList();
                            ctx.destroyAll(foes);
                            long gone = uids.stream().filter(u -> {
                                CardInstance c = ctx.state().card(u);
                                return c == null || c.zone() != ZoneType.MONSTER_ZONE;
                            }).count();
                            if (gone > 0) ctx.inflictDamage(ctx.opponent(), 1000 * (int) gone);
                        }).build()));

        // Xyz Agent
        r.register(SimpleScript.of(72502414L, on("grave_attach", IGNITION)
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !ctx.usedOncePerDuel("xyz_agent"))
                .cost(Cost.of(ctx -> !ctx.usedOncePerDuel("xyz_agent"), ctx -> ctx.markUsedOncePerDuel("xyz_agent")))
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && utopia(c) && c.data.monster().isXyz()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.source().zone() == ZoneType.GRAVEYARD && ctx.isStillValidTarget(t) && up(t)) ctx.attachMaterial(ctx.source(), t);
                }).build()));

        // Number C39: Utopia Ray Victory
        r.register(SimpleScript.of(87911394L,
                EffectDefinition.builder("lock", CONTINUOUS)
                        .restriction(RestrictionKind.LOCKS_SPELL_TRAPS_WHILE_ATTACKING, Filters.self()).build(),
                on("victory", TRIGGER).optional().allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.attackerUid() == ctx.source().uid
                                && a.targetUid() >= 0 && up(ctx.state().card(a.targetUid()))
                                && ctx.state().card(a.targetUid()).controller() == ctx.opponent()
                                && ctx.source().overlayUnits().stream().anyMatch(JotlScriptsE::utopia))
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            CardInstance me = ctx.source(), t = ctx.attackTarget();
                            if (t == null || !up(t) || t.controller() != ctx.opponent()) return;
                            int life = t.incarnation();
                            ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN, (c2, c) -> c == t && c.incarnation() == life);
                            if (up(me)) ctx.modifyStatsUntil(me, ctx.effectiveAtk(t), 0, EffectContext.Until.END_OF_TURN);
                        }).build()));

        // Number 102: Star Seraph Sentry
        r.register(SimpleScript.of(49678559L,
                on("judge", IGNITION).oncePerTurn().cost(Cost.detach(1))
                        .condition(ctx -> up(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t)) return;
                            ctx.setFinalAtk(t, (ctx.effectiveAtk(t) + 1) / 2);
                            ctx.negateEffects(t);
                        }).build(),
                EffectDefinition.builder("shell", CONTINUOUS).restriction(RestrictionKind.MAY_DETACH_ALL_INSTEAD, Filters.self()).build()));

        // Number 66: Master Key Beetle
        r.register(SimpleScript.of(76067258L,
                on("key", IGNITION).oncePerTurn().cost(Cost.detach(1))
                        .condition(ctx -> up(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c != ctx.source()
                                && c.controller() == ctx.controller() && !held(ctx, c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (up(ctx.source()) && ctx.isStillValidTarget(t)) hold(ctx, t);
                        }).build(),
                EffectDefinition.builder("guard", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT,
                        (ctx, c) -> up(ctx.source()) && c.zone().isOnField() && held(ctx, c)).build(),
                EffectDefinition.builder("swap", CONTINUOUS).restriction(RestrictionKind.MAY_SEND_TARGET_INSTEAD,
                        (ctx, c) -> c.zone().isOnField() && held(ctx, c)).build()));

        // Number 104: Masquerade
        r.register(SimpleScript.of(2061963L,
                on("mask", QUICK).allowedInDamageStep().inflictsDamage(DamageThreat.OPPONENT)
                        .condition(ctx -> up(ctx.source()) && battlePhase(ctx) && monsterEffectOfOpponent(ctx))
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            if (ctx.respondingTo() != null && ctx.negateActivationOnly(ctx.respondingTo())) ctx.inflictDamage(ctx.opponent(), 800);
                        }).build(),
                on("mill", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && !ctx.state().player(ctx.opponent()).deck().isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> deck = ctx.state().player(ctx.opponent()).deck();
                            if (!deck.isEmpty()) ctx.sendToGraveyard(deck.getFirst());
                        }).build()));

        // Number C104: Umbral Horror Masquerade
        r.register(SimpleScript.of(49456901L,
                on("purge", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() != SummonType.NORMAL
                                && s.type() != SummonType.TRIBUTE && s.type() != SummonType.FLIP)
                        .destroysSpellTraps(ctx -> true)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.zone() != ZoneType.MONSTER_ZONE))
                        .resolve(ctx -> {
                            if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0));
                        }).build(),
                on("horror", QUICK).oncePerTurn().allowedInDamageStep()
                        .condition(ctx -> up(ctx.source()) && monsterEffectOfOpponent(ctx)
                                && ctx.activatedFromMonsterZone(ctx.respondingTo())
                                && ctx.source().overlayUnits().stream().anyMatch(u -> Filters.hasName(u, "Number 104: Masquerade")))
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            if (ctx.respondingTo() == null || !ctx.negateActivationOnly(ctx.respondingTo())) return;
                            List<CardInstance> hand = ctx.state().player(ctx.opponent()).hand();
                            if (hand.isEmpty() || ctx.chooseOption(ctx.controller(), "ygocraft.select.masquerade_hand",
                                    List.of("ygocraft.option.yes", "ygocraft.option.no")) != 0) return;
                            CardInstance c = hand.get(ctx.randomIndex(hand.size()));
                            int uid = c.uid;
                            ctx.sendToGraveyard(c);
                            CardInstance gone = ctx.state().card(uid);
                            if (gone != null && gone.zone() == ZoneType.GRAVEYARD) ctx.halveLifePoints(ctx.opponent());
                        }).build()));

        // Rank-Up-Magic Numeron Force
        r.register(SimpleScript.of(48333324L, on("activate", CARD_ACTIVATION).specialSummons()
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && c.data.monster().isXyz()
                        && !numberCs(ctx, c).isEmpty()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !up(t) || t.controller() != ctx.controller()) return;
                    List<CardInstance> found = numberCs(ctx, t);
                    if (found.isEmpty()) return;
                    CardInstance x = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    if (!ctx.rankUpSummon(x, t, ctx.choosePosition(x))) return;
                    for (int p = 0; p < 2; p++) {
                        List<CardInstance> others = new ArrayList<>(ctx.state().player(p).monsters());
                        others.addAll(ctx.state().player(p).spellTraps());
                        CardInstance field = ctx.state().player(p).fieldZone();
                        if (field != null) others.add(field);
                        for (CardInstance c : others)
                            if (c.uid != x.uid && c != ctx.source() && c.isFaceUp()) ctx.negateEffects(c);
                    }
                }).build()));

        // Xyz Reception
        r.register(SimpleScript.of(74728028L, on("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && c.data.monster().hasLevel()
                        && !sameLevel(ctx, c).isEmpty()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !up(t) || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    List<CardInstance> found = sameLevel(ctx, t);
                    if (found.isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    if (!ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c))) return;
                    ctx.negateEffects(c);
                    ctx.setFinalAtk(c, 0);
                    ctx.setFinalDef(c, 0);
                }).build()));

        // Xyz Revenge Shuffle
        r.register(SimpleScript.of(31554054L, on("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> ownXyzTarget(ctx) != null)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                        && c.data.isMonster() && c.data.monster().isXyz() && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance at = ownXyzTarget(ctx), t = ctx.target(0);
                    if (at == null) return;
                    int uid = at.uid;
                    ctx.returnToHand(at);                                   // un Xyz retourne à l'Extra Deck
                    CardInstance gone = ctx.state().card(uid);
                    if (gone != null && gone.zone() == ZoneType.MONSTER_ZONE || !ctx.isStillValidTarget(t)) return;
                    if (!ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t))) return;
                    CardInstance xyz = ctx.state().card(t.uid);
                    if (xyz != null) ctx.attachMaterial(ctx.source(), xyz);
                }).build()));

        // Xyz Reversal
        r.register(SimpleScript.of(66604523L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.controlCanChange())
                .target(Targeting.oneEach((ctx, c) -> up(c) && c.controller() == ctx.opponent() && c.data.monster().isXyz(),
                        (ctx, c) -> up(c) && c.controller() == ctx.controller() && c.data.monster().isXyz()))
                .resolve(ctx -> {
                    CardInstance a = ctx.target(0), b = ctx.target(1);
                    if (ctx.isStillValidTarget(a) && ctx.isStillValidTarget(b)) ctx.swapControl(a, b);
                }).build()));

        // Xyz Encore
        r.register(SimpleScript.of(78610936L,
                on("activate", CARD_ACTIVATION).specialSummons().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent() && c.data.monster().isXyz()
                                && !c.overlayUnits().isEmpty()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t)) return;
                            int foe = ctx.opponent(), uid = t.uid;
                            List<Integer> units = t.overlayUnits().stream().map(c -> c.uid).toList();
                            ctx.detachMaterials(t, units.size());
                            ctx.returnToHand(t);
                            CardInstance gone = ctx.state().card(uid);
                            if (gone != null && gone.zone() == ZoneType.MONSTER_ZONE) return;
                            List<CardInstance> found = new ArrayList<>(units.stream().map(u -> ctx.state().card(u))
                                    .filter(c -> c != null && c.zone() == ZoneType.GRAVEYARD && c.data.isMonster()
                                            && ctx.canBeSpecialSummoned(c)).toList());
                            int free = (int) (5 - ctx.state().player(foe).monsters().size());
                            if (found.isEmpty() || free <= 0) return;
                            if (found.size() > free) found = ctx.select("ygocraft.select.special_summon", found, free, free);
                            for (CardInstance c : found) {
                                int u = c.uid;
                                if (!ctx.specialSummon(c, foe, BattlePosition.FACE_UP_DEFENSE)) continue;
                                CardInstance now = ctx.state().card(u);
                                if (now != null) ctx.lowerLevelOnField(now, 1);
                            }
                        }).build(),
                EffectDefinition.builder("silent", CONTINUOUS)
                        .restriction(RestrictionKind.NO_RESPONSE_TO_ITS_ACTIVATION, (ctx, c) -> false).build()));

        // Fencing Fire Ferret
        r.register(SimpleScript.of(97396380L, on("parry", TRIGGER).allowedInDamageStep()
                .destroysTargets().inflictsDamage(DamageThreat.OPPONENT)
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD)
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && up(t) && ctx.destroy(t)) ctx.inflictDamage(ctx.opponent(), 500);
                }).build()));

        // Talaya, Princess of Cherry Blossoms
        r.register(SimpleScript.of(80190753L,
                on("bloom", CONTINUOUS).scalingAura(Filters.self(), ctx -> 100 * (int) ctx.state().player(ctx.controller()).monsters()
                        .stream().filter(c -> c.isFaceUp() && plant(ctx, c)).count(), ctx -> 0).build(),
                EffectDefinition.builder("ward", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT,
                        (ctx, c) -> c != ctx.source() && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && plant(ctx, c)).build()));

        // The Calibrator
        r.register(SimpleScript.of(54706054L, on("gauge", CONTINUOUS).scalingAura(Filters.self(),
                ctx -> 300 * ctx.state().player(ctx.opponent()).monsters().stream()
                        .filter(c -> c.isFaceUp() && c.data.monster().isXyz()).mapToInt(c -> c.data.monster().rank()).sum(),
                ctx -> 0).build()));

        // Reverse Glasses
        r.register(SimpleScript.of(94156050L, on("activate", CARD_ACTIVATION).allowedInDamageStep()
                .threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> ctx.damageNotYetCalculated() && !faceUpMonsters(ctx).isEmpty())
                .resolve(ctx -> {
                    for (CardInstance c : faceUpMonsters(ctx))
                        ctx.modifyStatsUntil(c, -(ctx.effectiveAtk(c) / 2), 0, EffectContext.Until.END_OF_TURN);
                }).build()));

        // Number 106: Giant Hand
        r.register(SimpleScript.of(63746411L,
                on("grip", QUICK)
                        .condition(ctx -> up(ctx.source()) && monsterEffectOfOpponent(ctx)
                                && ctx.activatedFromMonsterZone(ctx.respondingTo()))
                        .cost(Cost.detach(2))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.zone() == ZoneType.MONSTER_ZONE
                                && c.controller() == ctx.opponent() && ctx.isEffectMonster(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (up(ctx.source()) && ctx.isStillValidTarget(t) && up(t)) hold(ctx, t);
                        }).build(),
                EffectDefinition.builder("mute", CONTINUOUS).restriction(RestrictionKind.NEGATES_EFFECTS,
                        (ctx, c) -> up(ctx.source()) && c.zone() == ZoneType.MONSTER_ZONE && held(ctx, c)).build(),
                EffectDefinition.builder("pin", CONTINUOUS).restriction(RestrictionKind.CANNOT_CHANGE_POSITION,
                        (ctx, c) -> up(ctx.source()) && c.zone() == ZoneType.MONSTER_ZONE && held(ctx, c)).build()));
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static boolean up(CardInstance c) { return c != null && c.zone().isOnField() && c.isFaceUp(); }

    private static boolean utopia(CardInstance c) { return c.data.isMonster() && c.data.name().contains("Utopia"); }

    private static boolean plant(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && ctx.race(c) == com.ygocraft.engine.card.MonsterRace.PLANT;
    }

    /** « its targets » (Master Key Beetle, Giant Hand) : marque liée à cette vie de la source, perdue quand la cible bouge. */
    private static void hold(EffectContext ctx, CardInstance t) {
        ctx.setCardCounter(t, "held_" + ctx.source().uid, ctx.source().incarnation() + 1);
    }

    private static boolean held(EffectContext ctx, CardInstance c) {
        return ctx.cardCounter(c, "held_" + ctx.source().uid) == ctx.source().incarnation() + 1;
    }

    private static boolean battlePhase(EffectContext ctx) { return ctx.state().phase() == com.ygocraft.engine.phase.Phase.BATTLE; }

    private static boolean monsterEffectOfOpponent(EffectContext ctx) {
        var l = ctx.respondingTo();
        return l != null && l.controller() == ctx.opponent() && l.source().data.isMonster() && l.effect().type() != CARD_ACTIVATION;
    }

    /** Le monstre adverse attaqué par le porteur et toujours là à la fin de la Damage Step (Chimera Clad). */
    private static CardInstance survivor(EffectContext ctx) {
        CardInstance m = ctx.equippedMonster(ctx.source());
        int foe = ctx.cardCounter(ctx.source(), "foe");
        if (m == null || foe <= 0 || !ctx.foughtInLastBattle(m)) return null;
        CardInstance t = ctx.state().card(foe - 1);
        return t != null && t.zone() == ZoneType.MONSTER_ZONE && t.isFaceUp() && t.controller() == ctx.opponent()
                && ctx.effectiveAtk(t) > 0 ? t : null;
    }

    private static List<CardInstance> numberCs(EffectContext ctx, CardInstance base) {
        return ctx.state().player(ctx.controller()).extraDeck().stream()
                .filter(x -> x.data.isMonster() && x.data.monster().isXyz() && x.data.name().matches("Number C\\d.*")
                        && x.data.monster().rank() == base.data.monster().rank() + 1 && x.data.monster().race() == ctx.race(base)
                        && ctx.rankUpSummonable(x, base))
                .toList();
    }

    private static List<CardInstance> sameLevel(EffectContext ctx, CardInstance base) {
        return ctx.state().player(ctx.controller()).hand().stream()
                .filter(c -> c.data.isMonster() && c.data.monster().hasLevel() && ctx.level(c) == ctx.level(base)
                        && ctx.canBeSpecialSummoned(c))
                .toList();
    }

    private static CardInstance ownXyzTarget(EffectContext ctx) {
        CardInstance t = ctx.attackTarget();
        return up(t) && t.zone() == ZoneType.MONSTER_ZONE && t.controller() == ctx.controller() && t.data.monster().isXyz() ? t : null;
    }

    private static List<CardInstance> faceUpMonsters(EffectContext ctx) {
        List<CardInstance> all = new ArrayList<>(ctx.state().player(0).monsters());
        all.addAll(ctx.state().player(1).monsters());
        return all.stream().filter(CardInstance::isFaceUp).toList();
    }
}
