package com.ygocraft.cards.dt06c;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** Duel Terminal 6b. Un fichier par lot. */
public final class Dt06cScripts {
    private Dt06cScripts() {}

    public static void registerAll(CardScriptRegistry r) {
        Dt06cScriptsA.register(r);
        Dt06cScriptsB.register(r);
        Dt06cScriptsC.register(r);
        Dt06cScriptsD.register(r);
        Dt06cScriptsE.register(r);
        Dt06cScriptsF.register(r);
        Dt06cScriptsG.register(r);
        Dt06cScriptsH.register(r);
    }
}
