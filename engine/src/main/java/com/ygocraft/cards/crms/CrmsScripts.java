package com.ygocraft.cards.crms;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** Crimson Crisis. Un fichier par lot. */
public final class CrmsScripts {
    private CrmsScripts() {}

    public static void registerAll(CardScriptRegistry r) {
        CrmsScriptsA.register(r);
        CrmsScriptsB.register(r);
        CrmsScriptsC.register(r);
        CrmsScriptsD.register(r);
        CrmsScriptsE.register(r);
        CrmsScriptsF.register(r);
        CrmsScriptsG.register(r);
        CrmsScriptsH.register(r);
    }
}
