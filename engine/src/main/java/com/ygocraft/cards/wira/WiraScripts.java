package com.ygocraft.cards.wira;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** Wing Raiders. Un fichier par lot. */
public final class WiraScripts {
    private WiraScripts() {}

    public static void registerAll(CardScriptRegistry r) {
        WiraScriptsA.register(r);
        WiraScriptsB.register(r);
        WiraScriptsC.register(r);
        WiraScriptsD.register(r);
        WiraScriptsE.register(r);
        WiraScriptsF.register(r);
        WiraScriptsG.register(r);
        WiraScriptsH.register(r);
    }
}
