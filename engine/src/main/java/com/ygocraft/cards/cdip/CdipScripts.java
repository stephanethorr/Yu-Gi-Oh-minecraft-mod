package com.ygocraft.cards.cdip;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.SimpleScript;

/**
 * Scripts de CDIP. Écrit par lots ; une carte n'est scriptée que si TOUT son texte
 * (version actuelle, affichée par le mod) est géré.
 */
public final class CdipScripts {
    private CdipScripts() {}

    /** IDs des cartes à effet de CDIP déjà scriptées (suivi des lots, tests). */
    public static final java.util.Set<Long> SCRIPTED = new java.util.LinkedHashSet<>();

    public static void registerAll(CardScriptRegistry r) {
        CdipScriptsA.register(r);
        CdipScriptsB.register(r);
        CdipScriptsC.register(r);
        CdipScriptsD.register(r);
    }

    static void add(CardScriptRegistry r, SimpleScript s) {
        r.register(s);
        SCRIPTED.add(s.cardId());
    }

    // ------------------------------------------------------------------ aides de l'extension

    static com.ygocraft.engine.state.PlayerState me(com.ygocraft.engine.effect.EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    static com.ygocraft.engine.state.PlayerState foe(com.ygocraft.engine.effect.EffectContext ctx) { return ctx.state().player(ctx.opponent()); }

    static boolean up(com.ygocraft.engine.state.CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    static com.ygocraft.engine.effect.EffectDefinition rule(String key, com.ygocraft.engine.effect.EffectParts.RestrictionKind kind,
            com.ygocraft.engine.effect.EffectParts.CardFilter filter) {
        return com.ygocraft.engine.effect.EffectDefinition.builder(key, com.ygocraft.engine.effect.EffectType.CONTINUOUS).restriction(kind, filter).build();
    }

    /** Magie / Piège à une seule activation. */
    static com.ygocraft.engine.effect.EffectDefinition.Builder act() {
        return com.ygocraft.engine.effect.EffectDefinition.builder("activate", com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION);
    }

    /** Colonne vue par le joueur 0 (les terrains sont en miroir) ; -1 hors des 5 zones principales. */
    public static int column(com.ygocraft.engine.state.CardInstance c) {
        var z = c.zone();
        if (z != com.ygocraft.engine.state.ZoneType.MONSTER_ZONE && z != com.ygocraft.engine.state.ZoneType.SPELL_TRAP_ZONE || c.sequence() > 4) return -1;
        return c.controller() == 0 ? c.sequence() : 4 - c.sequence();
    }
}
