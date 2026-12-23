package com.ygocraft.cards.eoj;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.SimpleScript;

/**
 * Scripts de EOJ. Écrit par lots ; une carte n'est scriptée que si TOUT son texte
 * (version actuelle, affichée par le mod) est géré.
 */
public final class EojScripts {
    private EojScripts() {}

    /** IDs des cartes à effet de EOJ déjà scriptées (suivi des lots, tests). */
    public static final java.util.Set<Long> SCRIPTED = new java.util.LinkedHashSet<>();

    public static void registerAll(CardScriptRegistry r) {
        EojScriptsA.register(r);
        EojScriptsB.register(r);
        EojScriptsC.register(r);
    }

    static void add(CardScriptRegistry r, SimpleScript s) {
        r.register(s);
        SCRIPTED.add(s.cardId());
    }
}
