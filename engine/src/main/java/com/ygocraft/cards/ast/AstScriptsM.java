package com.ygocraft.cards.ast;

import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.cards.ast.AstScripts.add;
import static com.ygocraft.cards.ast.AstScripts.phaseOf;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/** AST, lot M : Weapon Change, Blessings of the Nile, Light of Judgment, Dora of Fate. */
public final class AstScriptsM {
    private AstScriptsM() {}

    static void register(CardScriptRegistry r) {
        // Weapon Change — Once during each of your Standby Phases: You can pay 700 LP, then target 1 Warrior or Machine monster you
        // control; switch the current ATK and DEF of that target until the end of your opponent's next turn.
        add(r, new SimpleScript(10035717L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("swap", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> phaseOf(ctx, e, Phase.STANDBY, ctx.controller()))
                        .cost(Cost.of(ctx -> ctx.state().player(ctx.controller()).lifePoints() >= 700, ctx -> ctx.payLifePoints(700)))
                        .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByYou())
                                .and(Filters.race(MonsterRace.WARRIOR, MonsterRace.MACHINE))))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.source().zone().isOnField() || !ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                            int atk = ctx.effectiveAtk(t), def = ctx.effectiveDef(t);
                            ctx.modifyStatsUntil(t, def - atk, atk - def, EffectContext.Until.END_OF_NEXT_TURN);
                        }).build())));

        // Blessings of the Nile — Each time card(s) are discarded from your hand to the Graveyard by the effect of a card controlled by
        // your opponent, increase your Life Points by 1000 points.
        add(r, new SimpleScript(30653113L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("blessing", EffectType.TRIGGER).recoversLp(DamageThreat.CONTROLLER)
                        .when((ctx, e) -> ctx.source().zone().isOnField() && ctx.source().isFaceUp() && e instanceof DuelEvent.SentByEffect s
                                && s.from() == ZoneType.HAND && s.byPlayer() == ctx.opponent() && ownedGraveyardCard(ctx, s.uid()))
                        .resolve(ctx -> { if (ctx.source().zone().isOnField()) ctx.gainLifePoints(ctx.controller(), 1000); }).build())));

        // Light of Judgment — If "The Sanctuary in the Sky" is on the field: Discard 1 LIGHT monster; apply 1 of the following effects.
        // ● Look at your opponent's hand and discard 1 card from it. ● Send 1 card your opponent controls to the Graveyard.
        add(r, SimpleScript.of(44595286L, EffectDefinition.builder("activate", CARD_ACTIVATION).makesDiscard()
                .condition(ctx -> AstScriptsJ.fieldCard(ctx, -1, AstScriptsJ.SKY) && (!foeHand(ctx).isEmpty() || !foeField(ctx).isEmpty()))
                .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> ctx.state().player(ctx.controller()).hand().stream()
                        .filter(c -> c.data.isMonster() && c.data.monster().attribute() == com.ygocraft.engine.card.Attribute.LIGHT).toList(),
                        1, (ctx, chosen) -> chosen.forEach(ctx::discard)))
                .resolve(ctx -> {
                    List<CardInstance> hand = foeHand(ctx), field = foeField(ctx);
                    int option = hand.isEmpty() ? 1 : field.isEmpty() ? 0 : ctx.chooseOption(ctx.controller(), "ygocraft.select.judgment",
                            List.of("ygocraft.option.judgment_hand", "ygocraft.option.judgment_field"));
                    if (option == 0 && !hand.isEmpty())
                        ctx.discard(ctx.selectRevealed("ygocraft.select.discard_opponent", hand, 1, 1).getFirst());
                    else if (option == 1 && !field.isEmpty())
                        ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_graveyard", field, 1, 1).getFirst());
                }).build()));

        // Dora of Fate — Only during your opponent's turn. Select 1 face-up monster your opponent controls. When you Normal Summon a
        // monster 1 Level lower than it during your next turn, inflict damage equal to its Level x 500. (Sans chaîne, comme EDOPro.)
        add(r, SimpleScript.of(67464807L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.state().turnPlayer() == ctx.opponent())
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent()).and((ctx, c) -> ctx.level(c) > 1)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp() || ctx.levelAtMost(t, 1)) return;
                    int lv = ctx.level(t);
                    ctx.watchEvents(ctx.state().turnNumber() + 1, (c2, e) -> {
                        if (!(e instanceof DuelEvent.Summoned s) || s.player() != c2.controller() || c2.state().turnPlayer() != c2.controller()
                                || s.type() != SummonType.NORMAL && s.type() != SummonType.TRIBUTE
                                || c2.state().card(s.uid()) == null || c2.level(c2.state().card(s.uid())) != lv - 1) return false;
                        c2.inflictDamage(c2.opponent(), lv * 500);
                        return true;
                    });
                }).build()));
    }

    private static boolean ownedGraveyardCard(EffectContext ctx, int uid) {
        CardInstance c = ctx.state().card(uid);
        return c != null && c.owner == ctx.controller() && c.zone() == ZoneType.GRAVEYARD;
    }

    private static List<CardInstance> foeHand(EffectContext ctx) { return List.copyOf(ctx.state().player(ctx.opponent()).hand()); }

    /** Les cartes que l'adversaire contrôle sur le Terrain (monstres, Magies/Pièges, Terrain). */
    private static List<CardInstance> foeField(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>();
        for (CardInstance c : ctx.state().allCards()) if (c.zone().isOnField() && c.controller() == ctx.opponent()) out.add(c);
        return out;
    }
}
