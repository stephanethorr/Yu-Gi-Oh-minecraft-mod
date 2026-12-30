package com.ygocraft.cards.drlg;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** Dragons of Legend. Un fichier par lot. */
public final class DrlgScripts {
    private DrlgScripts() {}

    public static void registerAll(CardScriptRegistry r) {
        DrlgScriptsA.register(r);
        DrlgScriptsB.register(r);
        DrlgScriptsC.register(r);
        DrlgScriptsD.register(r);
        DrlgScriptsE.register(r);
        DrlgScriptsF.register(r);
        DrlgScriptsG.register(r);
        DrlgScriptsH.register(r);
    }
}
