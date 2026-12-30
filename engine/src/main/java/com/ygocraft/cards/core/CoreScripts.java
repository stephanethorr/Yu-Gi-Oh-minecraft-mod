package com.ygocraft.cards.core;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** Clash of Rebellions. Un fichier par lot. */
public final class CoreScripts {
    private CoreScripts() {}

    public static void registerAll(CardScriptRegistry r) {
        CoreScriptsA.register(r);
        CoreScriptsB.register(r);
        CoreScriptsC.register(r);
        CoreScriptsD.register(r);
        CoreScriptsE.register(r);
        CoreScriptsF.register(r);
        CoreScriptsG.register(r);
        CoreScriptsH.register(r);
    }
}
