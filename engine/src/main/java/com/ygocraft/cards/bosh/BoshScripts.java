package com.ygocraft.cards.bosh;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** Breakers of Shadow. Un fichier par lot. */
public final class BoshScripts {
    private BoshScripts() {}

    public static void registerAll(CardScriptRegistry r) {
        BoshScriptsA.register(r);
        BoshScriptsB.register(r);
        BoshScriptsC.register(r);
        BoshScriptsD.register(r);
        BoshScriptsE.register(r);
        BoshScriptsF.register(r);
        BoshScriptsG.register(r);
        BoshScriptsH.register(r);
    }
}
