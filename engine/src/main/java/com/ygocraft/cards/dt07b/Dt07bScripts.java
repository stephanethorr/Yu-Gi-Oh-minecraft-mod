package com.ygocraft.cards.dt07b;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** Duel Terminal 7b. Un fichier par lot. */
public final class Dt07bScripts {
    private Dt07bScripts() {}

    public static void registerAll(CardScriptRegistry r) {
        Dt07bScriptsA.register(r);
        Dt07bScriptsB.register(r);
        Dt07bScriptsC.register(r);
        Dt07bScriptsD.register(r);
        Dt07bScriptsE.register(r);
        Dt07bScriptsF.register(r);
        Dt07bScriptsG.register(r);
        Dt07bScriptsH.register(r);
    }
}
