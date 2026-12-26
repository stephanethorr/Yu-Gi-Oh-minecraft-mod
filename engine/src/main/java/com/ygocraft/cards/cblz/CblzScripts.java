package com.ygocraft.cards.cblz;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** Cosmo Blazer. Un fichier par lot. */
public final class CblzScripts {
    private CblzScripts() {}

    public static void registerAll(CardScriptRegistry r) {
        CblzScriptsA.register(r);
        CblzScriptsB.register(r);
        CblzScriptsC.register(r);
        CblzScriptsD.register(r);
        CblzScriptsE.register(r);
        CblzScriptsF.register(r);
        CblzScriptsG.register(r);
        CblzScriptsH.register(r);
    }
}
