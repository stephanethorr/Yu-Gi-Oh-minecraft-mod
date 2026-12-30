package com.ygocraft.cards.ast;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

import static com.ygocraft.cards.ast.AstScripts.add;
import static com.ygocraft.cards.ast.AstScripts.phaseOf;

/**
 * AST, lot J : monstres liés à une carte de Terrain — Archlord Zerato / Mazera DeVille (Invocation Spéciale en Sacrifiant
 * « Warrior of Zera »), et les 4 Agents (Mars, Saturn, Mercury, Venus).
 */
public final class AstScriptsJ {
    private AstScriptsJ() {}

    static final String ZERA = "Warrior of Zera", SKY = "The Sanctuary in the Sky", PANDEMONIUM = "Pandemonium";

    static void register(CardScriptRegistry r) {
        // Archlord Zerato — Special Summon only by Tributing 1 face-up "Warrior of Zera" while "The Sanctuary in the Sky" is on the field.
        // Ignition : with "The Sanctuary in the Sky" on your side, discard 1 LIGHT monster; destroy all monsters your opponent controls.
        add(r, new SimpleScript(18378582L, List.of(
                EffectDefinition.builder("procedure", EffectType.CONTINUOUS)
                        .summonProcedure((ctx, mats) -> tributesZera(mats) && fieldCard(ctx, -1, SKY)).build(),
                EffectDefinition.builder("judgment", EffectType.IGNITION).threatensMonsters()
                        .condition(ctx -> fieldCard(ctx, ctx.controller(), SKY) && !ctx.state().player(ctx.opponent()).monsters().isEmpty())
                        .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> ctx.state().player(ctx.controller()).hand().stream()
                                .filter(c -> c.data.isMonster() && c.data.monster().attribute() == com.ygocraft.engine.card.Attribute.LIGHT).toList(),
                                1, (ctx, chosen) -> chosen.forEach(ctx::discard)))
                        .resolve(ctx -> {
                            if (fieldCard(ctx, ctx.controller(), SKY)) ctx.destroyAll(List.copyOf(ctx.state().player(ctx.opponent()).monsters()));
                        }).build())));

        // Mazera DeVille — … while "Pandemonium" is on the field. If "Pandemonium" is on your side when you Special Summon this card,
        // your opponent discards 3 random cards from their hand.
        add(r, new SimpleScript(6133894L, List.of(
                EffectDefinition.builder("procedure", EffectType.CONTINUOUS)
                        .summonProcedure((ctx, mats) -> tributesZera(mats) && fieldCard(ctx, -1, PANDEMONIUM)).build(),
                EffectDefinition.builder("terror", EffectType.TRIGGER).makesDiscard()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.SPECIAL)
                        .resolve(ctx -> {
                            if (fieldCard(ctx, ctx.controller(), PANDEMONIUM)) ctx.discardRandom(ctx.opponent(), 3);
                        }).build())));

        // The Agent of Force - Mars — Unaffected by Spell Cards. While you control a face-up "The Sanctuary in the Sky" and your LP are
        // higher than your opponent's, this card gains ATK and DEF equal to the difference.
        add(r, new SimpleScript(91123920L, List.of(
                EffectDefinition.builder("unaffected", EffectType.CONTINUOUS).restriction(RestrictionKind.UNAFFECTED_BY_SPELLS, Filters.self()).build(),
                EffectDefinition.builder("force", EffectType.CONTINUOUS).scalingAura(Filters.self(), AstScriptsJ::lpLead, AstScriptsJ::lpLead).build())));

        // The Agent of Judgment - Saturn — Tribute this card to inflict damage equal to the LP difference (you must be ahead and control a
        // face-up "The Sanctuary in the Sky"). You cannot conduct your Battle Phase the turn you activate this effect.
        add(r, SimpleScript.of(91345518L, EffectDefinition.builder("judgment", EffectType.IGNITION).inflictsDamage(DamageThreat.OPPONENT)
                .condition(ctx -> lpLead(ctx) > 0)
                .cost(Cost.tributing(Cost.of(ctx -> ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp(), ctx -> {
                    ctx.tribute(ctx.source());
                    ctx.noBattlePhaseThisTurn();
                })))
                .resolve(ctx -> {
                    int diff = lpLead(ctx);
                    if (diff > 0) ctx.inflictDamage(ctx.opponent(), diff);
                }).build()));

        // The Agent of Wisdom - Mercury — During your Standby Phase, if you controlled this face-up card and had no cards in your hand at
        // the end of the opponent's last End Phase: Draw 1 card.
        add(r, new SimpleScript(38730226L, List.of(
                EffectDefinition.builder("watch", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && ctx.state().turnPlayer() == ctx.opponent())
                        ctx.setCardCounter(ctx.source(), "empty", ctx.state().player(ctx.controller()).hand().isEmpty() ? 1 : 0);
                }).build(),
                EffectDefinition.builder("wisdom", EffectType.TRIGGER).drawsCards()
                        .when((ctx, e) -> phaseOf(ctx, e, Phase.STANDBY, ctx.controller()) && ctx.cardCounter(ctx.source(), "empty") == 1)
                        .resolve(ctx -> {
                            ctx.setCardCounter(ctx.source(), "empty", 0);
                            ctx.draw(ctx.controller(), 1);
                        }).build())));

        // The Agent of Creation - Venus — You can pay 500 LP; Special Summon 1 "Mystical Shine Ball" from your hand or Deck.
        add(r, SimpleScript.of(64734921L, EffectDefinition.builder("creation", EffectType.IGNITION).specialSummons()
                .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 && !shineBalls(ctx).isEmpty())
                .cost(Cost.of(ctx -> ctx.state().player(ctx.controller()).lifePoints() >= 500, ctx -> ctx.payLifePoints(500)))
                .resolve(ctx -> {
                    List<CardInstance> balls = shineBalls(ctx);
                    if (balls.isEmpty()) return;
                    ctx.specialSummon(ctx.select("ygocraft.select.special_summon", balls, 1, 1).getFirst(), ctx.controller(), BattlePosition.FACE_UP_ATTACK);
                }).build()));
    }

    private static boolean tributesZera(List<CardInstance> mats) {
        return mats.size() == 1 && mats.getFirst().isFaceUp() && mats.getFirst().data.name().equals(ZERA);
    }

    /** Une carte face recto de ce nom est sur le Terrain, du côté de {@code player} (-1 = n'importe quel côté). */
    static boolean fieldCard(EffectContext ctx, int player, String name) {
        return ctx.state().allCards().stream().anyMatch(c -> c.zone().isOnField() && c.isFaceUp() && c.data.name().equals(name)
                && (player < 0 || c.controller() == player));
    }

    /** Différence de LP si vous êtes devant ET contrôlez « The Sanctuary in the Sky » face recto, sinon 0. */
    private static int lpLead(EffectContext ctx) {
        if (!fieldCard(ctx, ctx.controller(), SKY)) return 0;
        return Math.max(0, ctx.state().player(ctx.controller()).lifePoints() - ctx.state().player(ctx.opponent()).lifePoints());
    }

    private static List<CardInstance> shineBalls(EffectContext ctx) {
        var p = ctx.state().player(ctx.controller());
        return java.util.stream.Stream.concat(p.hand().stream(), p.deck().stream()).filter(c -> c.data.name().equals("Mystical Shine Ball")).toList();
    }
}
