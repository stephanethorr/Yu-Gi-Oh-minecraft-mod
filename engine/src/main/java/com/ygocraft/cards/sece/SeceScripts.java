package com.ygocraft.cards.sece;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** Secrets of Eternity. Un fichier par lot. */
public final class SeceScripts {
    private SeceScripts() {}

    public static void registerAll(CardScriptRegistry r) {
        SeceScriptsA.register(r);
        SeceScriptsB.register(r);
        SeceScriptsC.register(r);
        SeceScriptsD.register(r);
        SeceScriptsE.register(r);
        SeceScriptsF.register(r);
        SeceScriptsG.register(r);
        SeceScriptsH.register(r);
    }
}
