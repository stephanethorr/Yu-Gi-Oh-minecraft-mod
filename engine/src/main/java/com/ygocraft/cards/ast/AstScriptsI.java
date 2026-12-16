package com.ygocraft.cards.ast;

import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;

import java.util.List;

import static com.ygocraft.cards.ast.AstScripts.add;
import static com.ygocraft.cards.ast.AstScripts.continuous;
import static com.ygocraft.cards.ast.AstScripts.phaseOf;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/**
 * AST, lot I : règles permanentes — Talismans (Jinzo / Spell Canceller + « Sealmaster Meisei »), The Sanctuary in the Sky,
 * Dust Barrier, Spell Economics, Protector of the Sanctuary.
 */
public final class AstScriptsI {
    private AstScriptsI() {}

    static final String MEISEI = "Sealmaster Meisei";

    static void register(CardScriptRegistry r) {
        add(r, talisman(19312169L, RestrictionKind.NEGATE_TRAPS));   // Talisman of Trap Sealing
        add(r, talisman(71983925L, RestrictionKind.NO_SPELLS));      // Talisman of Spell Sealing

        // The Sanctuary in the Sky — Battle damage to the controller of a Fairy monster from a battle involving that monster becomes 0.
        add(r, continuous(56433456L, RestrictionKind.NO_BATTLE_DAMAGE_IN_ITS_BATTLES,
                (ctx, c) -> c.zone().isOnField() && c.isFaceUp() && c.data.isMonster() && ctx.race(c) == MonsterRace.FAIRY));

        // Dust Barrier — Face-up Normal Monsters on the field are unaffected by your opponent's Spell Cards. This card is destroyed
        // during your second Standby Phase after activation.
        add(r, new SimpleScript(31476755L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).resolve(ctx -> {
                    if (ctx.source().zone().isOnField()) ctx.keepOnFieldWithCount(ctx.source(), 2);   // 2 Standby Phases
                }).build(),
                EffectDefinition.builder("shield", EffectType.CONTINUOUS).restriction(RestrictionKind.UNAFFECTED_BY_SOURCE_OPPONENT_SPELLS,
                        (ctx, c) -> c.zone().isOnField() && c.isFaceUp() && c.data.isNormalMonster()).build(),
                EffectDefinition.builder("expire", EffectType.TRIGGER)
                        .when((ctx, e) -> phaseOf(ctx, e, Phase.STANDBY, ctx.controller()))
                        .resolve(ctx -> {
                            if (!ctx.source().zone().isOnField() || !ctx.source().isFaceUp()) return;
                            int seen = ctx.cardCounter(ctx.source(), "standby") + 1;
                            ctx.setCardCounter(ctx.source(), "standby", seen);
                            if (seen < 2) ctx.keepOnFieldWithCount(ctx.source(), 2 - seen);
                            else ctx.destroy(ctx.source());
                        }).build())));

        // Spell Economics — You do not pay Life Points to activate Spell Cards.
        add(r, continuous(4259068L, RestrictionKind.SPELLS_FREE_OF_LP_COST, (ctx, c) -> c.data.isSpell() && c.controller() == ctx.controller()));

        // Protector of the Sanctuary — Your opponent cannot draw cards except during Draw Phases.
        add(r, SimpleScript.of(24221739L, EffectDefinition.builder("no_draw", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.OPPONENT_DRAWS_ONLY_IN_DRAW_PHASE, (ctx, c) -> false).build()));
    }

    /** Talisman : activable seulement avec « Sealmaster Meisei » face recto chez soi ; détruit dès qu'il quitte le Terrain. */
    private static SimpleScript talisman(long id, RestrictionKind rule) {
        return new SimpleScript(id, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).condition(AstScriptsI::hasMeisei).build(),
                EffectDefinition.builder("seal", EffectType.CONTINUOUS).restriction(rule, (ctx, c) -> false).build(),
                EffectDefinition.builder("bound", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.DESTROYED_UNLESS, (ctx, c) -> hasMeisei(ctx)).build()));
    }

    private static boolean hasMeisei(EffectContext ctx) {
        for (CardInstance c : ctx.state().player(ctx.controller()).monsters())
            if (c.isFaceUp() && c.data.name().equals(MEISEI)) return true;
        return false;
    }
}
