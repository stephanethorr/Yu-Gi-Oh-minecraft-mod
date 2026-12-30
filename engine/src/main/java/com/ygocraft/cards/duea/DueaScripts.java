package com.ygocraft.cards.duea;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** Duelist Alliance. Un fichier par lot. */
public final class DueaScripts {
    private DueaScripts() {}

    public static void registerAll(CardScriptRegistry r) {
        DueaScriptsA.register(r);
        DueaScriptsB.register(r);
        DueaScriptsC.register(r);
        DueaScriptsD.register(r);
        DueaScriptsE.register(r);
        DueaScriptsF.register(r);
        DueaScriptsG.register(r);
        DueaScriptsH.register(r);
    }
}
