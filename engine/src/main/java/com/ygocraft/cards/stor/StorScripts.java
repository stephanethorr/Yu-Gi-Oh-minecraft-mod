package com.ygocraft.cards.stor;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** Storm of Ragnarok. Un fichier par lot. */
public final class StorScripts {
    private StorScripts() {}

    public static void registerAll(CardScriptRegistry r) {
        StorScriptsA.register(r);
        StorScriptsB.register(r);
        StorScriptsC.register(r);
        StorScriptsD.register(r);
        StorScriptsE.register(r);
        StorScriptsF.register(r);
        StorScriptsG.register(r);
        StorScriptsH.register(r);
    }
}
