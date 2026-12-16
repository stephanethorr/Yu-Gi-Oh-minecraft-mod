package com.ygocraft.cards.rds;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.SimpleScript;

/**
 * Scripts de RDS. Écrit par lots ; une carte n'est scriptée que si TOUT son texte
 * (version actuelle, affichée par le mod) est géré.
 */
public final class RdsScripts {
    private RdsScripts() {}

    /** IDs des cartes à effet de RDS déjà scriptées (suivi des lots, tests). */
    public static final java.util.Set<Long> SCRIPTED = new java.util.LinkedHashSet<>();

    public static void registerAll(CardScriptRegistry r) {
        RdsScriptsA.register(r);
        RdsScriptsB.register(r);
        RdsScriptsC.register(r);
        RdsScriptsD.register(r);
        RdsScriptsE.register(r);
        RdsScriptsF.register(r);
        RdsScriptsG.register(r);
    }

    static void add(CardScriptRegistry r, SimpleScript s) {
        r.register(s);
        SCRIPTED.add(s.cardId());
    }
}
