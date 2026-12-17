package com.ygocraft.cards.tlm;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.SimpleScript;

/**
 * Scripts de TLM. Écrit par lots ; une carte n'est scriptée que si TOUT son texte
 * (version actuelle, affichée par le mod) est géré.
 */
public final class TlmScripts {
    private TlmScripts() {}

    /** IDs des cartes à effet de TLM déjà scriptées (suivi des lots, tests). */
    public static final java.util.Set<Long> SCRIPTED = new java.util.LinkedHashSet<>();

    public static void registerAll(CardScriptRegistry r) {
        TlmScriptsA.register(r);
        TlmScriptsB.register(r);
        TlmScriptsC.register(r);
        TlmScriptsD.register(r);
        TlmScriptsE.register(r);
        TlmScriptsF.register(r);
        TlmScriptsG.register(r);
        TlmScriptsH.register(r);
        TlmScriptsI.register(r);
    }

    static void add(CardScriptRegistry r, SimpleScript s) {
        r.register(s);
        SCRIPTED.add(s.cardId());
    }
}
