package com.ygocraft.cards.gaov;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** Galactic Overlord. Un fichier par lot. */
public final class GaovScripts {
    private GaovScripts() {}

    public static void registerAll(CardScriptRegistry r) {
        GaovScriptsA.register(r);
        GaovScriptsB.register(r);
        GaovScriptsC.register(r);
        GaovScriptsD.register(r);
        GaovScriptsE.register(r);
        GaovScriptsF.register(r);
        GaovScriptsG.register(r);
        GaovScriptsH.register(r);
    }
}
