package com.ygocraft.cards.sod;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.SimpleScript;

/**
 * Scripts de SOD. Écrit par lots ; une carte n'est scriptée que si TOUT son texte
 * (version actuelle, affichée par le mod) est géré.
 */
public final class SodScripts {
    private SodScripts() {}

    /** IDs des cartes à effet de SOD déjà scriptées (suivi des lots, tests). */
    public static final java.util.Set<Long> SCRIPTED = new java.util.LinkedHashSet<>();

    public static void registerAll(CardScriptRegistry r) {
        SodScriptsA.register(r);
        SodScriptsB.register(r);
        SodScriptsC.register(r);
        SodScriptsD.register(r);
        SodScriptsE.register(r);
        SodScriptsF.register(r);
    }

    static void add(CardScriptRegistry r, SimpleScript s) {
        r.register(s);
        SCRIPTED.add(s.cardId());
    }
}
