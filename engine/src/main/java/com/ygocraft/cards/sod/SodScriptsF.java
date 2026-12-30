package com.ygocraft.cards.sod;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import static com.ygocraft.cards.sod.SodScripts.add;
import static com.ygocraft.cards.sod.SodScriptsE.faceUpOnField;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/** SOD, lot F : protection de Horus, Abyssal Designator, Ectoplasmer, attaques imposées (Taunt, Absolute End), Gorgon's Eye. */
final class SodScriptsF {
    private SodScriptsF() {}

    private static List<CardInstance> tributable(EffectContext ctx, int p) {
        return ctx.state().player(p).monsters().stream().filter(m -> m.isFaceUp() && ctx.canBeTributed(m)).toList();
    }

    static void register(CardScriptRegistry r) {
        // Muko — Activate only when an effect of drawing card(s) is activated. Both players see the cards drawn by the effect
        // and discard them all to the Graveyard.
        add(r, SimpleScript.of(80863132L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.respondingTo() != null && ctx.respondingTo().effect().drawsCards())
                .resolve(ctx -> { if (ctx.respondingTo() != null) ctx.discardDrawsOf(ctx.respondingTo()); }).build()));

        // Horus' Servant — Your opponent cannot target face-up "Horus the Black Flame Dragon" monsters with Spells, Traps, or
        // card effects.
        add(r, SimpleScript.of(9264485L, EffectDefinition.builder("servant", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.CANNOT_BE_TARGETED_BY_SOURCE_OPPONENT, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE
                        && c.isFaceUp() && c.data.name().startsWith("Horus the Black Flame Dragon")).build()));

        // Abyssal Designator — Pay 1000 Life Points. Declare a Type and an Attribute. Your opponent must send 1 monster with
        // both the declared Type and Attribute from their hand or Deck to the Graveyard. (Déclarations à l'activation, comme
        // EDOPro : costValue = Attribut + nb d'Attributs × Type.)
        List<Attribute> atts = Arrays.stream(Attribute.values()).filter(a -> a != Attribute.DIVINE).toList();
        List<MonsterRace> races = Arrays.asList(MonsterRace.values());
        add(r, SimpleScript.of(89801755L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .cost(EffectParts.Cost.declaring(EffectParts.Cost.declaring(EffectParts.Cost.payLp(1000), "ygocraft.select.declare_attribute",
                        ctx -> atts.stream().map(a -> "ygocraft.attribute." + a.name().toLowerCase(Locale.ROOT)).toList()),
                        "ygocraft.select.declare_type", ctx -> races.stream().map(x -> "ygocraft.race." + x.name().toLowerCase(Locale.ROOT)).toList()))
                .resolve(ctx -> {
                    Attribute att = atts.get(ctx.costValue() % atts.size());
                    MonsterRace race = races.get(ctx.costValue() / atts.size());
                    int p = ctx.opponent();
                    List<CardInstance> pool = new ArrayList<>(ctx.state().player(p).hand());
                    if (!ctx.isRuleActive(EffectParts.RestrictionKind.NO_DECK_TO_GRAVEYARD)) pool.addAll(ctx.state().player(p).deck());
                    List<CardInstance> ok = pool.stream().filter(c -> c.data.isMonster() && ctx.hasAttribute(c, att) && ctx.race(c) == race).toList();
                    ctx.selectRevealed(p, "ygocraft.select.send_to_graveyard", ok, 1, 1).forEach(ctx::sendToGraveyard);
                }).build()));

        // Ectoplasmer — Once per turn, during each player's End Phase: The turn player must Tribute 1 face-up monster, and if
        // they do, inflict damage to their opponent equal to half the original ATK of the Tributed monster.
        add(r, new SimpleScript(97342942L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("ecto", EffectType.TRIGGER).inflictsDamage(EffectParts.DamageThreat.BOTH)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && faceUpOnField(ctx.source())
                                && !ctx.usedThisTurn("ecto") && !tributable(ctx, ctx.state().turnPlayer()).isEmpty())
                        .resolve(ctx -> {
                            int tp = ctx.state().turnPlayer();
                            List<CardInstance> pick = ctx.select(tp, "ygocraft.select.tribute_forced", tributable(ctx, tp), 1, 1);
                            ctx.markUsedThisTurn("ecto");
                            if (pick.isEmpty()) return;
                            CardInstance m = pick.getFirst();
                            int half = Math.max(0, m.data.monster().atk()) / 2;
                            ctx.tribute(m);
                            if (m.zone() == ZoneType.GRAVEYARD) ctx.inflictDamage(1 - tp, half);
                        }).build())));

        // Taunt — Activate only during your opponent's Main Phase 1; select 1 monster on your side of the field. While the
        // selected card remains on the field, if your opponent attacks with a monster(s) this turn, they must select the
        // selected monster as the attack target.
        add(r, SimpleScript.of(90740329L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.state().turnPlayer() == ctx.opponent() && ctx.state().phase() == Phase.MAIN1)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller() && c.isFaceUp()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                    int inc = t.incarnation();
                    ctx.restrictThisTurn(RestrictionKind.MUST_BE_ATTACKED, (c2, m) -> m.uid == t.uid && m.incarnation() == inc
                            && m.zone() == ZoneType.MONSTER_ZONE);
                }).build()));

        // Absolute End — Activate only during your opponent's turn. This turn, the attacks from your opponent's monsters become
        // direct attacks. (Comme EDOPro : avant la Main Phase 2 ; vos monstres ne peuvent plus être choisis comme cible d'attaque.)
        add(r, SimpleScript.of(27744077L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.state().turnPlayer() == ctx.opponent()
                        && ctx.state().phase() != Phase.MAIN2 && ctx.state().phase() != Phase.END)
                .resolve(ctx -> ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_ATTACKED,
                        (c2, m) -> m.zone() == ZoneType.MONSTER_ZONE && m.controller() == c2.controller())).build()));

        // Gorgon's Eye — Until the end of this turn, all effects of Defense Position monsters are negated.
        add(r, SimpleScript.of(52648457L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .resolve(ctx -> ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN,
                        (c2, m) -> m.zone() == ZoneType.MONSTER_ZONE && m.position().isDefense())).build()));
    }
}
