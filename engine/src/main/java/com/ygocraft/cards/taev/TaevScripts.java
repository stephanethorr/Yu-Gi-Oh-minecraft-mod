package com.ygocraft.cards.taev;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;

/**
 * Scripts de Tactical Evolution. Écrit par lots ; une carte n'est scriptée que si TOUT son texte
 * (version actuelle, affichée par le mod) est géré.
 */
public final class TaevScripts {
    private TaevScripts() {}

    /** IDs des cartes à effet de TAEV scriptées (suivi des lots, tests). */
    public static final java.util.Set<Long> SCRIPTED = new java.util.LinkedHashSet<>();

    public static void registerAll(CardScriptRegistry r) {
        TaevScriptsA.register(r);
        TaevScriptsB.register(r);
        TaevScriptsC.register(r);
        TaevScriptsD.register(r);
    }

    static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    static PlayerState foe(EffectContext ctx) { return ctx.state().player(ctx.opponent()); }

    static boolean up(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    static EffectDefinition.Builder act() { return EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION); }

    static EffectDefinition rule(String key, EffectParts.RestrictionKind kind, EffectParts.CardFilter filter) {
        return EffectDefinition.builder(key, EffectType.CONTINUOUS).restriction(kind, filter).build();
    }

    static boolean phaseOf(EffectContext ctx, DuelEvent e, Phase phase, int player) {
        return e instanceof DuelEvent.PhaseChanged p && p.phase() == phase && ctx.state().turnPlayer() == player;
    }

    /** « When this card destroys an opponent's monster by battle and sends it to the Graveyard ». */
    static boolean killedOne(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardDestroyed d && d.byBattle() && up(ctx.source())
                && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == d.uid() && c.controller() == ctx.opponent()
                        && c.zone() == com.ygocraft.engine.state.ZoneType.GRAVEYARD);
    }

    static void add(CardScriptRegistry r, long id, EffectDefinition... effects) { add(r, SimpleScript.of(id, effects)); }

    static void add(CardScriptRegistry r, SimpleScript s) {
        r.register(s);
        SCRIPTED.add(s.cardId());
    }
}
