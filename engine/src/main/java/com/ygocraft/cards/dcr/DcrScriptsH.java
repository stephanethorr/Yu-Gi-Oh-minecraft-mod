package com.ygocraft.cards.dcr;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;
import java.util.Map;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/**
 * DCR, lot H (24g-4b-2) : la famille « Archfiend » — LP payés à chaque Standby Phase, dé de protection contre le ciblage
 * (Vilepawn, Shadowknight, Darkbishop, Desrook, Infernalqueen, Terrorking, Skull Archfiend of Lightning) et les cartes
 * qui s'y rattachent (Pandemonium, Pandemonium Watchbear, Battle-Scarred, Falling Down, Checkmate).
 * Primitives : {@code DICE_NEGATES_3 / _2_5 / _1_3_6} (dé lancé à la résolution d'un effet adverse qui cible la carte),
 * {@code NORMAL_OR_FLIP_SUMMON_REQUIRES}, {@code CANNOT_BE_DESTROYED_BY_OPPONENT_EFFECT}.
 */
public final class DcrScriptsH {
    private DcrScriptsH() {}

    /** LP payés à la Standby Phase par nom (Battle-Scarred : « the same Life Points that you pay for the selected monster »). */
    static final Map<String, Integer> UPKEEP = Map.of("Vilepawn Archfiend", 500, "Shadowknight Archfiend", 900,
            "Darkbishop Archfiend", 500, "Desrook Archfiend", 500, "Infernalqueen Archfiend", 500, "Terrorking Archfiend", 800,
            "Skull Archfiend of Lightning", 500);
    static final String TERRORKING = "Terrorking Archfiend";
    static final String PANDEMONIUM = "Pandemonium";

    static void register(CardScriptRegistry r) {
        // Vilepawn Archfiend — The controller pays 500 LP during each of his/her Standby Phases (this is not optional). When
        // this card is targeted by the effect of a card controlled by your opponent, when resolving the effect, roll a
        // six-sided die. If the result is 3, negate the effect and destroy the opponent's card. As long as this card remains
        // on the field, your opponent cannot attack any Archfiend Monster Card on your side of the field except "Vilepawn Archfiend".
        add(r, new SimpleScript(73219648L, List.of(upkeep(500), dice(RestrictionKind.DICE_NEGATES_3, Filters.self()),
                EffectDefinition.builder("shield", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_ATTACKED,
                        (ctx, c) -> c.controller() == ctx.controller() && isArchfiendMonster(c) && !c.data.name().equals(ctx.source().data.name())).build())));

        // Shadowknight Archfiend — … pays 900 LP … die: 3 … The Battle Damage this card inflicts to your opponent is halved.
        add(r, new SimpleScript(9603356L, List.of(upkeep(900), dice(RestrictionKind.DICE_NEGATES_3, Filters.self()),
                EffectDefinition.builder("halve", EffectType.CONTINUOUS).restriction(RestrictionKind.HALVE_BATTLE_DAMAGE_DEALT, Filters.self()).build())));

        // Darkbishop Archfiend — … pays 500 LP … When an Archfiend Monster Card on your side of the field is targeted by the
        // effect of a card controlled by your opponent, … roll a six-sided die. If the result is 1, 3, or 6, negate the effect
        // and destroy the opponent's card.
        add(r, new SimpleScript(35798491L, List.of(upkeep(500), dice(RestrictionKind.DICE_NEGATES_1_3_6,
                (ctx, c) -> c.controller() == ctx.controller() && isArchfiendMonster(c)))));

        // Desrook Archfiend — … pays 500 LP … die: 3 … When a "Terrorking Archfiend" on your side of the field is destroyed and
        // sent to the Graveyard, you can send this card from your hand to the Graveyard to Special Summon the "Terrorking Archfiend".
        add(r, new SimpleScript(72192100L, List.of(upkeep(500), dice(RestrictionKind.DICE_NEGATES_3, Filters.self()),
                EffectDefinition.builder("desrook", EffectType.TRIGGER).optional().canMissTiming().fromHand().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && ctx.source().zone() == ZoneType.HAND
                                && terrorking(ctx, d.uid()) != null)
                        .cost(EffectParts.Cost.sending(EffectParts.Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND, ctx -> ctx.sendToGraveyard(ctx.source()))))
                        .target(Targeting.exactly(1, (ctx, c) -> ctx.canBeSpecialSummoned(c) && ctx.recentEvents().stream()
                                .anyMatch(e -> e instanceof DuelEvent.CardDestroyed d && d.uid() == c.uid && terrorking(ctx, c.uid) != null)))
                        .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                        .resolve(ctx -> {
                            CardInstance king = ctx.target(0);
                            if (ctx.isStillValidTarget(king) && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                                ctx.specialSummon(king, ctx.controller(), ctx.choosePosition(king));
                        }).build())));

        // Infernalqueen Archfiend — … pays 500 LP … When this card is targeted …, roll a die. If the result is 2 or 5, negate the
        // effect and destroy the opponent's card. As long as this card remains on the field, during each Standby Phase, increase
        // the ATK of 1 Archfiend Monster Card by 1000 points until the End Phase.
        add(r, new SimpleScript(8581705L, List.of(upkeep(500), dice(RestrictionKind.DICE_NEGATES_2_5, Filters.self()),
                EffectDefinition.builder("queen", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY && onField(ctx.source())
                                && ctx.state().monstersOnField().stream().anyMatch(DcrScriptsH::faceUpArchfiend))
                        .resolve(ctx -> {
                            List<CardInstance> all = ctx.state().monstersOnField().stream().filter(DcrScriptsH::faceUpArchfiend).toList();
                            if (all.isEmpty() || !onField(ctx.source())) return;
                            CardInstance pick = all.size() == 1 ? all.getFirst() : ctx.select("ygocraft.select.boost", all, 1, 1).getFirst();
                            ctx.modifyStatsUntil(pick, 1000, 0, EffectContext.Until.END_OF_TURN);
                        }).build())));

        // Terrorking Archfiend — This card cannot be Normal Summoned or Flip Summoned unless you have an Archfiend Monster Card
        // on your side of the field. … pays 800 LP … die: 2 or 5 … The effects of an Effect Monster that this card destroyed as
        // a result of battle are negated.
        add(r, new SimpleScript(35975813L, List.of(
                EffectDefinition.builder("condition", EffectType.CONTINUOUS).restriction(RestrictionKind.NORMAL_OR_FLIP_SUMMON_REQUIRES,
                        (ctx, c) -> ctx.state().player(ctx.controller()).monsters().stream().anyMatch(m -> m != c && faceUpArchfiend(m))).build(),
                upkeep(800), dice(RestrictionKind.DICE_NEGATES_2_5, Filters.self()),
                EffectDefinition.builder("negate", EffectType.CONTINUOUS).restriction(RestrictionKind.NEGATE_BATTLE_VICTIMS, Filters.self()).build())));

        // Skull Archfiend of Lightning — During each of your Standby Phases, you must pay 500 Life Points (this is not optional),
        // or this card is destroyed. Before resolving an opponent's card effect that targets this card, roll a six-sided die,
        // negate the effect if you roll 1, 3, or 6, and if you do, destroy that card.
        add(r, new SimpleScript(61370518L, List.of(dice(RestrictionKind.DICE_NEGATES_1_3_6, Filters.self()),
                EffectDefinition.builder("upkeep", EffectType.TRIGGER).threatensMonsters().when((ctx, e) -> standbyOf(ctx, e))
                        .resolve(ctx -> {
                            if (!onField(ctx.source())) return;
                            if (pandemoniumOnField(ctx)) return;
                            boolean canPay = ctx.state().player(ctx.controller()).lifePoints() >= 500;
                            int choice = canPay ? ctx.chooseOption(ctx.controller(), "ygocraft.select.upkeep",
                                    List.of("ygocraft.option.pay_500", "ygocraft.option.destroy_card")) : 1;
                            if (choice == 0) ctx.payLifePoints(500); else ctx.destroy(ctx.source());
                        }).build())));

        // Pandemonium — Neither player has to pay Life Points during the Standby Phase for "Archfiend" monsters. Each time a
        // player's "Archfiend" monster(s) is destroyed and sent to the Graveyard, except by battle, that player can add 1
        // "Archfiend" monster from their Deck to their hand that is a lower Level than the destroyed card.
        add(r, new SimpleScript(94585852L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("search", EffectType.TRIGGER).canMissTiming()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && !d.byBattle() && onField(ctx.source()) && destroyedArchfiend(ctx, d.uid()) != null)
                        .resolve(ctx -> {
                            for (DuelEvent e : ctx.recentEvents()) {
                                if (!(e instanceof DuelEvent.CardDestroyed d) || d.byBattle()) continue;
                                CardInstance dead = destroyedArchfiend(ctx, d.uid());
                                if (dead == null) continue;
                                int player = ctx.controllerWhenItLeftTheField(dead);
                                int level = dead.data.monster().level();
                                List<CardInstance> found = ctx.state().player(player).deck().stream()
                                        .filter(c -> c.data.isMonster() && Filters.isArchetype(c, "Archfiend") && c.data.monster().levelAtMost(level - 1)).toList();
                                if (found.isEmpty()) continue;
                                ctx.select(player, "ygocraft.select.search_deck", found, 0, 1).forEach(ctx::returnToHand);
                                ctx.shuffleDeck(player);
                            }
                        }).build())));

        // Pandemonium Watchbear — As long as this card remains face-up on your side of the field, "Pandemonium" on your side of
        // the field is not destroyed by your opponent's card effects.
        add(r, SimpleScript.of(75375465L, EffectDefinition.builder("guard", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_OPPONENT_EFFECT,
                        (ctx, c) -> c.controller() == ctx.controller() && c.data.name().equals(PANDEMONIUM) && c.zone().isOnField()).build()));

        // Battle-Scarred — Select 1 Archfiend monster on your side of the field to activate this card. Your opponent also pays
        // the same Life Points that you pay for the selected monster during the Standby Phase. If this card is removed from the
        // field, destroy the selected monster. When the selected monster is removed from the field, destroy this card.
        add(r, new SimpleScript(94463200L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION)
                        .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByYou()).and((ctx, c) -> isArchfiendMonster(c))))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                            ctx.setCardCounter(ctx.source(), "scarred", t.uid);
                            ctx.setCardCounter(ctx.source(), "scarred_inc", t.incarnation() + 1);
                        }).build(),
                EffectDefinition.builder("pay", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY && onField(ctx.source())
                                && ctx.state().turnPlayer() == ctx.controller() && scarred(ctx) != null && scarredUpkeep(ctx) > 0)
                        .resolve(ctx -> {
                            CardInstance m = scarred(ctx);
                            if (m == null || pandemoniumOnField(ctx)) return;
                            ctx.payLifePointsOf(ctx.opponent(), UPKEEP.getOrDefault(m.data.name(), 0));
                        }).build(),
                EffectDefinition.builder("monster_left", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && onField(ctx.source()) && m.uid() == ctx.cardCounter(ctx.source(), "scarred")
                                && m.from() == ZoneType.MONSTER_ZONE)
                        .resolve(ctx -> { if (onField(ctx.source())) ctx.destroy(ctx.source()); }).build(),
                EffectDefinition.builder("card_left", EffectType.TRIGGER).threatensMonsters()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && ctx.previousCardCounter(ctx.source(), "scarred") != 0)
                        .resolve(ctx -> {
                            CardInstance m = ctx.state().card(ctx.previousCardCounter(ctx.source(), "scarred"));
                            if (m != null && m.zone() == ZoneType.MONSTER_ZONE && m.incarnation() + 1 == ctx.previousCardCounter(ctx.source(), "scarred_inc"))
                                ctx.destroy(m);
                        }).build())));

        // Falling Down — Activate this card by targeting an opponent's monster; equip this card to it. Take control of it.
        // Destroy this card unless you control an "Archfiend" card. During each of your opponent's Standby Phases: You take 800 damage.
        add(r, new SimpleScript(32919136L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION)
                        .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent()).and(Filters.controlCanChange())))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                            ctx.equip(ctx.source(), t, 0, 0);
                            ctx.setCardCounter(t, "fallen_by", ctx.source().uid);
                            ctx.giveControl(t, ctx.controller());
                        }).build(),
                EffectDefinition.builder("archfiend_only", EffectType.CONTINUOUS).restriction(RestrictionKind.DESTROYED_UNLESS,
                        (ctx, c) -> ctx.equippedMonster(ctx.source()) == null || controlsArchfiendCard(ctx)).build(),
                EffectDefinition.builder("give_back", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField())
                        .resolve(ctx -> {
                            for (CardInstance m : ctx.state().monstersOnField())
                                if (ctx.cardCounter(m, "fallen_by") == ctx.source().uid) {
                                    ctx.setCardCounter(m, "fallen_by", 0);
                                    ctx.giveControl(m, m.owner);
                                }
                        }).build(),
                EffectDefinition.builder("burn", EffectType.TRIGGER).inflictsDamage(EffectParts.DamageThreat.CONTROLLER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY && onField(ctx.source())
                                && ctx.state().turnPlayer() == ctx.opponent())
                        .resolve(ctx -> ctx.inflictDamage(ctx.controller(), 800)).build())));

        // Checkmate — Tribute 1 Archfiend monster on your side of the field. During this turn, 1 "Terrorking Archfiend" on your
        // side of the field can attack your opponent's Life Points directly.
        add(r, SimpleScript.of(69313735L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .cost(EffectParts.Cost.choose("ygocraft.select.tribute", ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                        .filter(DcrScriptsH::isArchfiendMonster).toList(), 1, (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByYou())
                        .and((ctx, c) -> c.data.name().equals(TERRORKING))).chosenAfterCost())
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    int body = t.incarnation();
                    ctx.restrictThisTurn(RestrictionKind.CAN_ATTACK_DIRECTLY, (c2, c) -> c.uid == t.uid && c.incarnation() == body);
                }).build()));
    }

    // ------------------------------------------------------------------ aides

    /** « The controller of this card pays N Life Points during each of his/her Standby Phases (this is not optional). » */
    private static EffectDefinition upkeep(int lp) {
        return EffectDefinition.builder("upkeep", EffectType.TRIGGER).threatensMonsters().when((ctx, e) -> standbyOf(ctx, e))
                .resolve(ctx -> { if (onField(ctx.source()) && !pandemoniumOnField(ctx)) ctx.payLifePoints(lp); }).build();
    }

    private static EffectDefinition dice(RestrictionKind kind, EffectParts.CardFilter affected) {
        return EffectDefinition.builder("dice", EffectType.CONTINUOUS).restriction(kind, affected).build();
    }

    private static boolean standbyOf(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY && ctx.state().turnPlayer() == ctx.controller()
                && onField(ctx.source());
    }

    private static boolean onField(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    private static boolean isArchfiendMonster(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Archfiend"); }

    private static boolean faceUpArchfiend(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && isArchfiendMonster(c); }

    private static boolean controlsArchfiendCard(EffectContext ctx) {
        return ctx.state().allCards().stream().anyMatch(c -> c.controller() == ctx.controller() && c.zone().isOnField()
                && c.isFaceUp() && Filters.isArchetype(c, "Archfiend"));
    }

    private static boolean pandemoniumOnField(EffectContext ctx) {
        return ctx.state().allCards().stream().anyMatch(c -> c.zone() == ZoneType.FIELD_ZONE && c.isFaceUp() && c.data.name().equals(PANDEMONIUM));
    }

    /** « Terrorking Archfiend » de votre côté qui vient d'être détruit(e) et envoyé(e) au Cimetière. */
    private static CardInstance terrorking(EffectContext ctx, int uid) {
        CardInstance c = ctx.state().card(uid);
        return c != null && c.zone() == ZoneType.GRAVEYARD && c.data.name().equals(TERRORKING)
                && ctx.controllerWhenItLeftTheField(c) == ctx.controller() ? c : null;
    }

    private static CardInstance destroyedArchfiend(EffectContext ctx, int uid) {
        CardInstance c = ctx.state().card(uid);
        return c != null && c.zone() == ZoneType.GRAVEYARD && isArchfiendMonster(c) ? c : null;
    }

    private static CardInstance scarred(EffectContext ctx) {
        CardInstance m = ctx.state().card(ctx.cardCounter(ctx.source(), "scarred"));
        return m != null && m.zone() == ZoneType.MONSTER_ZONE && m.isFaceUp()
                && m.incarnation() + 1 == ctx.cardCounter(ctx.source(), "scarred_inc") ? m : null;
    }

    private static int scarredUpkeep(EffectContext ctx) {
        CardInstance m = scarred(ctx);
        return m == null ? 0 : UPKEEP.getOrDefault(m.data.name(), 0);
    }

    private static void add(CardScriptRegistry r, SimpleScript s) {
        r.register(s);
        DcrScripts.SCRIPTED.add(s.cardId());
    }
}
