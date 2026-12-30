package com.ygocraft.cards.cros;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** Crossed Souls. Un fichier par lot. */
public final class CrosScripts {
    private CrosScripts() {}

    public static void registerAll(CardScriptRegistry r) {
        CrosScriptsA.register(r);
        CrosScriptsB.register(r);
        CrosScriptsC.register(r);
        CrosScriptsD.register(r);
        CrosScriptsE.register(r);
        CrosScriptsF.register(r);
        CrosScriptsG.register(r);
        CrosScriptsH.register(r);
    }
}
