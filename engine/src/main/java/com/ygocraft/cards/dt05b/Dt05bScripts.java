package com.ygocraft.cards.dt05b;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** Duel Terminal 5b. Un fichier par lot. */
public final class Dt05bScripts {
    private Dt05bScripts() {}

    public static void registerAll(CardScriptRegistry r) {
        Dt05bScriptsA.register(r);
        Dt05bScriptsB.register(r);
        Dt05bScriptsC.register(r);
        Dt05bScriptsD.register(r);
        Dt05bScriptsE.register(r);
        Dt05bScriptsF.register(r);
        Dt05bScriptsG.register(r);
        Dt05bScriptsH.register(r);
    }
}
