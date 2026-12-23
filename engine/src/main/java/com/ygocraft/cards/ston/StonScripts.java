package com.ygocraft.cards.ston;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

/**
 * Scripts de STON. Écrit par lots ; une carte n'est scriptée que si TOUT son texte
 * (version actuelle, affichée par le mod) est géré.
 */
public final class StonScripts {
    private StonScripts() {}

    /** IDs des cartes à effet de STON déjà scriptées (suivi des lots, tests). */
    public static final java.util.Set<Long> SCRIPTED = new java.util.LinkedHashSet<>();

    public static void registerAll(CardScriptRegistry r) {
        StonScriptsA.register(r);
        StonScriptsB.register(r);
        StonScriptsC.register(r);
        StonScriptsD.register(r);
    }

    static void add(CardScriptRegistry r, SimpleScript s) {
        r.register(s);
        SCRIPTED.add(s.cardId());
    }

    /** « The Sanctuary in the Sky » face recto. */
    static boolean sanctuary(EffectContext ctx) {
        return ctx.state().allCards().stream().anyMatch(c -> c.zone() == ZoneType.FIELD_ZONE && c.isFaceUp()
                && Filters.hasName(c, "The Sanctuary in the Sky") && !ctx.effectsNegated(c));
    }

    static boolean samurai(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Six Samurai"); }
}
