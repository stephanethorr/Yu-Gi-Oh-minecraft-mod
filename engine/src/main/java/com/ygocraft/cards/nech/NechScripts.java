package com.ygocraft.cards.nech;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** The New Challengers. Un fichier par lot. */
public final class NechScripts {
    private NechScripts() {}

    public static void registerAll(CardScriptRegistry r) {
        NechScriptsA.register(r);
        NechScriptsB.register(r);
        NechScriptsC.register(r);
        NechScriptsD.register(r);
        NechScriptsE.register(r);
        NechScriptsF.register(r);
        NechScriptsG.register(r);
        NechScriptsH.register(r);
    }
}
