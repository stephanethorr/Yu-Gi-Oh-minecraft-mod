package com.ygocraft.cards.fet;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.SimpleScript;

/**
 * Scripts de FET. Écrit par lots ; une carte n'est scriptée que si TOUT son texte
 * (version actuelle, affichée par le mod) est géré.
 */
public final class FetScripts {
    private FetScripts() {}

    /** IDs des cartes à effet de FET déjà scriptées (suivi des lots, tests). */
    public static final java.util.Set<Long> SCRIPTED = new java.util.LinkedHashSet<>();

    public static void registerAll(CardScriptRegistry r) {
        FetScriptsA.register(r);
        FetScriptsB.register(r);
        FetScriptsC.register(r);
        FetScriptsD.register(r);
        FetScriptsE.register(r);
        FetScriptsF.register(r);
    }

    static void add(CardScriptRegistry r, SimpleScript s) {
        r.register(s);
        SCRIPTED.add(s.cardId());
    }
}
