package com.ygocraft.cards.fet;

import com.ygocraft.cards.sod.SodScriptsA;
import com.ygocraft.cards.sod.SodScriptsA.LvTiming;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;

import static com.ygocraft.cards.fet.FetScripts.add;
import static com.ygocraft.cards.fet.FetScriptsB.faceUp;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** FET, lot F : LV5, effets durables (Swords of Concealing Light, Pole Position, Deck Devastation Virus), combat. */
final class FetScriptsF {
    private FetScriptsF() {}

    private static final List<String> GAIAS = List.of("Gaia The Fierce Knight", "Swift Gaia the Fierce Knight", "Gaia the Dragon Champion");

    private static boolean notJustArrived(EffectContext ctx) {
        return !ctx.summonedThisTurn(ctx.source()) && ctx.source().turnPlaced() != ctx.state().turnNumber();
    }

    /** Pole Position : le calcul de l'ATK la plus haute relit les restrictions ; pendant ce calcul, il ne s'applique pas. */
    private static final ThreadLocal<Boolean> RANKING = ThreadLocal.withInitial(() -> false);

    private static List<CardInstance> highestAtk(EffectContext ctx) {
        RANKING.set(true);
        try {
            List<CardInstance> up = ctx.state().monstersOnField().stream().filter(CardInstance::isFaceUp).toList();
            int[] atk = up.stream().mapToInt(ctx::effectiveAtk).toArray();
            int max = java.util.Arrays.stream(atk).max().orElse(Integer.MIN_VALUE);
            return java.util.stream.IntStream.range(0, atk.length).filter(i -> atk[i] == max).mapToObj(up::get).toList();
        } finally {
            RANKING.set(false);
        }
    }

    private static List<CardInstance> weakMonsters(EffectContext ctx, List<CardInstance> cards) {
        return cards.stream().filter(c -> c.data.isMonster() && (c.zone() == ZoneType.MONSTER_ZONE ? ctx.effectiveAtk(c) : c.data.monster().atk()) <= 1500).toList();
    }

    static void register(CardScriptRegistry r) {
        // Ultimate Insect LV5 — If this card was Special Summoned by the effect of "Ultimate Insect LV3", while it remains on the
        // field all of your opponent's monsters lose 500 ATK. During your Standby Phase, by sending this face-up card to the
        // Graveyard, Special Summon 1 "Ultimate Insect LV7" from your hand or Deck. (Not the turn it was Summoned / flipped.)
        add(r, new SimpleScript(34830502L, List.of(
                EffectDefinition.builder("weaken", EffectType.CONTINUOUS)
                        .scalingAura((ctx, c) -> faceUp(c) && c.controller() == ctx.opponent(),
                                ctx -> ctx.cardCounter(ctx.source(), "by_lv3") > 0 ? -500 : 0, ctx -> 0).build(),
                SodScriptsA.lvUp("lv", "Ultimate Insect LV7", LvTiming.OWN_STANDBY, false, FetScriptsF::notJustArrived,
                        (ctx, m) -> ctx.setCardCounter(m, "by_lv5", 1)))));

        // Silent Swordsman LV5 — Unaffected by your opponent's Spell effects. During your next Standby Phase after this card
        // inflicts battle damage to your opponent by a direct attack: You can send this face-up card to the Graveyard; Special
        // Summon 1 "Silent Swordsman LV7" from your hand or Deck.
        add(r, new SimpleScript(74388798L, List.of(
                EffectDefinition.builder("spells", EffectType.CONTINUOUS).restriction(RestrictionKind.UNAFFECTED_BY_OPPONENT_SPELLS, Filters.self()).build(),
                EffectDefinition.builder("track", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.AttackDeclared a && a.attackerUid() == ctx.source().uid)
                        ctx.setCardCounter(ctx.source(), "direct_atk", a.targetUid() < 0 ? 1 : 0);
                    else if (e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid && b.player() == ctx.opponent()
                            && b.amount() > 0 && ctx.cardCounter(ctx.source(), "direct_atk") == 1)
                        ctx.setCardCounter(ctx.source(), "direct_turn", ctx.state().turnNumber());
                }).build(),
                SodScriptsA.lvUp("lv", "Silent Swordsman LV7", LvTiming.OWN_STANDBY, false,
                        ctx -> ctx.cardCounter(ctx.source(), "direct_turn") > 0
                                && ctx.state().turnNumber() == ctx.cardCounter(ctx.source(), "direct_turn") + 2,
                        (ctx, m) -> {}))));

        // Swords of Concealing Light — Destroy this card during your 2nd Standby Phase after activation. When this card resolves,
        // change all monsters your opponent controls to face-down Defense Position. Monsters your opponent controls cannot change
        // their battle positions. (Modèle : Dust Barrier.)
        add(r, new SimpleScript(12923641L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).resolve(ctx -> {
                    if (ctx.faceDownAllowed())
                        for (CardInstance c : ctx.state().player(ctx.opponent()).monsters())
                            if (c.isFaceUp()) ctx.changePosition(c, BattlePosition.FACE_DOWN_DEFENSE);
                    if (ctx.source().zone().isOnField()) ctx.keepOnFieldWithCount(ctx.source(), 2);
                }).build(),
                EffectDefinition.builder("lock", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.CANNOT_CHANGE_POSITION, Filters.controlledByOpponent()).build(),
                EffectDefinition.builder("expire", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY
                                && ctx.state().turnPlayer() == ctx.controller() && ctx.source().zone().isOnField() && ctx.source().isFaceUp())
                        .resolve(ctx -> {
                            if (!ctx.source().zone().isOnField() || !ctx.source().isFaceUp()) return;
                            int seen = ctx.cardCounter(ctx.source(), "standby") + 1;
                            ctx.setCardCounter(ctx.source(), "standby", seen);
                            if (seen < 2) ctx.keepOnFieldWithCount(ctx.source(), 2 - seen);
                            else ctx.destroy(ctx.source());
                        }).build())));

        // Pole Position — The face-up monster(s) with the highest ATK on the field is unaffected by the effects of Spell Cards.
        // When "Pole Position" is removed from the field, destroy the face-up monster(s) with the highest ATK on the field.
        add(r, new SimpleScript(73578229L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("pole", EffectType.CONTINUOUS).restriction(RestrictionKind.UNAFFECTED_BY_SPELLS,
                        (ctx, c) -> !RANKING.get() && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && highestAtk(ctx).contains(c)).build(),
                EffectDefinition.builder("crash", TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && !m.to().isOnField() && ctx.wasFaceUpWhenItLeftTheField(ctx.source()))
                        .resolve(ctx -> highestAtk(ctx).forEach(ctx::destroy)).build())));

        // Deck Devastation Virus — Tribute 1 DARK monster with 2000 or more ATK; look at your opponent's hand, all monsters they
        // control, and all cards they draw until the end of their 3rd turn after this card's activation, and destroy all those
        // monsters with 1500 or less ATK.
        add(r, SimpleScript.of(35027493L, EffectDefinition.builder("activate", CARD_ACTIVATION).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .cost(EffectParts.Cost.choose("ygocraft.select.tribute", ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                        .filter(c -> c.isFaceUp() && ctx.hasAttribute(c, Attribute.DARK) && ctx.effectiveAtk(c) >= 2000).toList(),
                        1, (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                .resolve(ctx -> {
                    int foe = ctx.opponent();
                    List<CardInstance> hand = List.copyOf(ctx.state().player(foe).hand());
                    hand.forEach(ctx::reveal);
                    weakMonsters(ctx, ctx.state().player(foe).monsters()).forEach(ctx::destroy);
                    weakMonsters(ctx, hand).forEach(ctx::destroyAnywhere);
                    int t = ctx.state().turnNumber();
                    int firstFoeTurn = ctx.state().turnPlayer() == foe ? t + 2 : t + 1;
                    ctx.watchDraws(foe, firstFoeTurn + 4, (c2, drawn) -> {
                        c2.reveal(drawn);
                        if (!weakMonsters(c2, List.of(drawn)).isEmpty()) c2.destroyAnywhere(drawn);
                    });
                }).build()));

        // Cross Counter — If the DEF of an attacked Defense Position monster is higher than the ATK of your opponent's attacking
        // monster, the Battle Damage inflicted to your opponent is doubled. Destroy the attacking monster after damage calculation.
        add(r, SimpleScript.of(37083210L, EffectDefinition.builder("activate", CARD_ACTIVATION).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .allowedInDamageStep()
                .condition(ctx -> {          // avant le calcul des dommages : la cible a été retournée (EDOPro)
                    CardInstance atk = ctx.attacker(), tgt = ctx.attackTarget();
                    return ctx.state().damageTiming() == com.ygocraft.engine.phase.DamageStepTiming.BEFORE_CALCULATION
                            && atk != null && tgt != null && atk.controller() == ctx.opponent() && tgt.controller() == ctx.controller()
                            && tgt.isFaceUp() && tgt.position().isDefense() && ctx.effectiveDef(tgt) > ctx.effectiveAtk(atk);
                })
                .resolve(ctx -> {
                    CardInstance atk = ctx.attacker(), tgt = ctx.attackTarget();
                    if (atk == null || tgt == null) return;
                    int au = atk.uid, tu = tgt.uid;
                    ctx.restrictThisTurn(RestrictionKind.DOUBLE_DAMAGE_WHEN_ATTACKED,
                            (c2, c) -> c.uid == tu && c2.attacker() != null && c2.attacker().uid == au);
                    ctx.destroyWeakerAttackerAfterBattle();
                }).build()));

        // Spiral Spear Strike — If "Gaia The Fierce Knight", "Swift Gaia the Fierce Knight", or "Gaia the Dragon Champion" you
        // control attacks a Defense Position monster, inflict piercing battle damage to your opponent. If "Gaia the Dragon
        // Champion" inflicts battle damage with this effect: Draw 2 cards, then discard 1 card.
        add(r, new SimpleScript(49328340L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("pierce", EffectType.CONTINUOUS).restriction(RestrictionKind.PIERCING,
                        (ctx, c) -> c.controller() == ctx.controller() && GAIAS.stream().anyMatch(n -> Filters.hasName(c, n))).build(),
                EffectDefinition.builder("track", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.PositionChanged p && ctx.attackTarget() != null && ctx.attackTarget().uid == p.uid())
                        ctx.setCardCounter(ctx.source(), "def_target", p.position().isDefense() ? ctx.attacker().uid + 1 : 0);
                    if (!(e instanceof DuelEvent.AttackDeclared a)) return;
                    CardInstance t = a.targetUid() < 0 ? null : ctx.state().card(a.targetUid());
                    ctx.setCardCounter(ctx.source(), "def_target", t != null && t.position().isDefense() ? a.attackerUid() + 1 : 0);
                }).build(),
                EffectDefinition.builder("draw", TRIGGER).drawsCards()
                        .when((ctx, e) -> e instanceof DuelEvent.BattleDamage b && b.player() == ctx.opponent() && b.amount() > 0
                                && ctx.source().zone().isOnField() && ctx.source().isFaceUp()
                                && ctx.cardCounter(ctx.source(), "def_target") == b.sourceUid() + 1
                                && ctx.state().card(b.sourceUid()) != null && Filters.hasName(ctx.state().card(b.sourceUid()), "Gaia the Dragon Champion"))
                        .condition(ctx -> ctx.state().player(ctx.controller()).deck().size() >= 2)
                        .resolve(ctx -> {
                            ctx.draw(ctx.controller(), 2);
                            ctx.andThen(c2 -> {
                                List<CardInstance> hand = List.copyOf(c2.state().player(c2.controller()).hand());
                                if (!hand.isEmpty()) c2.discard(c2.select("ygocraft.select.discard_one", hand, 1, 1).getFirst());
                            });
                        }).build())));
    }
}
