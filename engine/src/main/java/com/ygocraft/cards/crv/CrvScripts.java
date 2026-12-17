package com.ygocraft.cards.crv;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.SimpleScript;

/**
 * Scripts de CRV. Écrit par lots ; une carte n'est scriptée que si TOUT son texte
 * (version actuelle, affichée par le mod) est géré.
 */
public final class CrvScripts {
    private CrvScripts() {}

    /** IDs des cartes à effet de CRV déjà scriptées (suivi des lots, tests). */
    public static final java.util.Set<Long> SCRIPTED = new java.util.LinkedHashSet<>();

    public static void registerAll(CardScriptRegistry r) {
        CrvScriptsA.register(r);
        CrvScriptsB.register(r);
        CrvScriptsC.register(r);
        CrvScriptsD.register(r);
        CrvScriptsE.register(r);
    }

    static void add(CardScriptRegistry r, SimpleScript s) {
        r.register(s);
        SCRIPTED.add(s.cardId());
    }
}
